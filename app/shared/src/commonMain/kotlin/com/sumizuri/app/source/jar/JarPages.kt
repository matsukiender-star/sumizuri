package com.sumizuri.app.source.jar

import com.notakari.hashiri.net.HttpRequest
import com.sumizuri.app.source.SourceResult
import com.sumizuri.app.source.engine.ResultParser
import com.sumizuri.app.source.host.SourceHost
import com.sumizuri.app.source.model.SourcePage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.encoding.Base64

// How many chapters are remembered with the addresses of their pages.
private const val MostChapters = 8

// The pages of an extension in a JAR. The reader gets an address for each at once, and a page is only fetched when it is needed. One the extension leaves as it is comes straight from its site, several at a time, and the rest go through the extension, which does one after the other.
internal class JarPages(
    private val sourceId: String,
    private val host: SourceHost,
    private val ask: suspend (method: String, args: List<JsonElement>) -> SourceResult<JsonElement>,
) {
    // How to fetch the pages of a chapter without the extension, or null for each page that needs it.
    private val plain = LinkedHashMap<Pair<String, String>, List<HttpRequest?>>()
    private val lock = Mutex()

    suspend fun list(titleId: String, chapterId: String): SourceResult<List<SourcePage>> =
        when (val answer = ask("getChapterDetails", listOf(JsonPrimitive(titleId), JsonPrimitive(chapterId)))) {
            is SourceResult.Err -> answer

            is SourceResult.Ok -> {
                val pages = ((answer.value as? JsonObject)?.get("pages") as? JsonArray).orEmpty()
                val requests = pages.map(::plainOf)
                lock.withLock {
                    plain.remove(titleId to chapterId)
                    plain[titleId to chapterId] = requests
                    if (plain.size > MostChapters) plain.remove(plain.keys.first())
                }
                SourceResult.Ok(
                    pages.indices.map { SourcePage(it, LazyPage(sourceId, titleId, chapterId, it).address) },
                )
            }
        }

    suspend fun picture(page: LazyPage): ByteArray = direct(page) ?: throughSource(page)

    // The page straight from its site, or null when that does not give a picture.
    private suspend fun direct(page: LazyPage): ByteArray? {
        val request = lock.withLock { plain[page.titleId to page.chapterId]?.getOrNull(page.index) } ?: return null
        return try {
            host.pictures
                .load(request)
                .takeIf { it.status in 200..299 && isPicture(it.body) }
                ?.body
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun throughSource(page: LazyPage): ByteArray {
        val args = listOf(JsonPrimitive(page.titleId), JsonPrimitive(page.chapterId), JsonPrimitive(page.index))
        val answer = when (val result = ask("getPageData", args)) {
            is SourceResult.Ok -> result.value
            is SourceResult.Err -> throw JarException(result.error.message)
        }
        val text = (answer as? JsonObject)?.let { ResultParser.text(it, "base64") }
            ?: throw JarException("Page ${page.index + 1} came back empty.")
        return Base64.decode(text)
    }

    private fun plainOf(page: JsonElement): HttpRequest? {
        val given = (page as? JsonObject)?.get("plain") as? JsonObject ?: return null
        val headers = (given["headers"] as? JsonObject).orEmpty().mapNotNull { (name, value) ->
            (value as? JsonPrimitive)?.let {
                name to
                    it.content
            }
        }
        return HttpRequest(ResultParser.text(given, "url") ?: return null, headers = headers.toMap())
    }

    // A site can send a page of words with a good status, which the extension may know how to deal with.
    private fun isPicture(bytes: ByteArray): Boolean =
        bytes.size > 32 && bytes.first { it > 32 || it < 0 } != '<'.code.toByte()
}
