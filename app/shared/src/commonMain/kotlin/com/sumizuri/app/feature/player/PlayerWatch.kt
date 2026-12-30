package com.sumizuri.app.feature.player

import com.sumizuri.app.data.text.nowMillis
import com.sumizuri.app.playback.PlayerEngine
import com.sumizuri.app.playback.PlayerProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

// Watches the engine for what the session reacts to while an episode plays: the place to keep every few seconds and at a pause, the end of an episode, and errors.
internal fun CoroutineScope.watchPlayer(
    engine: PlayerEngine,
    log: PlaybackLog,
    ready: () -> Boolean,
    lastSave: () -> Long,
    onSave: suspend () -> Unit,
    onEnded: suspend () -> Unit,
    onProblem: suspend (PlayerProblem, String) -> Unit,
) {
    launch {
        var wasPlaying = false
        engine.state.collect { now ->
            if (!ready()) {
                wasPlaying = now.playing
                return@collect
            }
            if (now.playing && nowMillis() - lastSave() >= SaveEveryMs) onSave()
            if (wasPlaying && !now.playing && !now.ended) onSave()
            wasPlaying = now.playing
        }
    }
    launch {
        engine.state.map { it.buffering }.distinctUntilChanged().collect { buffering ->
            if (ready()) log.add(if (buffering) "Buffering..." else "Buffering done")
        }
    }
    launch {
        engine.state
            .map { it.ended }
            .distinctUntilChanged()
            .collect { if (it && ready()) onEnded() }
    }
    launch {
        engine.state.map { it.problem to it.message }.distinctUntilChanged().collect { (problem, message) ->
            if (problem != null && ready()) onProblem(problem, message.orEmpty())
        }
    }
}
