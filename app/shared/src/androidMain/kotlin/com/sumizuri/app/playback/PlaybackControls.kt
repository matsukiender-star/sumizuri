package com.sumizuri.app.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sumizuri.app.core.quietly
import com.sumizuri.app.data.sync.noticeIcon
import com.sumizuri.app.ui.kit.image.buildImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

// How far into an episode the previous button still goes to the episode before. Later it goes to the start first.
private const val PreviousWithinMs = 5_000L

// The most points on a side of the cover, as the lock screen needs no more and the system refuses big ones.
private const val CoverSide = 512

// The video as the system sees it: with its title and cover, and with buttons for the next and the previous episode, which the video by itself knows nothing of.
private class ControlledPlayer(player: Player) : ForwardingSimpleBasePlayer(player) {
    var playing: NowPlaying? = null
        private set
    private var words = MediaMetadata.EMPTY

    fun show(next: NowPlaying?, cover: ByteArray?) {
        playing = next
        words = MediaMetadata
            .Builder()
            .setTitle(next?.episode ?: next?.title)
            .setArtist(next?.title.takeIf { next?.episode != null })
            .setMediaType(MediaMetadata.MEDIA_TYPE_VIDEO)
            .apply { cover?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
            .build()
        invalidateState()
    }

    override fun getState(): State {
        val now = super.getState()
        val commands = now.availableCommands
            .buildUpon()
            .addIf(Player.COMMAND_SEEK_TO_NEXT, playing?.onNext != null)
            .addIf(Player.COMMAND_SEEK_TO_PREVIOUS, playing?.onPrevious != null)
        if (playing?.onNext == null) commands.remove(Player.COMMAND_SEEK_TO_NEXT)
        val state = now.buildUpon().setAvailableCommands(commands.build())
        if (!player.currentTimeline.isEmpty) {
            state.setPlaylist(player.currentTimeline, player.currentTracks, words)
        }
        return state.build()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val to = when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT -> playing?.onNext
            Player.COMMAND_SEEK_TO_PREVIOUS -> playing?.onPrevious.takeIf { player.currentPosition < PreviousWithinMs }
            else -> null
        }
        if (to == null) return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
        to()
        return Futures.immediateVoidFuture()
    }
}

// Tells one player from the next, as the one before may still be closing when a new one opens.
private var count = 0

// Gives the system the controls of what plays: its place on the lock screen and in the notices, and the buttons of a headset, a watch or a car.
internal class PlaybackControls(private val context: Context, player: Player, private val scope: CoroutineScope) {
    private val controlled = ControlledPlayer(player)
    private var session: MediaSession? = null
    private var cover: Pair<String, ByteArray>? = null
    private var coverLoad: Job? = null

    fun show(next: NowPlaying?) {
        if (next == null) return release()
        val known = cover?.takeIf { it.first == next.coverUrl }?.second
        controlled.show(next, known)
        if (session == null) start()
        val address = next.coverUrl
        if (known != null || address.isNullOrBlank()) return
        coverLoad?.cancel()
        coverLoad = scope.launch {
            val picture = loadCover(address) ?: return@launch
            cover = address to picture
            controlled.playing?.let { controlled.show(it, picture) }
        }
    }

    private fun start() {
        val made = MediaSession.Builder(context, controlled).setId("player${count++}")
        // A tap on the controls comes back to the app as it was left.
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
            launch.setPackage(null)
            made.setSessionActivity(PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE))
        }
        session = made.build()
        PlaybackService.session = session
        // The service shows the notice and keeps the sound going while the app is out of sight. A TV has none, and only takes the buttons.
        quietly { context.startService(Intent(context, PlaybackService::class.java)) }
    }

    fun release() {
        coverLoad?.cancel()
        val old = session ?: return
        session = null
        PlaybackService.end(old)
        old.release()
    }

    private suspend fun loadCover(address: String): ByteArray? {
        val request = buildImageRequest(context, address)
            .newBuilder()
            .size(CoverSide, CoverSide)
            .allowHardware(false)
            .build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return null
        val out = ByteArrayOutputStream()
        result.image.toBitmap().compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }
}

// Runs while a video plays, so the system leaves it going when the screen is off, and shows its controls.
class PlaybackService : MediaSessionService() {
    override fun onCreate() {
        super.onCreate()
        running = this
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider
                .Builder(
                    this,
                ).build()
                .apply { setSmallIcon(noticeIcon(this@PlaybackService)) },
        )
        session?.let(::addSession)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val now = session
        if (now == null) {
            stopSelf()
        } else if (!isSessionAdded(now)) {
            addSession(now)
        }
        // Nothing is left to play once the app itself was ended, so the service is not started again.
        return START_NOT_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    // Swiping the app away ends the video with it.
    override fun onTaskRemoved(rootIntent: Intent?) {
        session?.player?.pause()
        stopSelf()
    }

    override fun onDestroy() {
        running = null
        super.onDestroy()
    }

    companion object {
        internal var session: MediaSession? = null
        private var running: PlaybackService? = null

        internal fun end(old: MediaSession) {
            if (session === old) session = null
            running?.let {
                if (it.isSessionAdded(old)) it.removeSession(old)
                if (session == null) it.stopSelf()
            }
        }
    }
}
