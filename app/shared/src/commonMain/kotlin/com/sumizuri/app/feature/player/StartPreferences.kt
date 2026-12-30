package com.sumizuri.app.feature.player

import com.sumizuri.app.data.model.player.PlayerPrefs
import com.sumizuri.app.playback.PlayerEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

// Applies the speed and the subtitle the person likes to a video that just started, while it is still the one that plays. A choice that cannot be applied never stops the episode.
internal suspend fun PlayerEngine.applyStart(prefs: PlayerPrefs, log: PlaybackLog, stillPlays: () -> Boolean) {
    if (abs(prefs.speed - 1f) > 0.001f) {
        setSpeed(prefs.speed)
        log.add("Speed ${prefs.speed}x")
    }
    if (!prefs.showSubtitles) {
        selectSubtitle(null)
        log.add("Subtitles off, as set")
        return
    }
    val tracks = withTimeoutOrNull(3.seconds) { state.first { it.subtitles.isNotEmpty() } }?.subtitles
    if (!stillPlays()) return
    val choice = tracks?.let { VideoChoice.alwaysOn(it, emptyList(), prefs.subtitleLanguage) }?.track
    if (choice == null) {
        log.add("This episode has no subtitles")
        return
    }
    selectSubtitle(choice.id)
    log.add("Subtitles: ${choice.label}")
}
