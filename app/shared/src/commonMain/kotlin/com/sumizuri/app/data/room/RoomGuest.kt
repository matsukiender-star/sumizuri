package com.sumizuri.app.data.room

// With no word from the host for this long, it is taken to be gone.
private const val HostGoneMs = 90_000L

// The side of a guest: keeps the newest state of the host and says what the player here must do. The times are of the clock of this device that never jumps.
class RoomGuest(private val myId: String, private val hostId: String) {
    private val clock = RoomClock()
    private val follow = RoomFollow()
    private var heardAt: Long? = null

    var state: RoomState? = null
        private set

    // Takes a message with who the connection says sent it. True when the state of the room changed.
    fun receive(from: String, message: RoomMessage, now: Long): Boolean {
        if (from != hostId) return false
        heardAt = now
        return when (message) {
            is RoomMessage.State -> take(message.state)

            is RoomMessage.Pong -> {
                val mine = message.to == myId && message.run == state?.stamp?.run
                if (mine) clock.add(message.sentAt, message.hostAt, now)
                false
            }

            else -> false
        }
    }

    // An older state that comes late is dropped. The same one again is taken, as its list of members may be newer.
    private fun take(next: RoomState): Boolean {
        val before = state
        if (before != null && next.stamp < before.stamp) return false
        if (next == before) return false
        // The clock of a host that started again counts from another zero.
        if (before?.stamp?.run != next.stamp.run) clock.clear()
        if (before?.media?.episode != next.media.episode) follow.reset()
        state = next
        return true
    }

    // What the player here must do now, asked each time it tells its place.
    fun follow(player: RoomPlayer, now: Long): RoomCommand? =
        state?.let { follow.step(it, player, clock.hostTime(now), now) }

    // The message that asks to change how the room plays, or null when guests may not. The speed stays that of the room, as the player here may be catching up.
    fun ask(playing: Boolean, positionMs: Long, speed: Float? = null): RoomMessage.Ask? = state
        ?.takeIf { it.shared && !it.waiting }
        ?.let { RoomMessage.Ask(it.stamp, playing, positionMs, speed ?: it.play.speed) }

    fun status(phase: RoomPhase): RoomMessage.Status? = state?.let { RoomMessage.Status(it.stamp, phase) }

    // The device slept or the connection came back, so the answers from before say nothing about the time now.
    fun reconnected() = clock.clear()

    fun hostGone(now: Long): Boolean = heardAt?.let { now - it > HostGoneMs } == true
}
