package com.sumizuri.app.data.profile

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.data.account.SyncAccountStore
import com.sumizuri.app.data.language.Languages
import com.sumizuri.app.data.nearby.NearbyHub
import com.sumizuri.app.data.nearby.NearbyStore
import com.sumizuri.app.data.nearby.nearbySupported
import com.sumizuri.app.data.net.Network
import com.sumizuri.app.data.storage.DownloadRoot
import com.sumizuri.app.data.sync.UpdatePlatform
import com.sumizuri.app.data.text.nowMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.Path
import kotlin.time.Duration.Companion.milliseconds

// How long the screens of the profile that was left get to let go of its database before it is closed.
private const val LetGoMs = 600L

// How often the trash is looked through while the app stays open, as it can in the tray.
private const val TrashLookEveryMs = 6 * 60 * 60 * 1000L

// Holds the container of the open profile and opens another one when the person switches. The app draws whatever container is current, so a switch is a new container and a fresh set of screens.
class ProfileHost(val registry: ProfileRegistry, private val open: (Path) -> AppContainer) {
    private val lock = Mutex()

    // Deleting for good can take a while, so it has a lock of its own and never holds up a switch.
    private val purgeLock = Mutex()

    // The switch is not tied to the screen that asked for it, since that screen ends with the switch.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // The network setting is read first, so no network client is made before the router is in place.
    init {
        Network.load(registry.networkFile)
        // Suki: the place the person chose for downloads, backups and updates.
        DownloadRoot.load(registry.downloadsFile)
        Languages.open(registry.languagesFolder)
    }

    // The sync account, one for the whole app, shared by the profile page and the sync page so both always agree. It comes before the first container, which is given it.
    val syncAccounts: SyncAccountStore by lazy { SyncAccountStore(registry.syncFile) }

    // The PINs that keep others out of a profile. They come before the first container too, which starts locked when its profile has one.
    val pins: ProfilePins by lazy { ProfilePins(registry.pinsFile) }
    private val mutable = MutableStateFlow(opened(registry.state.value.active))
    val container: StateFlow<AppContainer> = mutable
    val state: StateFlow<RegistryState> = registry.state

    // Sync with devices nearby, one for the whole app, which syncs whichever profile is open.
    val nearby: NearbyHub by lazy {
        NearbyHub(NearbyStore(registry.nearbyFile), container) { registry.state.value.active.name }
    }

    // Suki: profiles in the trash past their days are deleted for good.
    init {
        scope.launch {
            while (true) {
                registry.expired(nowMillis()).forEach { purge(it.id) }
                delay(TrashLookEveryMs.milliseconds)
            }
        }
    }

    // A container gets the sync account of the app, since one account serves every profile, and the lock of its own profile.
    private fun opened(profile: Profile): AppContainer = open(registry.fileOf(profile)).also {
        it.librarySync.accounts = syncAccounts
        it.lock.profile = ProfileLock(profile.id, pins)
        // Suki: a change also goes to the paired devices nearby, when they sync by themselves.
        if (nearbySupported) it.syncOnChange.nearby = { if (nearby.book.value.auto) nearby.syncAll() }
    }

    // Opens another profile. One with a PIN opens locked, however it was asked for, and the one left is locked again too, as its lock ends with it.
    fun switchTo(id: Long) {
        scope.launch {
            lock.withLock {
                val now = registry.state.value
                val target = now.profiles.firstOrNull { it.id == id } ?: return@withLock
                if (target.id == now.activeId) return@withLock
                val old = mutable.value
                registry.setActive(id)
                mutable.value = opened(target)
                // The notices are about titles of the profile that was left, and so are the lines of the log.
                UpdatePlatform.clearNews()
                if (pins.has(now.activeId)) AppLog.forget()
                AppLog.info("profile", "switched to ${target.name}")
                delay(LetGoMs.milliseconds)
                old.close()
            }
        }
    }

    // Makes a profile from the open one without its library, and opens it. Gives null when the file could not be made.
    suspend fun create(name: String, avatar: String?): Profile? {
        val made = makeProfile(name, avatar)
        if (made != null) switchTo(made.id)
        return made
    }

    private suspend fun makeProfile(name: String, avatar: String?): Profile? = lock.withLock {
        val now = registry.state.value
        // Suki: a new profile never takes the file name a deleted one left things under.
        val file = profileFileName(name, registry.takenFiles())
        try {
            cloneWithoutLibrary(registry.fileOf(now.active), registry.profilesFolder / file)
        } catch (error: Throwable) {
            AppLog.error("profile", "could not make the profile $name", error)
            return@withLock null
        }
        registry.add(name, avatar, file)
    }

    // Moves a profile that is not open to the trash. Gives false for the one that is open or the only one.
    suspend fun delete(id: Long): Boolean = lock.withLock {
        val trashed = registry.trash(id, nowMillis()) ?: return@withLock false
        AppLog.info("profile", "moved ${trashed.name} to the trash")
        true
    }

    fun restore(id: Long) {
        scope.launch { lock.withLock { registry.restore(id, nowMillis()) } }
    }

    // Not tied to the screen that asked, which may close before the files are gone.
    fun deleteNow(id: Long) {
        scope.launch { purge(id) }
    }

    private suspend fun purge(id: Long) {
        try {
            purgeLock.withLock {
                if (!lock.withLock { registry.doom(id) }) return
                val gone = withContext(Dispatchers.IO) { registry.purge(id) }
                // Suki: the PIN of a profile goes with it once its files are gone.
                if (gone) pins.remove(id)
                AppLog.info(
                    "profile",
                    "deleted profile $id from the trash, ${if (gone) "all gone" else "to be tried again"}",
                )
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            AppLog.error("profile", "could not delete profile $id from the trash", error)
        }
    }

    fun rename(id: Long, name: String) = registry.rename(id, name)

    fun setAvatar(id: Long, avatar: String?) {
        val old = registry.state.value.profiles
            .firstOrNull { it.id == id }
            ?.avatar
        registry.setAvatar(id, avatar)
        if (old != avatar) registry.deleteAvatar(old)
    }
}
