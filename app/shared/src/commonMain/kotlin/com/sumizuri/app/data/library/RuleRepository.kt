package com.sumizuri.app.data.library

import com.sumizuri.app.data.db.AppDatabase
import com.sumizuri.app.data.db.setting.SettingEntity
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.data.model.library.LibraryEntry
import com.sumizuri.app.data.model.library.shelf.ShelfContext
import com.sumizuri.app.data.model.library.shelf.timesAsked
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.text.nowMillis
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val Prefix = "rules.title."

// Which rule counts for each title, worked out once for a whole check: its own ones first, then those of its shelves in the order of the shelves.
class RuleBook(private val titles: Map<Long, OwnRules>, private val shelves: Map<Long, List<OwnRules>>) {
    fun of(titleId: Long): OwnRules =
        shelves[titleId].orEmpty().fold(titles[titleId] ?: OwnRules.None) { rules, next -> rules.over(next) }
}

// The rules titles have of their own, kept with the settings of this device, and the ones their shelves give them.
class RuleRepository(
    private val db: AppDatabase,
    private val library: LibraryRepository,
    private val shelves: CategoryRepository,
) {
    fun observeOf(titleId: Long): Flow<OwnRules> = db.settings().observe(Prefix + titleId).map(OwnRules::read)

    // Every title with rules of its own.
    val titles: Flow<Map<Long, OwnRules>> = db.settings().observeWithPrefix(Prefix).map { rows ->
        rows
            .mapNotNull { row ->
                row.name
                    .removePrefix(Prefix)
                    .toLongOrNull()
                    ?.let { it to OwnRules.read(row.value) }
            }.toMap()
    }

    suspend fun set(titleId: Long, rules: OwnRules) = if (rules.isEmpty) {
        db.settings().delete(Prefix + titleId)
    } else {
        db.settings().put(SettingEntity(Prefix + titleId, rules.write()))
    }

    // Gives the rules of a title to the one that takes its place, unless that one has some already.
    suspend fun carryOver(from: Long, to: Long, forget: Boolean) {
        val mine = OwnRules.read(db.settings().get(Prefix + from))
        if (!mine.isEmpty && db.settings().get(Prefix + to) == null) set(to, mine)
        if (forget) set(from, OwnRules.None)
    }

    // What counts for every title of the library now.
    suspend fun book(): RuleBook {
        val ruled = shelves.categories.first().filter { !it.rules.isEmpty }
        if (ruled.isEmpty()) return RuleBook(titles.first(), emptyMap())
        val entries = library.entries(ruled.timesAsked()).first()
        val context = contextOf(entries)
        val byTitle = entries.associate { entry ->
            entry.title.id to ruled.filter { it.holds(entry, context) }.map { it.rules }
        }
        return RuleBook(titles.first(), byTitle)
    }

    // What the shelves of one title say, without its own rules, so its page can show what it follows.
    suspend fun fromShelves(title: Title): OwnRules {
        val ruled = shelves.categories.first().filter { !it.rules.isEmpty }
        if (ruled.isEmpty()) return OwnRules.None
        val entry = library.entries(ruled.timesAsked()).first().firstOrNull { it.title.id == title.id }
            ?: LibraryEntry(title, shelves.categoriesOf(title.id))
        val context = contextOf(listOf(entry))
        return ruled.filter { it.holds(entry, context) }.fold(OwnRules.None) { rules, shelf -> rules.over(shelf.rules) }
    }

    // What counts for one title now.
    suspend fun of(titleId: Long): OwnRules {
        val mine = observeOf(titleId).first()
        val title = library.title(titleId).first() ?: return mine
        return mine.over(fromShelves(title))
    }

    // Shelves whose titles were kept out of saving new chapters before shelves had rules get that as a rule, once.
    suspend fun takeOldSkips() {
        val old = db.settings().get(SettingKey.DownloadSkipShelves) ?: return
        val ids = old.split(',').mapNotNullTo(HashSet()) { it.trim().toLongOrNull() }
        for (shelf in shelves.categories.first()) {
            if (shelf.id in ids && shelf.rules.saveNew == null) {
                shelves.setRules(shelf.id, shelf.rules.copy(saveNew = false))
            }
        }
        db.settings().delete(SettingKey.DownloadSkipShelves)
    }

    private suspend fun contextOf(entries: List<LibraryEntry>): ShelfContext = ShelfContext.of(
        db
            .sources()
            .observeAll()
            .first()
            .associate { it.id to it.name },
        nowMillis(),
        entries,
        library.shelfFacts.first(),
    )
}
