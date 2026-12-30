package com.sumizuri.app.data.sync

import com.sumizuri.app.data.db.title.TitleKey
import com.sumizuri.app.data.library.LibraryRepository
import com.sumizuri.app.data.library.RuleRepository
import com.sumizuri.app.data.model.rules.CheckPace
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.text.nowMillis
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private const val HourMs = 60 * 60 * 1000L

// A title with a pace of its own is asked a few hours before the days are full, so a check a little early still counts.
private const val PaceSlackMs = 3 * HourMs

private val Lenient = Json { ignoreUnknownKeys = true }

// Decides which titles a check of the library asks and which it leaves out, by the rules of the titles and shelves first and the choices of the settings after, and keeps what the last check did.
class UpdateChooser(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val rules: RuleRepository,
) {
    // A check of titles picked by hand asks them whether or not they are due, but not the ones that are never to be asked.
    suspend fun choose(
        keys: List<TitleKey>,
        ready: Set<String>,
        prefs: UpdatePrefs,
        only: Set<Long>?,
    ): Pair<List<TitleKey>, Map<SkipWhy, List<Long>>> {
        val book = rules.book()
        val asked = askedAt()
        val now = nowMillis()
        val none = emptySet<Long>()
        val completed = if (prefs.skipCompleted) library.finishedTitles() else none
        val notStarted = if (prefs.skipNotStarted) library.neverReadTitles() else none
        val unread = if (prefs.unreadOver >= 0) library.titlesWithUnread(prefs.unreadOver) else none
        val aside = if (prefs.asideDays > 0) library.setAsideTitles(prefs.asideDays) else none
        val notDue = if (prefs.smart) library.notDueForUpdate(prefs.restMonths, prefs.earlyDays) else none

        fun whyNot(key: TitleKey): SkipWhy? {
            if (key.sourceId !in ready) return SkipWhy.Source
            // A pace of its own stands over every choice of the settings.
            when (val pace = book.of(key.id).pace) {
                null -> Unit

                CheckPace.Never -> return SkipWhy.Rule

                CheckPace.Always -> return null

                else -> return SkipWhy.NotYet.takeIf {
                    only == null && now - (asked[key.id] ?: 0) < pace.days * 24 * HourMs - PaceSlackMs
                }
            }
            return when (key.id) {
                in completed -> SkipWhy.Completed
                in notStarted -> SkipWhy.NotStarted
                in unread -> SkipWhy.Unread
                in aside -> SkipWhy.Aside
                in notDue -> SkipWhy.NotDue.takeIf { only == null }
                else -> null
            }
        }
        val chosen = ArrayList<TitleKey>()
        val skipped = LinkedHashMap<SkipWhy, MutableList<Long>>()
        for (key in keys) {
            if (only != null && key.id !in only) continue
            val why = whyNot(key)
            if (why == null) chosen += key else skipped.getOrPut(why) { ArrayList() } += key.id
        }
        return chosen to skipped
    }

    // The new chapters a notice may tell about. A rule of the title or its shelves stands over whom the settings name.
    suspend fun toTell(news: Map<Long, Int>): Map<Long, Int> {
        if (news.isEmpty()) return news
        val book = rules.book()
        val told: Set<Long>? = when (settings.updatePrefs().noticeFor) {
            NoticeFor.All -> null

            NoticeFor.Started -> news.keys - library.neverReadTitles()

            NoticeFor.Favorites ->
                library.library
                    .first()
                    .filter { it.favorite }
                    .mapTo(HashSet()) { it.id }
        }
        return news.filterKeys { id -> book.of(id).notify ?: (told == null || id in told) }
    }

    // Keeps what a check did, and when the titles with a pace of days were asked.
    suspend fun keep(report: UpdateReport, asked: List<Long>) {
        settings.setText(SettingKey.UpdateReport, Json.encodeToString(report))
        val book = rules.book()
        val paced = { id: Long -> (book.of(id).pace?.days ?: 0) > 0 }
        val times = askedAt().filterKeys(paced) + asked.filter(paced).associateWith { report.at }
        settings.setText(SettingKey.UpdateAsked, times.entries.joinToString(",") { "${it.key}:${it.value}" })
    }

    private suspend fun askedAt(): Map<Long, Long> = settings
        .textNow(SettingKey.UpdateAsked)
        .orEmpty()
        .split(',')
        .mapNotNull { pair ->
            val id = pair.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            pair.substringAfter(':', "").toLongOrNull()?.let { id to it }
        }.toMap()
}

// What the last check of the library did, or null before the first one.
fun SettingsRepository.lastReport(): Flow<UpdateReport?> = text(SettingKey.UpdateReport).map { text ->
    text?.let { runCatching { Lenient.decodeFromString<UpdateReport>(it) }.getOrNull() }
}
