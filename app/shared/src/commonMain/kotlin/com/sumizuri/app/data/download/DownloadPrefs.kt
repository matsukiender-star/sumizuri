package com.sumizuri.app.data.download

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.rules.DayWindow
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.text.enumNamed
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_order_asked
import com.sumizuri.app.shared.resources.download_order_latest
import com.sumizuri.app.shared.resources.download_order_lowest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource

// The choices of saving chapters to the device.
data class DownloadPrefs(
    // Chapters are only saved on Wi-Fi or another connection that is not metered.
    val wifiOnly: Boolean = false,
    // Only while the device charges, and only in some hours of the day.
    val charging: Boolean = false,
    val window: DayWindow = DayWindow(),
    // Which chapter that waits is next.
    val order: QueueOrder = QueueOrder.Asked,
    // How many pages of a chapter are fetched at the same time.
    val pagesAtOnce: Int = 3,
    // How many chapters are saved at the same time, and how many of those from one source, which rests that many seconds after each.
    val chaptersAtOnce: Int = 2,
    val perSource: Int = 1,
    val restSeconds: Int = 0,
    // A chapter that failed is tried again by itself a few times.
    val tryAgain: Boolean = true,
    val tries: Int = 3,
    // The room left free on the device and the most the saved chapters take, in megabytes, with 0 for no such limit, and whether the oldest read chapters make room once that is full.
    val keepFreeMb: Int = 100,
    val mostRoomMb: Int = 0,
    val makeRoom: Boolean = false,
    // The new chapters a check of the library finds are saved.
    val newChapters: Boolean = false,
    // The kinds of title they are saved for, as an episode takes hundreds of megabytes, and whether only for favorites.
    val newKinds: Set<Kind> = setOf(Kind.Manga, Kind.Novel),
    val newOnlyFavorites: Boolean = false,
    // Only for titles with a chapter read, so titles kept for later do not fill the device.
    val newOnlyStarted: Boolean = true,
    // The most new chapters saved for one title at one check, 0 for all of them.
    val newLimit: Int = 0,
    // While reading, how many chapters after the open one are saved, 0 for none.
    val ahead: Int = 0,
    // Saving ahead only starts when the open chapter is saved itself, so reading online does not start downloads.
    val aheadOnlySaved: Boolean = true,
    // How many read chapters behind the last one finished stay on the device, or -1 to keep every one.
    val deleteAfter: Int = -1,
    // After how many days a read chapter leaves the device, 0 for never.
    val deleteDays: Int = 0,
    // The chapters of favorites are never taken off the device on their own.
    val keepFavorites: Boolean = false,
    // Bookmarked chapters are never taken off the device on their own.
    val keepBookmarked: Boolean = true,
    // Marking chapters read by hand takes them off the device too.
    val deleteOnMark: Boolean = false,
) {
    // These choices with what a title or its shelves do in their own way.
    fun with(rules: OwnRules) = copy(
        newChapters = rules.saveNew ?: newChapters,
        newLimit = rules.newLimit ?: newLimit,
        newOnlyStarted = rules.onlyStarted ?: newOnlyStarted,
        ahead = rules.ahead ?: ahead,
        // Saving ahead that was asked for by hand starts from any chapter.
        aheadOnlySaved = aheadOnlySaved && rules.ahead == null,
        deleteAfter = rules.deleteAfter ?: deleteAfter,
        // Chapters a title keeps by its own rule are not cleared after some days either.
        deleteDays = if (rules.deleteAfter == -1) 0 else deleteDays,
    )
}

// Which chapter of the queue is saved next: the one asked for first or last, or the one with the lowest number. The code is what the database orders by.
enum class QueueOrder(val label: StringResource, val code: Int) {
    Asked(Res.string.download_order_asked, 0),
    Latest(Res.string.download_order_latest, 1),
    Lowest(Res.string.download_order_lowest, 2),
}

