package com.sumizuri.app.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.playback.LocalMiniPlayer
import com.sumizuri.app.playback.NowPlaying
import com.sumizuri.app.playback.PlayerEngine
import com.sumizuri.app.playback.PlayingNow
import com.sumizuri.app.playback.touchPlayer
import com.sumizuri.app.ui.text.numberedUnit
import com.sumizuri.app.ui.tv.LocalTv

// What the system shows of the video and does with it: the controls of the lock screen, the notices and a headset, and whether the sound goes on once the app is out of sight.
@Composable
internal fun PlayerSystemControls(state: SessionState, session: PlayerSession, engine: PlayerEngine, cover: String?) {
    val episode = state.episode
    val name = episode?.let { it.name?.takeIf(String::isNotBlank) ?: numberedUnit(Kind.Anime, it.number) }
    LaunchedEffect(engine, state.titleName, name, cover, state.hasNext, state.hasPrevious) {
        if (state.titleName.isBlank()) return@LaunchedEffect
        engine.setNowPlaying(
            NowPlaying(
                state.titleName,
                name,
                cover,
                onNext = session::nextEpisode.takeIf { state.hasNext },
                onPrevious = session::previousEpisode.takeIf { state.hasPrevious },
            ),
        )
    }
    DisposableEffect(engine) {
        val close = { engine.pause() }
        PlayingNow.onMiniClosed = close
        onDispose { if (PlayingNow.onMiniClosed === close) PlayingNow.onMiniClosed = null }
    }
    // A TV stops when it goes to another app, as nothing shows there what is heard. The small window goes on, and a computer has no such thing.
    val tv = LocalTv.current
    val small by rememberUpdatedState(LocalMiniPlayer.current?.active == true)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (touchPlayer && !small && (tv || !state.prefs.keepPlaying)) engine.pause()
    }
}
