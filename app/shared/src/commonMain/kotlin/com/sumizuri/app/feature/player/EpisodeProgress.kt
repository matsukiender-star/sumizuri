package com.sumizuri.app.feature.player

import com.sumizuri.app.data.library.LibraryRepository
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.data.text.nowMillis
import com.sumizuri.app.playback.PlayerEngine

// Keeps how far an episode was watched. A title watched in private keeps nothing.
internal class EpisodeProgress(private val engine: PlayerEngine, private val library: LibraryRepository) {
    var incognito = false

    // When the place was kept last, in epoch milliseconds.
    var lastSave = 0L
        private set

    fun start() {
        lastSave = 0
    }

    fun snapshot() = engine.state.value.let { Snapshot(it.positionMs, it.durationMs) }

    // Keeps the place, and marks the episode watched once enough of it was played.
    suspend fun save(here: ChapterPlace?, state: SessionState, at: Snapshot) {
        if (here == null || incognito || state.phase != PlayerPhase.Ready) return
        val fraction = PlaybackProgress.fraction(at.positionMs, at.durationMs) ?: return
        lastSave = nowMillis()
        library.saveProgress(here.titleId, here.id, fraction, fraction * 100 >= state.prefs.watchedAt)
    }
}
