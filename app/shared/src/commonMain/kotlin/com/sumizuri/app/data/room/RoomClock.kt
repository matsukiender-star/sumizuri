package com.sumizuri.app.data.room

private const val KeptSamples = 8
private const val SlowestTripMs = 5_000L

// Tells the time of the host from here, so nobody needs a clock that is right. All times must come from a clock that never jumps, not from the date of the device.
class RoomClock {
    private class Sample(val tripMs: Long, val offsetMs: Long)

    private val samples = ArrayDeque<Sample>()

    val known: Boolean get() = samples.isNotEmpty()

    // One question and its answer: when it left, the time of the host in it, and when it came back. The host is taken to have answered halfway.
    fun add(sentAt: Long, hostAt: Long, receivedAt: Long) {
        val trip = receivedAt - sentAt
        if (trip !in 0..SlowestTripMs) return
        if (samples.size == KeptSamples) samples.removeFirst()
        samples.addLast(Sample(trip, hostAt - (sentAt + trip / 2)))
    }

    // The quickest trip is the one that says the least wrong time, as its answer had the least time to be late.
    fun hostTime(now: Long): Long? = samples.minByOrNull { it.tripMs }?.let { now + it.offsetMs }

    fun clear() = samples.clear()
}
