package com.sumizuri.app.data.download

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.library.LibraryRepository
import com.sumizuri.app.data.library.RuleRepository
import com.sumizuri.app.data.model.Chapter
import com.sumizuri.app.data.model.SourceState
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.data.model.inLanguage
import com.sumizuri.app.data.model.languageRead
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.text.nowMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val Tag = "downloads"
private const val HourMs = 60L * 60 * 1000
private const val DayMs = 24 * HourMs

// What saving chapters does on its own, as the choices of the downloads say: saving the new chapters a check finds, saving the next chapters while one is read, and taking read chapters off the device. Only titles in the library are touched.
class AutoDownloads(
    private val library: LibraryRepository,
    private val rules: RuleRepository,
    private val downloads: Downloader,
    settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    val prefs: Flow<DownloadPrefs> = settings.downloadPrefs()

    init {
        downloads.onFull = ::makeRoom
    }

    // The last chapter finished in the reader of each title, whose older read chapters go when the reader is left. Taking them off while the reader still shows them could pull pages from under it.
    private val finished = HashMap<Long, Long>()
    private val lock = Mutex()

    // New chapters a check of the library found for a title. They are saved in reading order, the earliest first and only in the language the title is read in, up to the most the person allows for one title.
    suspend fun onNewChapters(titleId: Long, chapterIds: List<Long>) {
        if (chapterIds.isEmpty()) return
        val own = rules.of(titleId)
        val now = prefs.first().with(own)
        val title = savable(titleId) ?: return
        // A title or shelf that says so itself is saved whatever kind it is of.
        if (!now.newChapters || (own.saveNew != true && !now.takes(title))) return
        val order = library.chaptersInOrder(titleId).first()
        if (now.newOnlyStarted && order.none { it.read }) return
        val fresh = chapterIds.toHashSet()
        val picked = unreadIn(order).filter { it in fresh }
        val kept = if (now.newLimit > 0) picked.take(now.newLimit) else picked
        if (kept.isEmpty()) return
        AppLog.info(Tag, "title $titleId queued ${kept.size} new chapters")
        downloads.queue(titleId, kept)
    }

    // Saves every unread chapter of titles the person picked, in reading order and only in the language each is read in. Titles whose source cannot be asked are left out. Gives back the chapters that were added to the queue.
    suspend fun saveUnread(titles: List<Title>): List<Long> = titles
        .filter { it.sourceState == SourceState.Ready && canBeSaved(it.kind, it.sourceId) }
        .flatMap { downloads.queue(it.id, unreadIn(library.chaptersInOrder(it.id).first())) }

    private fun unreadIn(order: List<Chapter>): List<Long> = order
        .inLanguage(order.languageRead({ it.read }, { it.season to it.number }) { it.language }) { it.language }
        .filter { !it.read }
        .map { it.id }

    // A chapter was opened in the reader. The unread chapters after it in its language are saved, as many as the person chose.
    fun onOpened(titleId: Long, chapterId: Long) {
        scope.launch {
            val own = rules.of(titleId)
            val now = prefs.first().with(own)
            val title = savable(titleId) ?: return@launch
            if (now.ahead <= 0 || (own.ahead == null && title.kind !in now.newKinds)) return@launch
            if (now.aheadOnlySaved && chapterId !in downloads.savedIds(titleId)) return@launch
            val order = library.chaptersInOrder(titleId, open = chapterId).first()
            val at = order.indexOfFirst { it.id == chapterId }
            if (at < 0) return@launch
            val next = order
                .drop(at + 1)
                .inLanguage(order[at].language) { it.language }
                .filter { !it.read }
                .take(now.ahead)
                .map { it.id }
            if (next.isNotEmpty()) downloads.queue(titleId, next)
        }
    }

    // A chapter was read to its end. Its older read chapters are taken off the device once the reader is left.
    fun onFinished(titleId: Long, chapterId: Long) {
        scope.launch { lock.withLock { finished[titleId] = chapterId } }
    }

    // The reader was left: the read chapters that are further behind the last one finished than the person keeps are taken off the device.
    fun onReaderLeft() {
        scope.launch {
            val done = lock.withLock { HashMap(finished).also { finished.clear() } }
            val usual = prefs.first()
            for ((titleId, chapterId) in done) {
                val now = usual.with(rules.of(titleId))
                if (now.deleteAfter < 0) continue
                val order = library.chaptersInOrder(titleId).first()
                val at = order.indexOfFirst { it.id == chapterId }
                if (at < 0) continue
                val behind = order.take((at + 1 - now.deleteAfter).coerceAtLeast(0))
                remove(titleId, behind.filter { it.read }, now)
            }
        }
    }

    // Chapters were marked read by hand, which takes them off the device when the person chose so.
    fun onMarkedRead(titleId: Long, chapterIds: Collection<Long>) {
        if (chapterIds.isEmpty()) return
        scope.launch {
            val now = prefs.first()
            if (!now.deleteOnMark || rules.of(titleId).deleteAfter == -1) return@launch
            val ids = chapterIds.toHashSet()
            remove(titleId, library.chaptersInOrder(titleId).first().filter { it.id in ids }, now)
        }
    }

    // Takes chapters that were read long enough ago off the device, as the person chose. A title that keeps every chapter by its own rule is left alone.
    suspend fun tidy() {
        val usual = prefs.first()
        if (usual.deleteDays <= 0) return
        val book = rules.book()
        val before = nowMillis() - usual.deleteDays * DayMs
        for ((titleId, rows) in downloads.readBefore(before).groupBy { it.titleId }) {
            val now = usual.with(book.of(titleId))
            if (now.deleteDays <= 0) continue
            val ids = rows.mapTo(HashSet()) { it.chapterId }
            remove(titleId, library.chaptersInOrder(titleId).first().filter { it.id in ids }, now)
        }
    }

    // Clears the chapters read longest ago until a tenth of the room is free again. Says whether anything was cleared.
    private suspend fun makeRoom(): Boolean {
        val usual = prefs.first()
        val book = rules.book()
        var left = usual.mostRoomMb * MbBytes / 10
        var cleared = false
        // One read a moment ago may still be open in the reader.
        for (row in downloads.readBefore(nowMillis() - HourMs)) {
            if (left <= 0) break
            val own = book.of(row.titleId)
            if (own.deleteAfter == -1) continue
            val chapter =
                library.chaptersInOrder(row.titleId).first().firstOrNull { it.id == row.chapterId } ?: continue
            if (remove(row.titleId, listOf(chapter), usual.with(own))) {
                cleared = true
                left -= row.bytes
            }
        }
        return cleared
    }

    private suspend fun remove(titleId: Long, chapters: List<Chapter>, now: DownloadPrefs): Boolean {
        if (now.keepFavorites && library.title(titleId).first()?.favorite == true) return false
        val saved = downloads.savedIds(titleId)
        val gone = chapters.filter { it.id in saved && !(now.keepBookmarked && it.bookmarked) }.map { it.id }
        if (gone.isEmpty()) return false
        AppLog.info(Tag, "title $titleId removed ${gone.size} read chapters")
        downloads.remove(gone)
        return true
    }

    // The title when it is in the library and its chapters can be saved.
    private suspend fun savable(titleId: Long): Title? =
        library.title(titleId).first()?.takeIf { it.inLibrary && canBeSaved(it.kind, it.sourceId) }

    private fun DownloadPrefs.takes(title: Title) = title.kind in newKinds && (!newOnlyFavorites || title.favorite)
}
