package com.sumizuri.app.data.identify

import com.sumizuri.app.data.tracker.list
import com.sumizuri.app.data.tracker.number
import com.sumizuri.app.data.tracker.obj
import com.sumizuri.app.data.tracker.text
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

// Official upload limit of api.trace.moe/search.
const val TraceMoeMaxBytes: Int = 25 * 1024 * 1024

// Matches below this score are flagged as uncertain in the UI.
const val TraceMoeDoubtfulThreshold: Double = 0.90

private val VideoEndings = setOf("mp4", "mkv", "avi", "webm", "mov", "flv", "wmv", "m4v")

data class TraceMoeMatch(
    val title: String,
    val episode: String?,
    val fromSeconds: Double,
    val similarity: Double,
    val imageUrl: String?,
    // The name sources are searched by: most know the romaji one, and few have a season in it.
    val searchTitle: String = title,
) {
    val percent: Int get() = (similarity * 100.0).roundToInt().coerceIn(0, 100)
    val doubtful: Boolean get() = similarity < TraceMoeDoubtfulThreshold
    val timestamp: String get() = formatTraceTimestamp(fromSeconds)
}

enum class TraceMoeError {
    Offline,
    RateLimited,
    ImageTooLarge,
    InvalidImage,
    Server,
}

sealed interface TraceMoeOutcome {
    data class Matches(val items: List<TraceMoeMatch>) : TraceMoeOutcome
    data object Empty : TraceMoeOutcome
    data class Failed(val error: TraceMoeError, val detail: String? = null) : TraceMoeOutcome
}

// Rejects empty or oversized payloads before touching the network.
fun validateTraceImage(bytes: ByteArray): TraceMoeError? = when {
    bytes.isEmpty() -> TraceMoeError.InvalidImage
    bytes.size > TraceMoeMaxBytes -> TraceMoeError.ImageTooLarge
    else -> null
}

// Sniffs common screenshot headers so trace.moe receives a matching Content-Type.
fun detectImageMime(bytes: ByteArray): String = when {
    bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> "image/png"

    bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "image/jpeg"

    bytes.size >= 12 &&
        bytes.copyOfRange(0, 4).decodeToString() == "RIFF" &&
        bytes.copyOfRange(8, 12).decodeToString() == "WEBP" -> "image/webp"

    bytes.size >= 6 &&
        bytes.copyOfRange(0, 3).decodeToString() == "GIF" -> "image/gif"

    bytes.size >= 2 &&
        bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte() -> "image/bmp"

    else -> "image/jpeg"
}

// Formats scene start seconds as M:SS or H:MM:SS.
fun formatTraceTimestamp(seconds: Double): String {
    val total = if (seconds.isFinite() && seconds > 0.0) seconds.toInt() else 0
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val secs = total % 60
    val secText = secs.toString().padStart(2, '0')
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:$secText"
    } else {
        "$minutes:$secText"
    }
}

// Maps HTTP status codes and JSON payloads from trace.moe into app outcomes.
fun parseTraceMoeResponse(statusCode: Int, body: String): TraceMoeOutcome {
    val root = runCatching { Json.parseToJsonElement(body).obj() }.getOrNull()
    val apiError = root.text("error")
    if (statusCode == 413) return TraceMoeOutcome.Failed(TraceMoeError.ImageTooLarge, apiError)
    if (statusCode == 402 || statusCode == 429) return TraceMoeOutcome.Failed(TraceMoeError.RateLimited, apiError)
    if (statusCode == 400) return TraceMoeOutcome.Failed(TraceMoeError.InvalidImage, apiError)
    if (statusCode !in 200..299) {
        return TraceMoeOutcome.Failed(TraceMoeError.Server, apiError ?: "HTTP $statusCode")
    }
    if (root == null) return TraceMoeOutcome.Failed(TraceMoeError.Server)
    if (apiError != null) {
        val kind = if (isRateLimitMessage(apiError)) TraceMoeError.RateLimited else TraceMoeError.Server
        return TraceMoeOutcome.Failed(kind, apiError)
    }
    val items = root["result"]
        .list()
        .mapNotNull { it.obj()?.toMatch() }
        .sortedByDescending { it.similarity }
        .distinctBy { it.title to it.episode }
    return if (items.isEmpty()) TraceMoeOutcome.Empty else TraceMoeOutcome.Matches(items)
}

private fun isRateLimitMessage(message: String): Boolean =
    message.contains("quota", ignoreCase = true) ||
        message.contains("concurrency", ignoreCase = true) ||
        message.contains("limit", ignoreCase = true)

private fun JsonObject.toMatch(): TraceMoeMatch? {
    val names = this["anilist"].obj()?.get("title").obj()
    val anilistTitle = names.text("english") ?: names.text("romaji") ?: names.text("native")
    val title = anilistTitle ?: cleanFilename(text("filename")) ?: return null
    val episode = (this["episode"] as? JsonPrimitive)
        ?.takeIf { it !is JsonNull }
        ?.content
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    return TraceMoeMatch(
        title = title,
        episode = episode,
        fromSeconds = number("from") ?: 0.0,
        similarity = number("similarity") ?: 0.0,
        imageUrl = text("image"),
        searchTitle = (names.text("romaji") ?: title).withoutSeason(),
    )
}

private val SeasonEnding = Regex("""[\s:]+(season \d+|\d+(st|nd|rd|th) season)$""", RegexOption.IGNORE_CASE)

private fun String.withoutSeason(): String = replace(SeasonEnding, "").ifBlank { this }

private fun cleanFilename(raw: String?): String? {
    val name = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val ext = name.substringAfterLast('.', "").lowercase()
    return if (ext in VideoEndings) name.substringBeforeLast('.').trim().takeIf { it.isNotEmpty() } else name
}
