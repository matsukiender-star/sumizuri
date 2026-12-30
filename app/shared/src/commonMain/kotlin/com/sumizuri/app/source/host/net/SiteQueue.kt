package com.sumizuri.app.source.host.net

import com.sumizuri.app.data.net.hostOf
import com.sumizuri.app.data.text.nowMillis
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.util.AttributeKey
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// The most requests any site gets at once.
internal const val MostAtOnce = 50

// How many good answers it takes to try one more at a site that was busy before, so it is not annoyed again and again.
private const val TryMoreAfter = 200

// The engine of the sources and the pictures, as the usual one lets only a few requests go to one site at once.
internal expect fun siteEngine(): HttpClientEngine

// A file bigger than this gives its place back once it starts, as a long video would keep the others waiting for minutes.
private const val BigFile = 5L * 1024 * 1024

private val Place = AttributeKey<CompletableJob>("SitePlace")

// Has the requests of a web client wait in the queue of their site, which every client shares, and keep their place until the whole answer is read.
internal val QueuesBySite = createClientPlugin("QueuesBySite") {
    onRequest { request, _ ->
        val queue = siteQueue(request.url.host)
        queue.enter()
        val place = Job()
        place.invokeOnCompletion(queue::leave)
        request.attributes.put(Place, place)
        request.executionContext.invokeOnCompletion {
            if (it ==
                null
            ) {
                place.complete()
            } else {
                place.completeExceptionally(it)
            }
        }
    }
    onResponse { response ->
        val after = response.headers[HttpHeaders.RetryAfter]
        val busy = response.status.value == 429 || (response.status.value == 503 && after != null)
        // A bot check does not go away by waiting.
        if (busy && response.headers["cf-mitigated"] == null) {
            siteQueue(response.request.url.host).busy((after?.trim()?.toLongOrNull() ?: 2).coerceIn(1, 30).seconds)
        }
        if ((response.contentLength() ?: 0) > BigFile) response.call.attributes[Place].complete()
    }
}

// Whether a site had its requests wait within the time given, so a download that stood still for that is not taken for a slow one.
internal fun restedLately(url: String, withinMs: Long): Boolean = siteQueue(hostOf(url)).restedWithin(withinMs)

private val queues = MutableStateFlow<Map<String, SiteQueue>>(emptyMap())

private fun siteQueue(host: String): SiteQueue {
    val site = host.lowercase()
    return queues.updateAndGet { if (site in it) it else it + (site to SiteQueue()) }.getValue(site)
}

// The requests to one site, from everything that asks it. More go out at once while it answers well, and fewer after it says it is busy.
private class SiteQueue {
    private data class State(val running: Int = 0, val limit: Int = 6, val good: Int = 0, val restUntil: Long = 0)

    private val state = MutableStateFlow(State())

    suspend fun enter() {
        while (true) {
            val free = state.first { it.running < it.limit }
            val rest = free.restUntil - nowMillis()
            if (rest > 0) {
                delay(rest.milliseconds)
            } else if (state.compareAndSet(free, free.copy(running = free.running + 1))) {
                return
            }
        }
    }

    fun restedWithin(ms: Long) = nowMillis() - state.value.restUntil < ms

    fun leave(failure: Throwable?) = state.update {
        (if (failure == null) it.answered() else it).copy(running = it.running - 1)
    }

    // The limit only grows while it is what holds requests back.
    private fun State.answered(): State = when {
        running < limit || limit == MostAtOnce -> this
        good + 1 < (if (restUntil == 0L) limit else TryMoreAfter) -> copy(good = good + 1)
        else -> copy(limit = limit + 1, good = 0)
    }

    // The site asked for a break. Of requests sent together only the first one to hear it lowers the limit.
    fun busy(wait: Duration) {
        val now = nowMillis()
        state.update {
            it.copy(
                limit = if (it.restUntil > now) it.limit else maxOf(1, it.limit * 3 / 4),
                good = 0,
                restUntil = maxOf(it.restUntil, now + wait.inWholeMilliseconds),
            )
        }
    }
}
