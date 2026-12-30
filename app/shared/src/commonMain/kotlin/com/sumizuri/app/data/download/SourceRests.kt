package com.sumizuri.app.data.download

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

// When a chapter of each source was last done, so a source can be left alone for a moment between chapters.
internal class SourceRests {
    private val doneAt = MutableStateFlow<Map<String, Long>>(emptyMap())

    fun done(sourceId: String, now: Long) = doneAt.update { it + (sourceId to now) }

    // The sources that rest now.
    fun resting(now: Long, seconds: Int): Set<String> =
        if (seconds <= 0) emptySet() else doneAt.value.filterValues { now - it < seconds * 1000L }.keys

    // How long until the next of them is ready, or null when none rests.
    fun nextIn(now: Long, seconds: Int): Long? =
        resting(now, seconds).minOfOrNull { seconds * 1000L - (now - doneAt.value.getValue(it)) }?.coerceAtLeast(1L)
}
