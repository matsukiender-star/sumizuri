package com.sumizuri.app.data.account

import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.feature.sync.account.DefaultSyncMinutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

// Suki: a change to the library, the shelves, favorites, read marks or bookmarks goes to the other devices a few seconds later, through the sync server and to paired devices nearby, so another device sees it soon. A burst of changes waits for the last one.
class SyncOnChange(
    private val scope: CoroutineScope,
    private val sync: LibrarySyncer,
    private val settings: SettingsRepository,
) {
    // Syncs with the paired devices nearby, set by the profile host.
    var nearby: (() -> Unit)? = null
    private var pending: Job? = null

    fun changed() {
        // What a sync writes is not sent back. ponytail: a change made while a sync runs waits for the next timer.
        if (sync.lock.isLocked) return
        pending?.cancel()
        pending = scope.launch {
            delay(5.seconds)
            if (sync.lock.isLocked) return@launch
            // A person who turned off syncing by itself gets none here either.
            if (settings.number(SettingKey.SyncEveryMinutes, DefaultSyncMinutes).first() <= 0) return@launch
            sync.syncAuto(SyncWhy.Timer)
            nearby?.invoke()
        }
    }
}
