package com.sumizuri.app.data.model.rules

import com.sumizuri.app.data.text.localOffsetMillis

private const val HourMs = 3_600_000L

// The hours of the day something may run in, such as from 22 to 7, which goes over midnight. The same hour twice is the whole day.
data class DayWindow(val from: Int = 0, val to: Int = 0) {
    val allDay: Boolean get() = from == to

    fun holds(hour: Int): Boolean = when {
        allDay -> true
        from < to -> hour in from until to
        else -> hour >= from || hour < to
    }

    fun isOpen(now: Long): Boolean = allDay || holds(((now + localOffsetMillis(now)).mod(24 * HourMs) / HourMs).toInt())

    fun write(): String = "$from-$to"

    companion object {
        fun read(text: String?): DayWindow {
            val hours = text.orEmpty().split('-').mapNotNull { it.toIntOrNull()?.takeIf { hour -> hour in 0..23 } }
            return if (hours.size == 2) DayWindow(hours[0], hours[1]) else DayWindow()
        }
    }
}
