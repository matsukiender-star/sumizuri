package com.sumizuri.app.data.identify

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

private const val TraceMoeSearchUrl = "https://api.trace.moe/search?anilistInfo&cutBorders"

// Sends a user-chosen screenshot to trace.moe and returns parsed matches or a typed error.
object TraceMoeClient {
    private val http by lazy { HttpClient { install(HttpTimeout) { requestTimeoutMillis = 30_000 } } }

    suspend fun search(imageBytes: ByteArray): TraceMoeOutcome {
        validateTraceImage(imageBytes)?.let { return TraceMoeOutcome.Failed(it) }
        return withContext(Dispatchers.IO) {
            try {
                val answer = http.post(TraceMoeSearchUrl) {
                    header("User-Agent", "Sumizuri")
                    contentType(ContentType.parse(detectImageMime(imageBytes)))
                    setBody(imageBytes)
                }
                parseTraceMoeResponse(answer.status.value, answer.bodyAsText())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                TraceMoeOutcome.Failed(TraceMoeError.Offline)
            }
        }
    }
}
