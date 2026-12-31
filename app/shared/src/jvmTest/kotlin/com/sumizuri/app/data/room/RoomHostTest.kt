package com.sumizuri.app.data.room

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Suki: the host alone decides the order of things, waits for everyone, and lets go of who is silent.
class RoomHostTest {
    private fun host(shared: Boolean = false) = RoomHost(1, testMedia, 0, shared)

    private fun playing(shared: Boolean = false) = host(shared).apply {
        receive("a", RoomMessage.Hello("A"), 0)
        receive("b", RoomMessage.Hello("B"), 0)
        loaded(1_400_000, 10_000, 0)
        start(0)
    }

    @Test
    fun waitsForEveryoneThenStarts() {
        val host = host()
        host.receive("a", RoomMessage.Hello("A"), 0)
        host.tick(100)
        assertTrue(host.state.waiting)
        host.loaded(1_400_000, 10_000, 200)
        host.tick(300)
        assertTrue(host.state.waiting)
        host.receive("a", RoomMessage.Status(host.state.stamp, RoomPhase.Ready), 400)
        assertEquals(RoomCommand(playing = true), host.tick(500).command)
        assertFalse(host.state.waiting)
        assertEquals(12_000, host.state.positionAt(2_500))
    }

    @Test
    fun doesNotWaitForeverNorForWhoLacksTheSource() {
        val slow = host()
        slow.receive("a", RoomMessage.Hello("A"), 0)
        slow.loaded(1_400_000, 0, 0)
        slow.tick(20_000)
        assertTrue(slow.state.waiting)
        slow.tick(20_001)
        assertFalse(slow.state.waiting)
        val lacking = host()
        lacking.receive("a", RoomMessage.Hello("A"), 0)
        lacking.receive("a", RoomMessage.Status(lacking.state.stamp, RoomPhase.Missing), 1)
        lacking.loaded(1_400_000, 0, 2)
        lacking.tick(3)
        assertFalse(lacking.state.waiting)
    }

    @Test
    fun readyForTheEpisodeBeforeDoesNotCount() {
        val host = playing()
        val old = host.state.stamp
        host.open(testMedia.copy(episode = "/show/2", number = 2.0), 5_000)
        host.receive("a", RoomMessage.Status(old, RoomPhase.Ready), 5_100)
        assertTrue(host.state.members.all { it.phase == RoomPhase.Loading })
        assertFalse(host.state.play.playing)
    }

    @Test
    fun ofTwoAsksAtOnceTheFirstWins() {
        val host = playing(shared = true)
        val seen = host.state.stamp
        val first = host.receive("a", RoomMessage.Ask(seen, true, 60_000, 1f), 1_000)
        val second = host.receive("b", RoomMessage.Ask(seen, false, 11_000, 1f), 1_001)
        assertEquals(60_000, first.command?.seekMs)
        assertEquals(RoomStep(), second)
        assertTrue(host.state.play.playing)
    }

    @Test
    fun aPauseKeepsThePlaceOfTheRoom() {
        val host = playing(shared = true)
        host.receive("a", RoomMessage.Ask(host.state.stamp, false, 11_400, 1f), 1_000)
        assertEquals(11_000, host.state.positionAt(9_000))
    }

    @Test
    fun onlyMembersOfASharedRoomMayAsk() {
        val closed = playing()
        assertEquals(RoomStep(), closed.receive("a", RoomMessage.Ask(closed.state.stamp, false, 0, 1f), 1_000))
        val shared = playing(shared = true)
        assertEquals(RoomStep(), shared.receive("x", RoomMessage.Ask(shared.state.stamp, false, 0, 1f), 1_000))
    }

    @Test
    fun theRoomStopsWhileTheHostLoads() {
        val host = playing()
        assertEquals(RoomStep(), host.observe(RoomPlayer(true, false, 15_100, 1f), 5_000))
        host.observe(RoomPlayer(true, true, 15_000, 1f), 5_000)
        assertFalse(host.state.play.playing)
        host.observe(RoomPlayer(true, false, 15_000, 1f), 8_000)
        assertEquals(16_000, host.state.positionAt(9_000))
    }

    @Test
    fun saysLittleAndForgetsWhoIsSilent() {
        val host = playing()
        var sent = 0
        for (now in 1_000L..90_000L step 1_000) {
            host.receive("a", RoomMessage.Ping(now), now)
            sent += host.tick(now).send.size
        }
        assertEquals(3, sent)
        host.tick(91_000)
        assertEquals(listOf("a"), host.state.members.map { it.id })
    }

    @Test
    fun aFullRoomTakesNobodyElse() {
        val host = host()
        repeat(MostGuests + 3) { host.receive("g$it", RoomMessage.Hello("$it"), 0) }
        assertEquals(MostGuests, host.state.members.size)
        host.receive("g0", RoomMessage.Hello("again"), 1)
        assertEquals(
            "again",
            host.state.members
                .first()
                .name,
        )
    }
}
