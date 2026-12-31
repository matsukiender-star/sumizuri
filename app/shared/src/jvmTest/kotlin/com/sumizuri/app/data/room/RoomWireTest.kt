package com.sumizuri.app.data.room

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal val testMedia =
    RoomMedia("source", "https://repo.example", "/show", "/show/1", "A Show", 1.0, durationMs = 1_400_000)

// Suki: what another person sends is read back whole or dropped, and an episode is told apart from another.
class RoomWireTest {
    private fun stateOf(play: RoomPlay, members: List<RoomMember> = emptyList()) =
        RoomMessage.State(RoomState(RoomStamp(7, 3), testMedia, play, members))

    @Test
    fun readsBackEveryKind() {
        val stamp = RoomStamp(7, 3)
        val all = listOf(
            RoomMessage.Hello("Suki"),
            RoomMessage.Status(stamp, RoomPhase.Missing),
            RoomMessage.Ask(stamp, true, 5_000, 1.5f),
            RoomMessage.Ping(12),
            RoomMessage.Bye,
            stateOf(RoomPlay(true, 5_000, 99), listOf(RoomMember("a", "Suki", RoomPhase.Ready))),
            RoomMessage.Pong("a", 12, 7, 99),
        )
        for (message in all) assertEquals(message, RoomWire.read(RoomWire.write(message)))
    }

    @Test
    fun dropsWhatMakesNoSense() {
        assertNull(RoomWire.read("hello"))
        assertNull(RoomWire.read("""{"type":"dance"}"""))
        assertNull(RoomWire.read("""{"type":"hello","name":"${"a".repeat(20_000)}"}"""))
        assertNull(RoomWire.read(RoomWire.write(RoomMessage.Ask(RoomStamp(1, 1), true, -1, 1f))))
        assertNull(RoomWire.read(RoomWire.write(RoomMessage.Ask(RoomStamp(1, 1), true, 0, 50f))))
        assertNull(RoomWire.read(RoomWire.write(stateOf(RoomPlay(true, Long.MAX_VALUE, 0)))))
        val crowd = List(MostGuests + 1) { RoomMember("$it", "x") }
        assertNull(RoomWire.read(RoomWire.write(stateOf(RoomPlay(true, 0, 0), crowd))))
    }

    @Test
    fun cleansNamesAndIgnoresNewFields() {
        val read = RoomWire.read("""{"type":"hello","name":"  Su\nki${"i".repeat(90)}","color":"red"}""")
        val name = assertNotNull(read as? RoomMessage.Hello).name
        assertEquals(40, name.length)
        assertEquals("Suki", name.take(4))
    }

    @Test
    fun tellsEpisodesApart() {
        val elsewhere = testMedia.copy(source = "other", episode = "/x/1", name = "a show!")
        assertEquals(RoomFit.Same, testMedia.fitOf(testMedia.copy(durationMs = 0)))
        assertEquals(RoomFit.Likely, testMedia.fitOf(elsewhere))
        assertEquals(RoomFit.OtherCut, testMedia.fitOf(elsewhere.copy(durationMs = 1_430_000)))
        assertEquals(RoomFit.Different, testMedia.fitOf(elsewhere.copy(number = 2.0)))
        // The list knows better than the name, such as for a second season of the same name.
        val listed = testMedia.copy(malId = 10, malEpisode = 1)
        assertEquals(RoomFit.Different, listed.fitOf(elsewhere.copy(malId = 11, malEpisode = 1)))
        assertEquals(RoomFit.Likely, listed.fitOf(elsewhere.copy(name = "Otro nombre", malId = 10, malEpisode = 1)))
    }
}
