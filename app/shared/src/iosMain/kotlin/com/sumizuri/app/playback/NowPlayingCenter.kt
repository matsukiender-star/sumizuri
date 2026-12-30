@file:OptIn(ExperimentalForeignApi::class)

package com.sumizuri.app.playback

import coil3.PlatformContext
import com.sumizuri.app.ui.kit.image.pictureBytes
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.create
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandEvent
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.UIKit.UIImage

// Shows what plays on the lock screen and in the control center of the iPhone, and takes the buttons there and on a headset.
internal class NowPlayingCenter(private val engine: AvEngine, private val scope: CoroutineScope) {
    private val center = MPNowPlayingInfoCenter.defaultCenter()
    private val commands = MPRemoteCommandCenter.sharedCommandCenter()
    private val taken = mutableListOf<Pair<MPRemoteCommand, Any?>>()
    private var playing: NowPlaying? = null
    private var artwork: Pair<String, MPMediaItemArtwork>? = null
    private var loading: Job? = null
    private var told = ""

    fun show(next: NowPlaying?) {
        if (next == null) return release()
        playing = next
        told = ""
        if (taken.isEmpty()) take()
        commands.nextTrackCommand.enabled = next.onNext != null
        commands.previousTrackCommand.enabled = next.onPrevious != null
        val address = next.coverUrl
        if (address.isNullOrBlank() || artwork?.first == address) return
        loading?.cancel()
        loading = scope.launch {
            val bytes = withContext(Dispatchers.Default) {
                runCatching { pictureBytes(PlatformContext.INSTANCE, address, emptyMap()) }.getOrNull()
            }
            val image = bytes?.takeIf { it.isNotEmpty() }?.let { UIImage(data = dataOf(it)) } ?: return@launch
            artwork = address to MPMediaItemArtwork(boundsSize = image.size) { _ -> image }
            told = ""
        }
    }

    // Tells the system where the video is, only when it changed in a way the system cannot count on by itself.
    fun update(state: PlayerState) {
        val now = playing ?: return
        if (state.durationMs <= 0) return
        val rate = if (state.playing) state.speed.toDouble() else 0.0
        val key = "${state.durationMs} $rate ${if (state.playing) state.positionMs / TellEveryMs else state.positionMs}"
        if (key == told) return
        told = key
        val words = mutableMapOf<Any?, Any?>(
            MPMediaItemPropertyTitle to (now.episode ?: now.title),
            MPMediaItemPropertyPlaybackDuration to state.durationMs / 1000.0,
            MPNowPlayingInfoPropertyElapsedPlaybackTime to state.positionMs / 1000.0,
            MPNowPlayingInfoPropertyPlaybackRate to rate,
        )
        if (now.episode != null) words[MPMediaItemPropertyArtist] = now.title
        artwork?.takeIf { it.first == now.coverUrl }?.let { words[MPMediaItemPropertyArtwork] = it.second }
        center.nowPlayingInfo = words
    }

    fun release() {
        loading?.cancel()
        playing = null
        taken.forEach { (command, target) -> command.removeTarget(target) }
        taken.clear()
        center.nowPlayingInfo = null
    }

    private fun take() {
        on(commands.playCommand) { engine.play() }
        on(commands.pauseCommand) { engine.pause() }
        on(commands.togglePlayPauseCommand) { if (engine.state.value.playing) engine.pause() else engine.play() }
        on(commands.nextTrackCommand) { playing?.onNext?.invoke() }
        on(commands.previousTrackCommand) { playing?.onPrevious?.invoke() }
        on(commands.changePlaybackPositionCommand) { event ->
            (event as? MPChangePlaybackPositionCommandEvent)?.let { engine.seekTo((it.positionTime * 1000).toLong()) }
        }
    }

    private fun on(command: MPRemoteCommand, act: (MPRemoteCommandEvent?) -> Unit) {
        command.enabled = true
        taken += command to command.addTargetWithHandler { event ->
            act(event)
            MPRemoteCommandHandlerStatusSuccess
        }
    }

    private fun dataOf(bytes: ByteArray): NSData = bytes.usePinned {
        NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong())
    }

    private companion object {
        // How often the place is told again while the video plays, which also catches a jump.
        const val TellEveryMs = 5_000L
    }
}
