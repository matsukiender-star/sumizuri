package com.sumizuri.app.feature.player

import com.sumizuri.app.data.anilist.SkipTimes
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.feature.player.overlay.MarkerKind
import com.sumizuri.app.feature.player.overlay.PlayerMarkers
import com.sumizuri.app.playback.PlayerEngine
import com.sumizuri.app.source.model.TimeRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// The opening and the ending of the episode that plays: from its source, or looked up when the source does not say. When the person chose so, each is skipped by itself, once, so going back to one plays it.
internal class EpisodeMarkers(
    private val engine: PlayerEngine,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<SessionState>,
    private val times: SkipTimes,
    private val log: PlaybackLog,
    private val onNext: () -> Unit,
) {
    private var job: Job? = null
    private val skipped = HashSet<MarkerKind>()

    fun start() {
        job?.cancel()
        skipped.clear()
    }

    fun onPlaying(here: ChapterPlace) {
        job?.cancel()
        job = scope.launch {
            val now = state.value
            val video = now.current ?: return@launch
            var intro = video.intro
            var outro = video.outro
            if (intro == null && outro == null && now.prefs.skipTimes) {
                val found = times.of(here, engine.state.value.durationMs) ?: return@launch
                intro = found.intro
                outro = found.outro
                log.add(
                    "Opening ${intro?.let(::spanText) ?: "not known"}, ending ${outro?.let(::spanText) ?: "not known"}",
                )
            }
            state.update { it.copy(intro = intro, outro = outro) }
            engine.state.collect { player ->
                val at = state.value
                if (!at.prefs.autoSkip || at.phase != PlayerPhase.Ready || !player.playing) return@collect
                val marker = PlayerMarkers.active(player.positionMs, intro, outro, player.durationMs, lead = 0)
                if (marker == null || !skipped.add(marker.kind)) return@collect
                when {
                    !marker.endsEpisode -> engine.seekTo(marker.skipToMs)
                    at.hasNext && at.prefs.autoNext -> onNext()
                    else -> return@collect
                }
                log.add("Skipped the ${if (marker.kind == MarkerKind.Intro) "opening" else "ending"}")
            }
        }
    }

    private fun spanText(range: TimeRange) = "${formatTime(range.startMs)} to ${formatTime(range.endMs)}"
}