// The choices of how many pages are fetched at once, how many chapters are saved ahead, and how many read ones are kept.
val PagesAtOnceChoices = listOf(1, 2, 3, 4, 6, 8)
val ChaptersAtOnceChoices = listOf(1, 2, 3, 4, 6, 8)
val NewLimitChoices = listOf(0, 1, 2, 3, 5, 10, 20)
val AheadChoices = listOf(0, 1, 2, 3, 5, 10, 20)
val DeleteAfterChoices = listOf(-1, 0, 1, 2, 3, 5, 10, 20)
val PerSourceChoices = listOf(1, 2, 3)
val RestChoices = listOf(0, 2, 5, 10, 30, 60)
val TriesChoices = listOf(1, 3, 5, 10)
val DeleteDaysChoices = listOf(0, 1, 3, 7, 14, 30, 90)

// The room left free and the most room taken, in megabytes.
val KeepFreeChoices = listOf(100, 500, 1024, 2048, 5120, 10240)
val MostRoomChoices = listOf(0, 1024, 2048, 5120, 10240, 20480, 51200, 102400, 204800)

fun SettingsRepository.downloadPrefs(): Flow<DownloadPrefs> = prefixed(SettingKey.DownloadPrefix).map(::downloadPrefsOf)

internal fun downloadPrefsOf(saved: Map<String, String>): DownloadPrefs {
    fun flag(key: String, fallback: Boolean) = saved[key]?.toBooleanStrictOrNull() ?: fallback
    fun number(key: String, fallback: Int) = saved[key]?.toIntOrNull() ?: fallback
    val usual = DownloadPrefs()
    return DownloadPrefs(
        wifiOnly = flag(SettingKey.DownloadWifiOnly, usual.wifiOnly),
        charging = flag(SettingKey.DownloadCharging, usual.charging),
        window = DayWindow.read(saved[SettingKey.DownloadWindow]),
        order = enumNamed<QueueOrder>(saved[SettingKey.DownloadOrder]) ?: usual.order,
        perSource = number(SettingKey.DownloadPerSource, usual.perSource).coerceIn(1, 4),
        restSeconds = number(SettingKey.DownloadRest, usual.restSeconds).coerceIn(0, 600),
        tries = number(SettingKey.DownloadTries, usual.tries).coerceIn(1, 20),
        keepFreeMb = number(SettingKey.DownloadKeepFree, usual.keepFreeMb).coerceAtLeast(100),
        mostRoomMb = number(SettingKey.DownloadMostRoom, usual.mostRoomMb).coerceAtLeast(0),
        makeRoom = flag(SettingKey.DownloadMakeRoom, usual.makeRoom),
        newKinds = saved[SettingKey.DownloadNewKinds]
            ?.split(',')
            ?.mapNotNullTo(HashSet()) { enumNamed<Kind>(it) }
            ?: usual.newKinds,
        newOnlyFavorites = flag(SettingKey.DownloadNewFavorites, usual.newOnlyFavorites),
        deleteDays = number(SettingKey.DownloadDeleteDays, usual.deleteDays).coerceAtLeast(0),
        keepFavorites = flag(SettingKey.DownloadKeepFavorites, usual.keepFavorites),
        pagesAtOnce = number(SettingKey.DownloadPagesAtOnce, usual.pagesAtOnce).coerceIn(1, 8),
        chaptersAtOnce = number(SettingKey.DownloadChaptersAtOnce, usual.chaptersAtOnce).coerceIn(1, 8),
        tryAgain = flag(SettingKey.DownloadTryAgain, usual.tryAgain),
        newChapters = flag(SettingKey.DownloadNew, usual.newChapters),
        newOnlyStarted = flag(SettingKey.DownloadNewStarted, usual.newOnlyStarted),
        newLimit = number(SettingKey.DownloadNewLimit, usual.newLimit).coerceAtLeast(0),
        ahead = number(SettingKey.DownloadAhead, usual.ahead).coerceAtLeast(0),
        aheadOnlySaved = flag(SettingKey.DownloadAheadSaved, usual.aheadOnlySaved),
        deleteAfter = number(SettingKey.DownloadDeleteAfter, usual.deleteAfter).coerceAtLeast(-1),
        keepBookmarked = flag(SettingKey.DownloadKeepBookmarked, usual.keepBookmarked),
        deleteOnMark = flag(SettingKey.DownloadDeleteOnMark, usual.deleteOnMark),
    )
}
