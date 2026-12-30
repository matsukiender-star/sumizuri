package com.sumizuri.app.feature.player

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.library.LibraryRepository
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.player.AudioPreference
import com.sumizuri.app.data.model.player.PlayerPrefs
import com.sumizuri.app.data.net.SiteKinds
import com.sumizuri.app.data.sources.SourceRepository
import com.sumizuri.app.data.text.nowMillis
import com.sumizuri.app.playback.PlayerMedia
import com.sumizuri.app.playback.PlayerProblem
import com.sumizuri.app.playback.PlayerState
import com.sumizuri.app.playback.PlayerTrack
import com.sumizuri.app.playback.hls.expandStreams
import com.sumizuri.app.playback.hls.isStream
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.player_failure_cut
import com.sumizuri.app.shared.resources.player_failure_unreadable
import com.sumizuri.app.shared.resources.reader_source_missing
import com.sumizuri.app.shared.resources.reader_source_off
import com.sumizuri.app.source.SourceError
import com.sumizuri.app.source.SourceManager
import com.sumizuri.app.source.SourceResult
import com.sumizuri.app.source.model.SourceChapter
import com.sumizuri.app.source.model.SourceVideo
import kotlinx.coroutines.flow.first

// Where an episode was and how long it is, taken at one moment so the place kept matches the length.
internal class Snapshot(val positionMs: Long, val durationMs: Long)

// A video of the source as the engine plays it, with its subtitle and sound tracks and the subtitle files added from the device.
internal fun mediaOf(video: SourceVideo, extraSubtitles: List<PlayerTrack>, title: String?): PlayerMedia {
    val subtitles = video.subtitles.mapIndexed { at, one ->
        PlayerTrack(
            "sub$at",
            one.label,
            one.language,
            one.url,
            format = one.format,
        )
    }
    val audios = video.audioTracks.mapIndexed { at, one -> PlayerTrack("aud$at", one.label, one.language, one.url) }
    val paired = video.pairedAudio?.let { PlayerTrack("paired", it.label, it.language, it.url) }
    return PlayerMedia(video.url, video.headers, subtitles + extraSubtitles, audios, paired, video.type, title)
}

// What the screen tells the person when the engine stops on a problem.
internal fun failureOf(problem: PlayerProblem?, message: String?): PlayerFailure = when {
    problem == PlayerProblem.EngineMissing -> PlayerFailure(FailureKind.EngineMissing)

    message != null && PlayerErrors.isCut(
        message,
    ) -> PlayerFailure(FailureKind.Network, message, note = Res.string.player_failure_cut)

    message != null && PlayerErrors.isNetwork(message) -> PlayerFailure(FailureKind.Network, message)

    message != null && PlayerErrors.isUnreadable(
        message,
    ) -> PlayerFailure(FailureKind.Playback, message, note = Res.string.player_failure_unreadable)

    else -> PlayerFailure(FailureKind.Playback, message)
}

// The videos with each stream playlist opened up into its qualities, so the person can pick one.
internal suspend fun withQualities(videos: List<SourceVideo>, log: PlaybackLog): List<SourceVideo> {
    if (videos.none { it.isStream }) return videos
    val started = nowMillis()
    val expanded = expandStreams(videos, toPlay = true)
    if (expanded.size != videos.size) {
        val qualities = expanded.joinToString(", ") { it.quality ?: "?" }
        log.add("Read the playlist in ${nowMillis() - started} ms: $qualities")
    }
    return expanded
}

// The hosts of the videos and of their tracks take the way of anime.
internal fun markAnime(videos: List<SourceVideo>, sourceId: String? = null) {
    for (video in videos) {
        val addresses =
            listOf(video.url) + video.subtitles.mapNotNull { it.url } + video.audioTracks.mapNotNull { it.url }
        addresses.forEach { SiteKinds.mark(it, Kind.Anime, sourceId) }
    }
}

