package com.sumizuri.app.data.room

import kotlin.math.abs

// Below this nobody notices, and the players only tell their place every quarter of a second.
private const val NearMs = 300L

// A speed that was changed to catch up goes back once this close.
private const val CaughtUpMs = 100L
private const val PausedNearMs = 150L

// Further away than this it jumps, as catching up by speed would take over half a minute.
private const val FarMs = 1_500L
private const val Nudge = 0.05f

// After a jump the player is left alone for a moment, as it still tells its old place.
private const val SettleMs = 1_000L
private const val FirstGapMs = 5_000L
private const val LongestGapMs = 60_000L
private const val LongestLeadMs = 8_000L
private const val SameSpeed = 0.005f

// How the player here is doing.
data class RoomPlayer(val playing: Boolean, val buffering: Boolean, val positionMs: Long, val speed: Float)

// What to do with the player here. Only what must change is set.
data class RoomCommand(val playing: Boolean? = null, val seekMs: Long? = null, val speed: Float? = null) {
    val empty: Boolean get() = playing == null && seekMs == null && speed == null
}

// Keeps the player of a guest with the host: a small gap is closed with a speed nobody hears, a large one with a jump.
internal class RoomFollow {
    private var nudging = false
    private var quietUntil = Long.MIN_VALUE
    private var nextJump = Long.MIN_VALUE
    private var gap = FirstGapMs

    // How long this device takes to go on after a jump, learned from the last one, so the next lands on time.
    private var lead = 0L
    private var landing = false

    fun reset() {
        nudging = false
        quietUntil = Long.MIN_VALUE
        nextJump = Long.MIN_VALUE
        gap = FirstGapMs
        landing = false
    }

    // What brings the player to the state of the room, or null when nothing should change. The time of the host is null while it is not known.
    fun step(state: RoomState, player: RoomPlayer, hostNow: Long?, now: Long): RoomCommand? {
        val command = if (state.play.playing) {
            if (hostNow == null) return null
            playing(state, player, hostNow, now)
        } else {
            paused(state, player, now)
        }
        return command?.takeUnless(RoomCommand::empty)
    }

    private fun paused(state: RoomState, player: RoomPlayer, now: Long): RoomCommand {
        nudging = false
        landing = false
        val at = state.play.positionMs
        val off = abs(player.positionMs - at) > PausedNearMs
        // Only one jump at a time, as the place of the player lags behind it.
        val seek = off && !player.buffering && now >= quietUntil
        if (seek) quietUntil = now + SettleMs
        return RoomCommand(
            playing = false.takeIf { player.playing },
            seekMs = at.takeIf { seek },
            speed = speedFor(state.play.speed, player),
        )
    }

    private fun playing(state: RoomState, player: RoomPlayer, hostNow: Long, now: Long): RoomCommand? {
        val start = true.takeIf { !player.playing }
        if (player.buffering || now < quietUntil) return RoomCommand(playing = start)
        val target = state.positionAt(hostNow)
        val drift = player.positionMs - target
        if (landing) {
            landing = false
            lead = (lead - drift).coerceIn(0, LongestLeadMs)
        }
        val far = abs(drift)
        // Right after a jump everyone is close. Only a device still close once it could jump again keeps up.
        if (far <= NearMs && now >= nextJump) gap = FirstGapMs
        if (far > FarMs && now >= nextJump) {
            nudging = false
            landing = true
            quietUntil = now + SettleMs
            // A device that cannot keep up jumps less and less, and not in a loop.
            nextJump = now + gap
            gap = (gap * 2).coerceAtMost(LongestGapMs)
            return RoomCommand(start, target + lead, speedFor(state.play.speed, player))
        }
        nudging = far > if (nudging) CaughtUpMs else NearMs
        val change = when {
            !nudging -> 1f
            drift > 0 -> 1f - Nudge
            else -> 1f + Nudge
        }
        return RoomCommand(playing = start, speed = speedFor(state.play.speed * change, player))
    }

    private fun speedFor(wanted: Float, player: RoomPlayer): Float? =
        wanted.takeIf { abs(it - player.speed) > SameSpeed }
}
