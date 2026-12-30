package com.sumizuri.app.data.elsewhere

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.db.AppDatabase
import com.sumizuri.app.data.db.chapter.ChapterEntity
import com.sumizuri.app.data.download.hasInternet
import com.sumizuri.app.data.library.LibraryRepository
import com.sumizuri.app.data.library.chapterLock
import com.sumizuri.app.data.local.LocalSources
import com.sumizuri.app.data.migration.MigrationOption
import com.sumizuri.app.data.migration.MigrationRules
import com.sumizuri.app.data.migration.MigrationSearch
import com.sumizuri.app.data.migration.MigrationSubject
import com.sumizuri.app.data.migration.TitleMigration
import com.sumizuri.app.data.migration.pairChapters
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.sources.SourceRepository
import com.sumizuri.app.data.text.enumNamed
import com.sumizuri.app.data.text.nowMillis
import com.sumizuri.app.source.SourceManager
import com.sumizuri.app.source.model.SourceChapter
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.valueOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

// How many sources are searched for a title, how many of them at once, and how long one source and the whole search may take.
private const val MostSources = 15
private const val AtOnce = 4
private val OneSource = 25.seconds
private val WholeLook = 45.seconds

// How long a title goes on being read from the other source before its own is asked again.
private const val LeanMs = 15 * 60 * 1000L

// How alike the names must be for the chapter to open with no question, and the least share of the chapters both must list.
private const val SureName = 0.95
private const val SureChapters = 0.3

// The most entries kept for one title, and the most that are offered to pick from.
private const val MostKept = 6
private const val MostOffers = 3

private const val KeptPrefix = "elsewhere.title."

