package com.sumizuri.app.source.host.net

import com.notakari.hashiri.net.HostRules
import com.notakari.hashiri.net.HttpRequest
import com.notakari.hashiri.net.SourceHttp
import com.notakari.hashiri.net.SourceNetworkException
import com.notakari.hashiri.runtime.EngineHost
import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.core.log.withoutQuery
import com.sumizuri.app.source.browser.BrowserBroker
import com.sumizuri.app.source.browser.HiddenBrowser
import com.sumizuri.app.source.host.FreshRules
import com.sumizuri.app.source.host.store.CookieStore
import com.sumizuri.app.source.host.store.StoredBrowserFirstFlag
import com.sumizuri.app.source.host.store.ValueStore
import com.sumizuri.app.source.jar.LazyPage
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Loads a picture the way an extension would, so a site that guards its pictures with a bot check is passed by the hidden browser.
class ImageHost(
    private val browser: BrowserBroker,
    private val values: ValueStore,
    private val cookies: CookieStore,
    // The network engine shared with the sources, so the pictures of each site do not start a pool of their own.
    private val engine: () -> HttpClientEngine? = { null },
    // Fetches a page that has no address on the web, as only its source can.
    private val pages: suspend (LazyPage) -> ByteArray = { throw ImageException("no source gives this page") },
) {
    private val lock = Mutex()
    private val sites = HashMap<Pair<String, Boolean>, SourceHttp>()

    // What is known of each site, so a picture does not ask the database whether its site is guarded every time it is drawn.
    private val guarded = HashMap<String, Boolean>()

    // True once a plain request to this site met a bot check, so the next pictures go to the browser at once.
    suspend fun isGuarded(url: String): Boolean {
        val origin = originOf(url)
        lock.withLock { guarded[origin] }?.let { return it }
        val set = flagOf(origin).isSet()
        lock.withLock { guarded[origin] = set }
        return set
    }

    suspend fun markGuarded(url: String) {
        val origin = originOf(url)
        val flag = flagOf(origin)
        if (!flag.isSet()) AppLog.info(TAG, "pictures of $origin are behind a bot check, using the hidden browser")
        flag.set()
        lock.withLock { guarded[origin] = true }
    }

    // The headers are those the source asks pictures to be loaded with, such as the site it calls the referrer. A source that may reach the home network has its pictures there loaded too, as those of a media server at home are.
    suspend fun load(url: String, headers: Map<String, String> = emptyMap(), atHome: Boolean = false): ByteArray {
        LazyPage.of(url)?.let { return ofSource(it) }
        val origin = originOf(url)
        val site = lock.withLock { sites.getOrPut(origin to atHome) { siteFor(origin, atHome) } }
        val answer = try {
            site.load(HttpRequest(url, headers = headers))
        } catch (error: SourceNetworkException) {
            throw ImageException(error.message ?: "no answer for ${url.withoutQuery()}")
        }
        if (answer.status !in 200..299) throw ImageException("answer ${answer.status} for ${url.withoutQuery()}")
        return answer.body
    }

    private suspend fun ofSource(page: LazyPage): ByteArray = try {
        pages(page)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        throw ImageException(error.message ?: "no answer for page ${page.index + 1}")
    }

    private fun scopeOf(origin: String) = "$TAG:$origin"

    private fun flagOf(origin: String) = StoredBrowserFirstFlag(scopeOf(origin), values)

    private fun siteFor(origin: String, atHome: Boolean): SourceHttp {
        val http = HttpHost(
            engine = engine(),
            cookieStore = cookies,
            cookieScope = scopeOf(origin),
            homeNetwork = if (atHome) ({ true }) else null,
        )
        val flag = flagOf(origin)
        val host = object : EngineHost {
            override suspend fun needsBrowser(sourceId: String) = flag.isSet()

            override suspend fun rememberBrowser(sourceId: String) = flag.set()
        }
        return SourceHttp(TAG, http, HostRules(null), FreshRules, SiteLog(TAG), HiddenBrowser(browser, http, TAG), host)
    }

    private fun originOf(url: String): String =
        url.substringBefore("://") + "://" + url.substringAfter("://").substringBefore('/').substringBefore('?')

    private companion object {
        const val TAG = "images"
    }
}

class ImageException(message: String) : Exception(message)
