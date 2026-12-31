package com.sumizuri.app.data.room

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// The most people who follow one host.
const val MostGuests = 10

private const val LargestMessage = 16_384
private const val LongestName = 40
private const val LongestText = 2_000
private const val LongestVideoMs = 24 * 60 * 60 * 1000L
private val Speeds = 0.25f..4f

// Orders what a host says: the run is when the host opened the room, so one that starts again counts anew without being taken for old, and the revision grows with each change.
@Serializable
data class RoomStamp(val run: Long, val rev: Long) : Comparable<RoomStamp> {
    override fun compareTo(other: RoomStamp): Int = compareValuesBy(this, other, RoomStamp::run, RoomStamp::rev)
}

// What plays, or should: where it was at a moment of the clock of the host, so everyone can work out where it is now without being told again.
@Serializable
data class RoomPlay(val playing: Boolean, val positionMs: Long, val atMs: Long, val speed: Float = 1f) {
    fun positionAt(hostNow: Long): Long =
        if (playing) positionMs + ((hostNow - atMs).coerceAtLeast(0) * speed.toDouble()).toLong() else positionMs
}

// How far a guest is with the episode. Missing means no source here has it.
@Serializable
enum class RoomPhase { Loading, Ready, Missing }

@Serializable
data class RoomMember(val id: String, val name: String, val phase: RoomPhase = RoomPhase.Loading)

// The whole state of a room, sent complete each time so a lost message never leaves anyone behind.
@Serializable
data class RoomState(
    val stamp: RoomStamp,
    val media: RoomMedia,
    val play: RoomPlay,
    val members: List<RoomMember> = emptyList(),
    // Whether guests may play, pause and seek for everyone.
    val shared: Boolean = false,
    // Held paused until everyone has the episode open.
    val waiting: Boolean = false,
) {
    fun positionAt(hostNow: Long): Long {
        val at = play.positionAt(hostNow)
        return if (media.durationMs > 0) at.coerceAtMost(media.durationMs) else at
    }
}

@Serializable
sealed interface RoomMessage {
    // From a guest: who comes in or comes back.
    @Serializable
    @SerialName("hello")
    data class Hello(val name: String) : RoomMessage

    // From a guest: how far it is with the episode of this stamp.
    @Serializable
    @SerialName("status")
    data class Status(val stamp: RoomStamp, val phase: RoomPhase) : RoomMessage

    // From a guest: how it should play. The host drops it when the room changed since that stamp, so of two at once the first wins.
    @Serializable
    @SerialName("ask")
    data class Ask(val stamp: RoomStamp, val playing: Boolean, val positionMs: Long, val speed: Float) : RoomMessage

    // From a guest: what time it is there.
    @Serializable
    @SerialName("ping")
    data class Ping(val sentAt: Long) : RoomMessage

    @Serializable
    @SerialName("bye")
    data object Bye : RoomMessage

    // From the host.
    @Serializable
    @SerialName("state")
    data class State(val state: RoomState) : RoomMessage

    @Serializable
    @SerialName("pong")
    data class Pong(val to: String, val sentAt: Long, val run: Long, val hostAt: Long) : RoomMessage
}

// The messages as text. What comes from another person is checked here, once, before anything uses it.
object RoomWire {
    private val json = Json { ignoreUnknownKeys = true }

    fun write(message: RoomMessage): String = json.encodeToString(RoomMessage.serializer(), message)

    // Nothing for a message that is too long, broken, of a kind this version does not know, or with values that make no sense.
    fun read(text: String): RoomMessage? {
        if (text.length > LargestMessage) return null
        val message = runCatching { json.decodeFromString(RoomMessage.serializer(), text) }.getOrNull() ?: return null
        return when (message) {
            is RoomMessage.Hello -> message.copy(name = cleanName(message.name))
            is RoomMessage.Ask -> message.takeIf { fits(it.positionMs, it.speed) }
            is RoomMessage.State -> message.takeIf { fits(it.state) }?.let { RoomMessage.State(cleaned(it.state)) }
            else -> message
        }
    }

    private fun cleaned(state: RoomState) =
        state.copy(members = state.members.map { it.copy(name = cleanName(it.name)) })

    private fun fits(state: RoomState): Boolean = fits(state.play.positionMs, state.play.speed) &&
        state.members.size <= MostGuests &&
        state.media.durationMs in 0..LongestVideoMs &&
        state.media.number.isFinite() &&
        with(state.media) { listOfNotNull(source, repo, title, episode, name) }.all { it.length <= LongestText }

    // A speed that is no number is in no range.
    private fun fits(positionMs: Long, speed: Float): Boolean = positionMs in 0..LongestVideoMs && speed in Speeds

    private fun cleanName(name: String): String = name.filterNot(Char::isISOControl).trim().take(LongestName)
}
