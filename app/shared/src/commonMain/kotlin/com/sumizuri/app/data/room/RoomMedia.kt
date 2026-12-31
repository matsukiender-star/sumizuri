package com.sumizuri.app.data.room

import kotlinx.serialization.Serializable
import kotlin.math.abs

private const val SameCutMs = 3_000L

// The episode of a room as any copy of the app can find it: the source by the id its repo gave it, and the addresses there. The address of the video is never here, as it is made for one person.
@Serializable
data class RoomMedia(
    val source: String,
    val repo: String? = null,
    // The addresses of the title and of the episode at the source.
    val title: String,
    val episode: String,
    val name: String,
    val number: Double,
    // The show and the episode on MyAnimeList when they are known, which find it at another source.
    val malId: Long? = null,
    val malEpisode: Int? = null,
    // Zero until the video is open.
    val durationMs: Long = 0,
)

// How well an episode here matches the one of the room. OtherCut is the episode with another length, such as one with an ad at the start, which would never be in time.
enum class RoomFit { Same, Likely, OtherCut, Different }

fun RoomMedia.fitOf(mine: RoomMedia): RoomFit {
    val same = source == mine.source && episode == mine.episode
    val onList = malId != null && malEpisode != null && mine.malId != null && mine.malEpisode != null
    val likely = if (onList) {
        malId == mine.malId && malEpisode == mine.malEpisode
    } else {
        number == mine.number && name.plain().let { it.isNotEmpty() && it == mine.name.plain() }
    }
    val timed = durationMs > 0 && mine.durationMs > 0
    return when {
        !same && !likely -> RoomFit.Different
        timed && abs(durationMs - mine.durationMs) > SameCutMs -> RoomFit.OtherCut
        same -> RoomFit.Same
        else -> RoomFit.Likely
    }
}

private fun String.plain(): String = lowercase().filter(Char::isLetterOrDigit)
