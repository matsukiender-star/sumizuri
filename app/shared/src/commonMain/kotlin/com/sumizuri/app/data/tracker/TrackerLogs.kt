package com.sumizuri.app.data.tracker

import com.sumizuri.app.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

// The log of each tracker is kept on this device only, as everything of sync that belongs to one device is.
private const val LogPrefix = "sync.trackerLog."
private const val LogKept = 30

// Suki: what each run with a tracker did, kept apart from the sync itself.
internal class TrackerLogs(private val settings: SettingsRepository, private val scope: CoroutineScope) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(TrackerLogEntry.serializer())

    // The log of each tracker is read once and shared by the pages that show it, while one does.
    private var shared: Map<TrackerId, Flow<List<TrackerLogEntry>>> = emptyMap()

    fun of(tracker: TrackerId): Flow<List<TrackerLogEntry>> = shared[tracker] ?: settings
        .text(LogPrefix + tracker.id)
        .map(::read)
        .shareIn(scope, SharingStarted.WhileSubscribed(KeepMs.milliseconds), replay = 1)
        .also { shared = shared + (tracker to it) }

    suspend fun record(tracker: TrackerId, entry: TrackerLogEntry) {
        // Read from the settings themselves, as the shared log may still hold what it was a moment ago.
        val before = read(settings.textNow(LogPrefix + tracker.id))
        settings.setText(LogPrefix + tracker.id, json.encodeToString(serializer, (listOf(entry) + before).take(LogKept)))
    }

    private fun read(text: String?): List<TrackerLogEntry> =
        text?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()
}
