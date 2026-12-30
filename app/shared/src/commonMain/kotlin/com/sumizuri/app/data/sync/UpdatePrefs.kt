package com.sumizuri.app.data.sync

import com.sumizuri.app.data.library.UsualEarlyDays
import com.sumizuri.app.data.library.UsualRestMonths
import com.sumizuri.app.data.model.rules.DayWindow
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.text.enumNamed
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.all
import com.sumizuri.app.shared.resources.update_details_always
import com.sumizuri.app.shared.resources.update_details_missing
import com.sumizuri.app.shared.resources.update_details_news
import com.sumizuri.app.shared.resources.update_for_favorites
import com.sumizuri.app.shared.resources.update_for_started
import com.sumizuri.app.shared.resources.update_speed_fast
import com.sumizuri.app.shared.resources.update_speed_gentle
import com.sumizuri.app.shared.resources.update_speed_usual
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.StringResource

// How many titles are asked at once in all, and at most from one source.
enum class CheckSpeed(val label: StringResource, val atOnce: Int, val perSource: Int) {
    Gentle(Res.string.update_speed_gentle, 3, 1),
    Usual(Res.string.update_speed_usual, 6, 2),
    Fast(Res.string.update_speed_fast, 12, 4),
}

// When a check asks for the details of a title too, which is one more request each: at every check, once new chapters came in, or only while something is missing.
enum class DetailsPace(val label: StringResource) {
    Always(Res.string.update_details_always),
    WithNews(Res.string.update_details_news),
    Missing(Res.string.update_details_missing),
}

// Whose new chapters are told about in a notice.
enum class NoticeFor(val label: StringResource) {
    All(Res.string.all),
    Started(Res.string.update_for_started),
    Favorites(Res.string.update_for_favorites),
}

// The choices of the check of the library for new chapters.
data class UpdatePrefs(
    val window: DayWindow = DayWindow(),
    val speed: CheckSpeed = CheckSpeed.Usual,
    val details: DetailsPace = DetailsPace.WithNews,
    val noticeFor: NoticeFor = NoticeFor.All,
    // The titles left out: the finished ones, the ones not started, the ones with more than so many chapters to read, or none for -1, and the ones not opened for so many days, or none for 0.
    val skipCompleted: Boolean = true,
    val skipNotStarted: Boolean = false,
    val unreadOver: Int = -1,
    val asideDays: Int = 0,
    // Titles are only asked near the day their next chapter is expected. After so many months with nothing new a title is asked once a week, or never slower for 0.
    val smart: Boolean = true,
    val restMonths: Int = UsualRestMonths,
    val earlyDays: Int = UsualEarlyDays,
)

val UnreadOverChoices = listOf(-1, 0, 3, 5, 10, 25, 50, 100)
val AsideDaysChoices = listOf(0, 14, 30, 60, 90, 180, 365)
val RestMonthsChoices = listOf(0, 1, 3, 6, 12, 24)
val EarlyDaysChoices = listOf(0, 1, 2, 3, 5)

fun SettingsRepository.observeUpdatePrefs(): Flow<UpdatePrefs> = prefixed(SettingKey.UpdatePrefix).map(::updatePrefsOf)

suspend fun SettingsRepository.updatePrefs(): UpdatePrefs = observeUpdatePrefs().first()

private fun updatePrefsOf(saved: Map<String, String>): UpdatePrefs {
    fun flag(key: String, fallback: Boolean) = saved[key]?.toBooleanStrictOrNull() ?: fallback
    fun number(key: String, fallback: Int) = saved[key]?.toIntOrNull() ?: fallback
    val usual = UpdatePrefs()
    return UpdatePrefs(
        window = DayWindow.read(saved[SettingKey.UpdateWindow]),
        speed = enumNamed<CheckSpeed>(saved[SettingKey.UpdateSpeed]) ?: usual.speed,
        details = enumNamed<DetailsPace>(saved[SettingKey.UpdateDetails]) ?: usual.details,
        noticeFor = enumNamed<NoticeFor>(saved[SettingKey.UpdateNotifyFor]) ?: usual.noticeFor,
        skipCompleted = flag(SettingKey.UpdateSkipCompleted, usual.skipCompleted),
        skipNotStarted = flag(SettingKey.UpdateSkipNotStarted, usual.skipNotStarted),
        // The switch for any unread chapter came before the number did.
        unreadOver = number(SettingKey.UpdateUnreadOver, if (flag(SettingKey.UpdateSkipUnread, false)) 0 else -1),
        asideDays = number(SettingKey.UpdateAsideDays, usual.asideDays).coerceAtLeast(0),
        smart = flag(SettingKey.UpdateSmart, usual.smart),
        restMonths = number(SettingKey.UpdateRestMonths, usual.restMonths).coerceAtLeast(0),
        earlyDays = number(SettingKey.UpdateEarlyDays, usual.earlyDays).coerceIn(0, 30),
    )
}