// What the own source of an episode answered: its videos, or why there are none.
internal sealed interface Listed {
    class Videos(val videos: List<SourceVideo>) : Listed
    class Failed(val failure: PlayerFailure) : Listed
}

// Asks the source of an episode for its videos.
internal suspend fun askSource(
    here: ChapterPlace,
    sources: SourceRepository,
    manager: SourceManager,
    log: PlaybackLog,
): Listed {
    fun failed(error: SourceError): Listed {
        log.add("The source failed: ${error.message}", problem = true)
        return Listed.Failed(PlayerFailure(FailureKind.Source, error.message, (error as? SourceError.Challenge)?.url))
    }
    val found = sources.find(here.sourceId)
        ?: return Listed.Failed(PlayerFailure(FailureKind.Source, note = Res.string.reader_source_missing))
    if (!found.enabled) return Listed.Failed(PlayerFailure(FailureKind.Source, note = Res.string.reader_source_off))
    log.add("Asking ${found.name} for the videos...")
    val asked = nowMillis()
    val opened = when (val result = manager.open(found)) {
        is SourceResult.Err -> return failed(result.error)
        is SourceResult.Ok -> result.value
    }
    val listed = when (val result = opened.videos(SourceChapter(url = here.url, title = ""))) {
        is SourceResult.Err -> return failed(result.error)
        is SourceResult.Ok -> result.value
    }
    log.add("The source answered in ${nowMillis() - asked} ms with ${listed.size} video(s)")
    return Listed.Videos(listed)
}

// The video the person likes out of those of an episode, or null when there are none.
internal fun pickVideo(videos: List<SourceVideo>, prefs: PlayerPrefs, log: PlaybackLog): SourceVideo? {
    val choice = VideoChoice.pick(videos, prefs.preferredQuality, prefs.qualityMode, prefs.audioPreference)
    if (choice == null) {
        log.add("The source listed no videos for this episode", problem = true)
        return null
    }
    val liked = prefs.audioPreference.takeIf { it != AudioPreference.Any }
    val audio = liked?.let { ", ${it.name.lowercase()} preferred" }.orEmpty()
    log.add("Chose ${choice.quality ?: "the first video"} (${prefs.qualityMode.name.lowercase()}$audio)")
    return choice
}

// Whether a video that ended broke off before its end. A stream that breaks off is reported by mpv as an end too. An end well before the length is such a break: it is tried once more from where it stopped, then shown as a failure, and never marks the episode watched or starts the next one, which once ran through a whole season in a minute. A broken stream can also give a length of almost nothing, the size of a picture it took the video for, so an end only counts for a video of a real length, with room that shrinks for a short one.
internal fun brokeOff(now: PlayerState, log: PlaybackLog): Boolean {
    val slack = (now.durationMs / 50).coerceIn(EndSlackMinMs, EndSlackMs)
    if (now.durationMs >= ShortestEpisodeMs && now.positionMs >= now.durationMs - slack) return false
    AppLog.warn("player", "that is not the end of the episode, it is treated as a failure")
    log.add(
        "The video stopped at ${formatTime(now.positionMs)} of ${formatTime(now.durationMs)}, before its end",
        problem = true,
    )
    return true
}

// Why a video did not start: it gave no length in time, or the engine said what is wrong with it.
internal fun notStarted(state: PlayerState?, log: PlaybackLog): PlayerFailure {
    if (state == null) {
        log.add("The video gave no length within $StartTimeout, so it did not start", problem = true)
        return PlayerFailure(FailureKind.DidNotStart)
    }
    log.add("The video did not open: ${state.message ?: state.problem}", problem = true)
    return failureOf(state.problem, state.message)
}

// The episodes of a title in the order the player goes through them.
internal suspend fun episodesOf(library: LibraryRepository, titleId: Long, open: Long): List<EpisodeRef> =
    library.chaptersInOrder(titleId, open = open).first().map {
        EpisodeRef(it.id, it.number, it.name, it.read, it.season, it.seasonName)
    }
