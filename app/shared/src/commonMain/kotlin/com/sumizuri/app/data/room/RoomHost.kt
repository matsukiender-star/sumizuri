package com.sumizuri.app.data.room

import kotlin.math.abs

// A steady room says only this much, so a free server can sleep in between.
private const val BeatMs = 30_000L
private const val GuestGoneMs = 90_000L
private const val LongestWaitMs = 20_000L

// The player of the host still tells its old place this long after a change.
private const val SettleMs = 1_500L
private const val MovedMs = 300L

// A guest this close to the room only pauses or plays, and does not mean to go to another place.
private const val SeekMs = 1_500L

// What the host must do after a step: change its own player, and tell the others.
data class RoomStep(val command: RoomCommand? = null, val send: List<RoomMessage> = emptyList())

// The side of the host, which alone decides the state of the room, so the order of things is the same for everyone. The run is the date it was opened, and all other times are of a clock that never jumps.
class RoomHost(run: Long, media: RoomMedia, now: Long, private val shared: Boolean = false) {
    private class Guest(val name: String, var phase: RoomPhase, var seenAt: Long)

    private val guests = linkedMapOf<String, Guest>()
    private var changedAt = now
    private var openedAt = now
    private var openedStamp = RoomStamp(run, 1)
    private var sentAt = now
    private var loaded = false

    var state = RoomState(openedStamp, media, RoomPlay(false, 0, now), shared = shared, waiting = true)
        private set

    // Goes to another episode, which waits until everyone has it.
    fun open(media: RoomMedia, now: Long): RoomStep {
        loaded = false
        openedAt = now
        guests.values.forEach { it.phase = RoomPhase.Loading }
        val step = change(now, RoomPlay(false, 0, now, state.play.speed), media, waiting = true)
        openedStamp = state.stamp
        return step
    }

    // The video of the host is open and paused at the place to start from.
    fun loaded(durationMs: Long, positionMs: Long, now: Long): RoomStep {
        if (!state.waiting) return RoomStep()
        loaded = true
        val media = state.media.copy(durationMs = durationMs)
        return change(now, state.play.copy(positionMs = positionMs, atMs = now), media, waiting = true)
    }

    // Starts for everyone, without those who are not ready when the host does not want to wait.
    fun start(now: Long): RoomStep {
        if (!state.waiting || !loaded) return RoomStep()
        return change(now, state.play.copy(playing = true, atMs = now)).copy(command = RoomCommand(playing = true))
    }

    // The host used its own controls, which its player already follows.
    fun act(playing: Boolean, positionMs: Long, speed: Float, now: Long): RoomStep =
        if (state.waiting) RoomStep() else change(now, RoomPlay(playing, positionMs, now, speed))

    // How the player of the host is doing. When it stops to load or wanders off, the room goes with it.
    fun observe(player: RoomPlayer, now: Long): RoomStep {
        if (state.waiting || now - changedAt < SettleMs) return RoomStep()
        val moving = player.playing && !player.buffering
        val play = state.play
        val same = moving == play.playing &&
            player.speed == play.speed &&
            abs(player.positionMs - state.positionAt(now)) <= MovedMs
        return if (same) RoomStep() else change(now, RoomPlay(moving, player.positionMs, now, player.speed))
    }

    // Takes a message with who the connection says sent it.
    fun receive(from: String, message: RoomMessage, now: Long): RoomStep {
        val guest = guests[from]
        guest?.seenAt = now
        return when (message) {
            is RoomMessage.Hello -> hello(from, message.name, now)

            is RoomMessage.Ping -> {
                if (guest == null) return RoomStep()
                RoomStep(send = listOf(RoomMessage.Pong(from, message.sentAt, state.stamp.run, now)))
            }

            is RoomMessage.Status -> {
                // What it says of an episode from before does not count for this one.
                if (guest == null || message.stamp < openedStamp || message.stamp > state.stamp) return RoomStep()
                if (guest.phase == message.phase) return RoomStep()
                guest.phase = message.phase
                tell(now)
            }

            is RoomMessage.Ask -> ask(guest, message, now)

            RoomMessage.Bye -> gone(from, now)

            is RoomMessage.State, is RoomMessage.Pong -> RoomStep()
        }
    }

    // The connection says someone left.
    fun gone(id: String, now: Long): RoomStep = if (guests.remove(id) == null) RoomStep() else tell(now)

    // Asked every second or so: lets go of who is silent, starts when everyone is ready, and repeats the state now and then.
    fun tick(now: Long): RoomStep {
        val left = guests.entries.removeAll { now - it.value.seenAt > GuestGoneMs }
        val ready = guests.values.none { it.phase == RoomPhase.Loading } || now - openedAt > LongestWaitMs
        return when {
            state.waiting && loaded && ready -> start(now)
            left || now - sentAt >= BeatMs -> tell(now)
            else -> RoomStep()
        }
    }

    private fun hello(from: String, name: String, now: Long): RoomStep {
        if (from !in guests && guests.size >= MostGuests) return RoomStep()
        // One that comes back may have started again, so it says anew how far it is.
        guests[from] = Guest(name, RoomPhase.Loading, now)
        return tell(now)
    }

    private fun ask(guest: Guest?, ask: RoomMessage.Ask, now: Long): RoomStep {
        val allowed = guest != null && shared && !state.waiting && ask.stamp == state.stamp
        if (!allowed) return RoomStep()
        // Playing and pausing keep the place of the room, unless the guest really went to another.
        val here = state.positionAt(now)
        val seek = ask.positionMs.takeIf { abs(it - here) > SeekMs }
        val command = RoomCommand(ask.playing, seek, ask.speed)
        return change(now, RoomPlay(ask.playing, seek ?: here, now, ask.speed)).copy(command = command)
    }

    private fun change(now: Long, play: RoomPlay, media: RoomMedia = state.media, waiting: Boolean = false): RoomStep {
        changedAt = now
        val stamp = state.stamp.copy(rev = state.stamp.rev + 1)
        state = state.copy(stamp = stamp, media = media, play = play, waiting = waiting)
        return tell(now)
    }

    private fun tell(now: Long): RoomStep {
        sentAt = now
        state = state.copy(members = guests.map { (id, guest) -> RoomMember(id, guest.name, guest.phase) })
        return RoomStep(send = listOf(RoomMessage.State(state)))
    }
}
