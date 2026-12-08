package com.sumizuri.app.data.account

import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.feature.sync.account.DefaultSyncMinutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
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
        // A change written while a sync runs may be that sync's own. It still goes to the server once the sync ends, which then has nothing to send back, but not to the devices nearby, so two devices never answer each other in a loop.
        val duringSync = sync.lock.isLocked
        pending?.cancel()
        pending = scope.launch {
            delay(5.seconds)
            sync.lock.withLock {}
            // A person who turned off syncing by itself gets none here either.
            if (settings.number(SettingKey.SyncEveryMinutes, DefaultSyncMinutes).first() <= 0) return@launch
            sync.syncAuto(SyncWhy.Timer)
            if (!duringSync) nearby?.invoke()
        }
    }
}
