package com.sumizuri.app.data.room

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Suki: a guest takes only the newest word of the host, and its player ends up with that of the host.
class RoomGuestTest {
    private fun state(run: Long, rev: Long, play: RoomPlay = RoomPlay(true, 10_000, 0)) =
        RoomMessage.State(RoomState(RoomStamp(run, rev), testMedia, play, shared = true))

    @Test
    fun takesTheNewestOnlyAndOnlyFromTheHost() {
        val guest = RoomGuest("me", "host")
        assertFalse(guest.receive("other", state(1, 9), 0))
        assertTrue(guest.receive("host", state(1, 5), 0))
        assertFalse(guest.receive("host", state(1, 4), 0))
        assertFalse(guest.receive("host", state(1, 5), 0))
        // A host that started again counts from one, and still is the newest.
        assertTrue(guest.receive("host", state(2, 1), 0))
        assertEquals(RoomStamp(2, 1), guest.state?.stamp)
    }

    @Test
    fun theQuickestAnswerTellsTheTime() {
        val clock = RoomClock()
        assertNull(clock.hostTime(0))
        clock.add(sentAt = 0, hostAt = 5_900, receivedAt = 1_000)
        clock.add(sentAt = 2_000, hostAt = 7_020, receivedAt = 2_040)
        clock.add(sentAt = 3_000, hostAt = 9_000, receivedAt = 2_000)
        assertEquals(15_000, clock.hostTime(10_000))
    }

    @Test
    fun doesNothingBeforeItKnowsTheTimeButPausesAnyway() {
        val guest = RoomGuest("me", "host")
        val player = RoomPlayer(true, false, 0, 1f)
        assertNull(guest.follow(player, 0))
        guest.receive("host", state(1, 1), 0)
        assertNull(guest.follow(player, 0))
        guest.receive("host", state(1, 2, RoomPlay(false, 8_000, 0)), 0)
        assertEquals(RoomCommand(playing = false, seekMs = 8_000), guest.follow(player, 0))
    }

    @Test
    fun answersOfAHostBeforeItsRestartDoNotCount() {
        val guest = RoomGuest("me", "host")
        guest.receive("host", state(2, 1), 0)
        guest.receive("host", RoomMessage.Pong("me", 0, run = 1, hostAt = 90_000), 10)
        guest.receive("host", RoomMessage.Pong("you", 0, run = 2, hostAt = 90_000), 10)
        assertNull(guest.follow(RoomPlayer(true, false, 0, 1f), 10))
    }

    @Test
    fun asksWithTheSpeedOfTheRoom() {
        val guest = RoomGuest("me", "host")
        assertNull(guest.ask(false, 0))
        guest.receive("host", state(1, 1), 0)
        assertEquals(1f, assertNotNull(guest.ask(false, 0)).speed)
        assertFalse(guest.hostGone(90_000))
        assertTrue(guest.hostGone(90_001))
    }

    // A player that takes a while to go on after a jump, and tells its place four times a second.
    private class FakePlayer(var at: Double, val loadMs: Long, val rate: Double = 1.0) {
        var playing = false
        var speed = 1f
        var jumps = 0
        private var loading = 0L

        fun pass(ms: Long) {
            if (loading > 0) {
                loading -= ms
            } else if (playing) {
                at += ms * speed * rate
            }
        }

        fun told() = RoomPlayer(playing, loading > 0, at.toLong(), speed)

        fun run(command: RoomCommand) {
            command.playing?.let { playing = it }
            command.speed?.let { speed = it }
            command.seekMs?.let {
                at = it.toDouble()
                loading = loadMs
                jumps++
            }
        }
    }

    // Runs a guest for some minutes, with a host whose clock is far off and a connection of uneven delay, and gives how far it was in the last minute.
    private fun watch(player: FakePlayer, minutes: Int = 5): Long {
        val random = Random(4)
        val hostAhead = 7_654_321L
        val guest = RoomGuest("me", "host")
        val room = RoomPlay(true, 300_000, hostAhead)
        guest.receive("host", state(1, 1, room), 0)
        var worst = 0L
        val end = minutes * 60_000L
        for (now in 0..end step 250) {
            player.pass(250)
            if (now < 1_000 || now % 30_000 == 0L) {
                val there = random.nextLong(20, 200)
                val back = random.nextLong(20, 200)
                guest.receive("host", RoomMessage.Pong("me", now, 1, now + there + hostAhead), now + there + back)
            }
            guest.follow(player.told(), now)?.let(player::run)
            if (now > end - 60_000) worst = maxOf(worst, abs(player.at.toLong() - room.positionAt(now + hostAhead)))
        }
        return worst
    }

    @Test
    fun endsUpWithTheHost() {
        for (load in listOf(0L, 700L, 3_000L)) {
            val player = FakePlayer(0.0, load)
            assertTrue(watch(player) < 500, "a load of $load ms")
            assertTrue(player.jumps <= 3, "${player.jumps} jumps with a load of $load ms")
        }
    }

    @Test
    fun aSmallGapNeedsNoJump() {
        val player = FakePlayer(301_000.0, 700).apply { playing = true }
        assertTrue(watch(player) < 500)
        assertEquals(0, player.jumps)
        assertEquals(1f, player.speed)
    }

    @Test
    fun aDeviceThatCannotKeepUpDoesNotJumpInALoop() {
        val player = FakePlayer(300_000.0, 1_000, rate = 0.5)
        watch(player, minutes = 10)
        assertTrue(player.jumps in 3..14, "${player.jumps} jumps")
    }
}
