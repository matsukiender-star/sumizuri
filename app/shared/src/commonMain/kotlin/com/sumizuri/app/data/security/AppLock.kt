package com.sumizuri.app.data.security

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.profile.PinAnswer
import com.sumizuri.app.data.profile.ProfileLock
import com.sumizuri.app.data.profile.waitAfter
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.text.nowMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

// When the app hides itself from screenshots and the list of recent apps: never, only while incognito, or always.
enum class SecureScreen { Off, Incognito, Always }

// The choices of the lock: whether it is on, how long the app may be away before it locks again, whether a PIN is set, and when the screen is hidden.
data class LockPrefs(
    val on: Boolean = false,
    // Seconds away before the lock comes back, 0 for every time, or -1 for only when the app starts.
    val afterSeconds: Int = 0,
    val hasPin: Boolean = false,
    val secureScreen: SecureScreen = SecureScreen.Off,
)

val LockAfterChoices = listOf(0, 60, 300, 900, 1800, 3600, -1)

// The lock of the app. It starts locked when it is on, locks again when the app was away for longer than the person allows, and opens with the lock of the system or, where there is none, with a PIN. A PIN is kept only as a salted hash.
class AppLock(private val settings: SettingsRepository, private val scope: CoroutineScope) {
    val prefs: Flow<LockPrefs> = settings.prefixed(SettingKey.SecurityPrefix).map { saved ->
        LockPrefs(
            on = saved[SettingKey.LockOn] == "true",
            afterSeconds = saved[SettingKey.LockAfter]?.toIntOrNull() ?: 0,
            hasPin = !saved[SettingKey.LockPin].isNullOrBlank(),
            secureScreen =
            SecureScreen.entries.firstOrNull { it.name == saved[SettingKey.SecureScreen] } ?: SecureScreen.Off,
        )
    }

    // Null until the choices are read, so nothing of the library shows for a moment before the lock.
    private val mutableLocked = MutableStateFlow<Boolean?>(null)
    val locked: StateFlow<Boolean?> = mutableLocked

    // The lock of the profile itself, set by the profile host before the profile is shown. It is told of the app going away together with this one.
    @Volatile
    var profile: ProfileLock? = null

    // Whether notices leave out names, since the profile has a PIN of its own.
    val hidesNames: Boolean get() = profile?.hasPin == true

    // When the app went away, or null while it is in front.
    private var awayAt: Long? = null

    // True while the lock of the system is on the screen, which takes the app away for a moment without that counting.
    private var prompting = false

    init {
        scope.launch { mutableLocked.value = canLock(prefs.first()) }
    }

    // A lock that cannot be opened is not shown: the system lock was taken off the device, or the PIN is missing.
    private fun canLock(now: LockPrefs): Boolean =
        now.on && (if (DeviceUnlock.usesSystem) DeviceUnlock.available() else now.hasPin)

    // The app went to the background, or its window lost the focus. A locked app is already locked, so the screen of the system lock, which also takes the app away, does not count.
    fun onAway() {
        profile?.onAway()
        if (mutableLocked.value == false && awayAt == null && !prompting) awayAt = nowMillis()
    }

    fun onBack() {
        profile?.onBack()
        prompting = false
        val at = awayAt ?: return
        awayAt = null
        scope.launch {
            val now = prefs.first()
            if (canLock(now) && now.afterSeconds >= 0 &&
                nowMillis() - at >= now.afterSeconds * 1000L
            ) {
                mutableLocked.value = true
            }
        }
    }

    fun lockNow() {
        scope.launch { if (canLock(prefs.first())) mutableLocked.value = true }
    }

    fun unlock() {
        awayAt = null
        prompting = false
        mutableLocked.value = false
    }

    // Called just before the lock of the system is shown.
    fun onPrompt() {
        prompting = true
    }

    suspend fun setOn(on: Boolean) = settings.setFlag(SettingKey.LockOn, on)

    suspend fun setAfter(seconds: Int) = settings.setNumber(SettingKey.LockAfter, seconds)

    suspend fun setSecureScreen(mode: SecureScreen) = settings.setText(SettingKey.SecureScreen, mode.name)

    suspend fun setPin(pin: String) {
        settings.setText(SettingKey.LockPin, PinHash.of(pin))
        count(0, Duration.ZERO)
    }

    // One try at a time, so none slips past the count.
    private val trying = Mutex()

    // When the wait of this run ends, by a clock nobody can set forward.
    private var waitEnds: TimeMark? = null

    // How long the person still has to wait before another try.
    fun waitLeft(): Duration = (waitEnds?.let { -it.elapsedNow() } ?: Duration.ZERO).coerceAtLeast(Duration.ZERO)

    // Looks at a try, and opens the lock when it is right. It is counted before it is looked at, so closing the app in between gives nothing back, and after too many wrong ones each makes the person wait longer.
    suspend fun open(pin: String): PinAnswer = trying.withLock {
        val kept = settings.textNow(SettingKey.LockPin) ?: return@withLock PinAnswer.Wrong
        val before = settings.textNow(SettingKey.LockWrong)?.toIntOrNull() ?: 0
        // A wait kept from an earlier run goes on, and a clock set back never makes it longer than it was.
        val until = settings.textNow(SettingKey.LockWaitUntil)?.toLongOrNull() ?: 0
        val byDate = (until - nowMillis()).milliseconds.coerceIn(Duration.ZERO, waitAfter(before))
        val left = maxOf(byDate, waitLeft())
        if (left > Duration.ZERO) return@withLock hold(left)
        val wait = waitAfter(before + 1)
        count(before + 1, wait)
        if (PinHash.matches(pin, kept)) {
            count(0, Duration.ZERO)
            unlock()
            return@withLock PinAnswer.Right
        }
        AppLog.warn("lock", "wrong PIN, ${before + 1} in a row")
        if (wait > Duration.ZERO) hold(wait) else PinAnswer.Wrong
    }

    private fun hold(wait: Duration): PinAnswer {
        waitEnds = TimeSource.Monotonic.markNow() + wait
        return PinAnswer.Wait(wait)
    }

    private suspend fun count(wrong: Int, wait: Duration) {
        settings.setText(SettingKey.LockWrong, wrong.toString())
        val until = if (wait > Duration.ZERO) nowMillis() + wait.inWholeMilliseconds else 0
        settings.setText(SettingKey.LockWaitUntil, until.toString())
    }
}

// How the system opens the lock. Where it has a lock of its own, as on a phone, the app uses it, and elsewhere the app asks for a PIN of its own.
expect object DeviceUnlock {
    // Whether the system lock opens the app, as opposed to a PIN.
    val usesSystem: Boolean

    // Whether the device has a lock the app can ask for now.
    fun available(): Boolean

    // Whether the app can hide itself from screenshots and the list of recent apps.
    val canHideScreen: Boolean

    // Whether the app counts as away when its window loses the focus. A phone tells the app itself when it goes to the background.
    val awayOnBlur: Boolean
}