// Finds the chapters of a title on the other installed sources, for when its own source is gone or does not answer. The entries it finds are kept for the title, so the next chapter needs no search.
class OtherSources(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    private val sources: SourceRepository,
    private val manager: SourceManager,
    private val migration: TitleMigration,
    private val settings: SettingsRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }

    // The titles whose own source failed a moment ago, with the source they are read from and until when. It is used from the main thread only.
    private val leaning = HashMap<Long, Pair<String, Long>>()

    val mode: Flow<ElsewhereMode> = settings.text(SettingKey.Elsewhere).map {
        enumNamed<ElsewhereMode>(it) ?: ElsewhereMode.Auto
    }

    // What to do when a chapter of the title does not come. A chapter its site holds back is never looked for elsewhere, and without a connection there is nothing to ask.
    suspend fun wayFor(place: ChapterPlace, locked: Boolean = false): ElsewhereMode {
        if (locked || chapterLock(place.name) != null || !hasInternet()) return ElsewhereMode.Off
        val way = mode.first()
        if (way == ElsewhereMode.Off || !hasOthers(place.kind, place.sourceId).first()) return ElsewhereMode.Off
        return way
    }

    // The entries kept for a title, the ones picked by hand first.
    fun kept(titleId: Long): Flow<List<OtherEntry>> = settings.text(KeptPrefix + titleId).map(::read)

    // Keeps an entry for a title. One picked by hand goes before every other.
    suspend fun keep(titleId: Long, entry: OtherEntry) {
        val now = kept(titleId).first()
        val same = now.firstOrNull { it.source == entry.source }
        // One that was picked is not replaced by one that was only found.
        if (same?.picked == true && !entry.picked) return
        val rest = now.filter { it.source != entry.source }
        val next = if (entry.picked) {
            listOf(entry) + rest
        } else {
            rest.filter { it.picked } + entry +
                rest.filter { !it.picked }
        }
        write(titleId, next.take(MostKept))
    }

    suspend fun drop(titleId: Long, source: String) {
        write(titleId, kept(titleId).first().filter { it.source != source })
        if (leaning[titleId]?.first == source) leaning.remove(titleId)
    }

    // The title on the source it was read from a moment ago, because its own failed. None once that is a while ago.
    suspend fun leaning(place: ChapterPlace): OtherTitle? {
        val (source, until) = leaning[place.titleId] ?: return null
        if (nowMillis() > until || mode.first() == ElsewhereMode.Off) {
            leaning.remove(place.titleId)
            return null
        }
        val entry = kept(place.titleId).first().firstOrNull { it.source == source } ?: return null
        val wanted = wanted(place)
        return openKept(wanted, entry, usable(wanted, emptySet()))?.takeIf { it.chapter(place.id) != null }
    }

    // Called when a chapter was shown from another source, which is asked first for a while.
    suspend fun worked(titleId: Long, other: OtherTitle, picked: Boolean = false) {
        leaning[titleId] = other.installed.id to nowMillis() + LeanMs
        keep(titleId, OtherEntry(other.installed.id, other.entry.url, other.entry.title, picked))
    }

    // Goes back to asking the own source of the title first.
    fun forgetLeaning(titleId: Long) {
        leaning.remove(titleId)
    }

    // Looks for the chapter: on the entries kept for the title first, then by the name of the title on the other sources of its kind. The first match that is sure ends the search, and those that are not come back to be picked from.
    suspend fun find(place: ChapterPlace, tried: Set<String> = emptySet()): OtherFinds {
        val wanted = wanted(place)
        val usable = usable(wanted, tried)
        for (entry in kept(place.titleId).first()) {
            val other = withTimeoutOrNull(OneSource) { openKept(wanted, entry, usable) } ?: continue
            if (other.chapter(place.id) != null) return OtherFinds(other, emptyList())
        }
        val subject = migration.subjectOf(place.titleId) ?: return OtherFinds(null, emptyList())
        val unsure = ArrayList<OtherTitle>()
        val found = channelFlow {
            val gate = Semaphore(AtOnce)
            for (source in usable.take(MostSources)) {
                launch {
                    gate.withPermit {
                        withTimeoutOrNull(OneSource) { search(wanted, subject, source) }?.let { send(it) }
                    }
                }
            }
        }
        val sure = withTimeoutOrNull(WholeLook) {
            found.firstOrNull { other ->
                if (!other.sure) unsure += other
                other.sure
            }
        }
        AppLog.info("elsewhere", "title ${place.titleId}: ${sure?.installed?.id ?: "${unsure.size} unsure"}")
        return OtherFinds(sure, unsure.sortedByDescending { it.fit }.take(MostOffers))
    }

    private suspend fun wanted(place: ChapterPlace): Wanted {
        val chapters = db.chapters().allOf(place.titleId)
        val language = chapters.firstOrNull { it.id == place.id }?.language
        return Wanted(place, chapters, language, library.origin(place.titleId)?.externalId.orEmpty())
    }

    // Whether there is another source that could have the title.
    fun hasOthers(kind: Kind, own: String): Flow<Boolean> = sources.shown.map { all ->
        all.any { it.enabled && it.kind == kind && it.id != own && it.id !in LocalIds }
    }

    // The sources that may have the title: on, of its kind and in its language, the ones used lately first.
    private suspend fun usable(wanted: Wanted, tried: Set<String>): List<InstalledSource> {
        val place = wanted.place
        val own = wanted.language ?: sources.find(place.sourceId)?.lang
        return sources.shown
            .first()
            .filter { it.enabled && it.kind == place.kind && it.id != place.sourceId && it.id !in tried }
            .filter { it.id !in LocalIds && sameLanguage(own, it.lang) }
            .sortedByDescending { it.lastUsedAt }
    }

    // The title at an entry that is known already, which only takes its chapter list.
    private suspend fun openKept(wanted: Wanted, kept: OtherEntry, usable: List<InstalledSource>): OtherTitle? {
        val installed = usable.firstOrNull { it.id == kept.source } ?: return null
        val source = manager.open(installed).valueOrNull() ?: return null
        val entry = SourceEntry(url = kept.url, title = kept.name)
        val chapters = source.chapters(entry).valueOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        return OtherTitle(installed, source, entry, paired(wanted, installed, chapters), sure = true, fit = 1.0)
    }

    private suspend fun search(wanted: Wanted, subject: MigrationSubject, installed: InstalledSource): OtherTitle? {
        val source = manager.open(installed).valueOrNull() ?: return null
        val rules = MigrationRules(readChapters = true, looksAt = 2, delayMs = 0)
        val options = MigrationSearch(installed, source, rules, stopped = { false })
            .find(subject, wanted.address)
            .options
        val alike = options.filter { it.score.title >= SureName }
        // Two entries of one name, such as a colored one beside the usual, are told apart by the exact name.
        val clear =
            alike.singleOrNull() ?: alike.firstOrNull { it.entry.title.equals(subject.title, ignoreCase = true) }
        val best = clear ?: options.firstOrNull() ?: return null
        val chapters = best.chapters ?: source.chapters(best.entry).valueOrNull() ?: return null
        val pairs = paired(wanted, installed, chapters)
        if (pairs[wanted.place.id] == null) return null
        return OtherTitle(
            installed,
            source,
            best.entry,
            pairs,
            sure = clear != null && fits(best),
            fit = best.score.total,
        )
    }

    private fun fits(option: MigrationOption): Boolean = (option.score.chapters ?: 1.0) >= SureChapters

    // The chapters of the entry by the saved chapter each one is. Those the site holds back or has in another language are left out.
    private fun paired(
        wanted: Wanted,
        installed: InstalledSource,
        chapters: List<SourceChapter>,
    ): Map<Long, SourceChapter> {
        val open = chapters.filter {
            !it.locked && chapterLock(it.title) == null && sameLanguage(wanted.language, it.language ?: installed.lang)
        }
        return pairChapters(wanted.chapters, open).mapValues { open[it.value] }
    }

    private suspend fun write(titleId: Long, entries: List<OtherEntry>) =
        settings.setText(KeptPrefix + titleId, json.encodeToString(entries))

    private fun read(text: String?): List<OtherEntry> =
        text?.let { runCatching { json.decodeFromString<List<OtherEntry>>(it) }.getOrNull() }.orEmpty()
}

// What is looked for: the chapter, every saved chapter of its title, its language when that is known, and the address the title has now.
private class Wanted(
    val place: ChapterPlace,
    val chapters: List<ChapterEntity>,
    val language: String?,
    val address: String,
)

private val LocalIds = setOf(LocalSources.MangaId, LocalSources.NovelId)

// Whether two languages can be the same. One that is not known, or stands for many, rules nothing out.
internal fun sameLanguage(a: String?, b: String?): Boolean {
    val one = plainLanguage(a) ?: return true
    val other = plainLanguage(b) ?: return true
    return one == other
}

private fun plainLanguage(code: String?): String? = code
    ?.lowercase()
    ?.substringBefore('-')
    ?.substringBefore('_')
    ?.takeIf { it.isNotBlank() && it !in ManyLanguages }

private val ManyLanguages = setOf("all", "multi", "other", "und", "mul")
