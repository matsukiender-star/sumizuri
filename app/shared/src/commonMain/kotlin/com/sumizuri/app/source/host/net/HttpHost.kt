package com.sumizuri.app.source.host.net

import com.notakari.hashiri.net.HttpRequest
import com.notakari.hashiri.net.RawResponse
import com.notakari.hashiri.net.Transport
import com.sumizuri.app.core.perf.Perf
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.net.RefusePlainHttp
import com.sumizuri.app.data.net.SiteKinds
import com.sumizuri.app.data.net.hostOf
import com.sumizuri.app.source.host.BridgeException
import com.sumizuri.app.source.host.store.CookieStore
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import okio.FileSystem
import okio.Path
import okio.buffer
import okio.use

// The network of one source for the shared engine, one request and one answer at a time. The engine follows the redirects, so every address on the way is checked here.
class HttpHost(
    engine: HttpClientEngine? = null,
    private val resolver: HostResolver = SystemResolver,
    private val timeoutMs: Long = 30_000,
    // For a developer's own test setup, and an extension cannot set it.
    private val allowPrivateAddresses: Boolean = false,
    // Where cookies are kept between runs, under the scope. Without a store they last until the app closes.
    cookieStore: CookieStore? = null,
    cookieScope: String = "http",
    // The hosts the source may reach, each one a name or a name with a star in front for the hosts under it. Without a list every public host is fine.
    allowedHosts: List<String>? = null,
    // The kind of titles the source has.
    private val kind: Kind? = null,
    // The source the requests are for, for the routes set for single sources.
    private val sourceId: String? = null,
    // Whether the person let this source reach addresses on the home network, asked at each request so a change applies at once.
    homeNetwork: (suspend () -> Boolean)? = null,
) : Transport {
    private val cookies: CookiesStorage =
        if (cookieStore == null) AcceptAllCookiesStorage() else PersistentCookiesStorage(cookieScope, cookieStore)

    private val client: HttpClient = createClient(engine)

    private val addresses = AddressCheck(allowedHosts, resolver, allowPrivateAddresses, homeNetwork)

    private fun createClient(engine: HttpClientEngine?): HttpClient {
        val configure: HttpClientConfig<*>.() -> Unit = {
            followRedirects = false
            expectSuccess = false
            install(QueuesBySite)
            install(HttpCookies) { storage = cookies }
            // Suki: plain http is refused unless it is for the Live tab.
            install(RefusePlainHttp)
            install(HttpTimeout) {
                requestTimeoutMillis = timeoutMs
                connectTimeoutMillis = timeoutMs
                socketTimeoutMillis = timeoutMs
            }
        }
        return if (engine == null) HttpClient(configure) else HttpClient(engine, configure)
    }

    // Each request is counted while it runs, for the performance overlay.
    override suspend fun send(request: HttpRequest): RawResponse {
        val url = checked(request.url)
        Perf.requestStarted()
        try {
            // The router learns the kind of each site this source asks, so it can give the site the way of that kind.
            kind?.let { SiteKinds.mark(url, it, sourceId) }
            val response = client.request(url) {
                method = HttpMethod.parse(request.method)
                request.headers.forEach { (name, value) -> header(name, value) }
                val bytes = request.bytes
                val body = request.body
                if (bytes != null) setBody(bytes) else if (body != null) setBody(body)
            }
            val headers = response.headers.names().associate { name ->
                name.lowercase() to response.headers.getAll(name).orEmpty().joinToString(", ")
            }
            return RawResponse(response.status.value, headers, response.bodyAsBytes())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw BridgeException("Could not reach ${hostOf(url)}: ${error.message ?: error::class.simpleName}")
        } finally {
            Perf.requestEnded()
        }
    }

    // The address, once it is known to be one this source may reach.
    internal suspend fun checked(url: String): String = addresses.check(url)

    // Writes a big file a source points at, such as a book, as it arrives. It goes through the same checks, cookies and way as every other call of the source, with no time limit on the whole, since a book may take minutes.
    suspend fun download(url: String, headers: Map<String, String>, target: Path) {
        var address = url
        var sent = headers
        repeat(MAX_REDIRECTS + 1) {
            address = checked(address)
            kind?.let { SiteKinds.mark(address, it, sourceId) }
            val next = client.prepareGet(address) {
                timeout { requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS }
                sent.forEach { (name, value) -> header(name, value) }
            }.execute { response ->
                val location = response.headers[HttpHeaders.Location]
                if (response.status.value in REDIRECTS && location != null) return@execute resolveLocation(address, location)
                if (!response.status.isSuccess()) throw BridgeException("The file answered ${response.status.value}")
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(64 * 1024)
                var written = 0L
                FileSystem.SYSTEM.sink(target).buffer().use { sink ->
                    while (true) {
                        val read = channel.readAvailable(buffer, 0, buffer.size)
                        if (read == -1) break
                        if (read > 0) sink.write(buffer, 0, read)
                        written += read.coerceAtLeast(0)
                    }
                }
                // A connection that drops early ends the file like a whole one, so its size is checked. A packed reply is unpacked on the way, so its size says nothing.
                val packed = response.headers[HttpHeaders.ContentEncoding]?.equals("identity", ignoreCase = true) == false
                val expected = response.contentLength()
                if (!packed && expected != null && written != expected) {
                    throw BridgeException("The file was cut off after $written of $expected bytes")
                }
                null
            } ?: return
            // What signs in to one site is not handed to another, nor sent in the open.
            val wasSafe = address.startsWith("https:", ignoreCase = true)
            val isSafe = next.startsWith("https:", ignoreCase = true)
            if ((wasSafe && !isSafe) || hostOf(next) != hostOf(address)) {
                sent = sent.filterKeys { it.lowercase() !in SIGN_IN_HEADERS }
            }
            address = next
        }
        throw BridgeException("Too many redirects from ${hostOf(url)}")
    }

    fun close() = client.close()

    private companion object {
        const val MAX_REDIRECTS = 5
        val SIGN_IN_HEADERS = setOf("authorization", "proxy-authorization", "cookie")
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
