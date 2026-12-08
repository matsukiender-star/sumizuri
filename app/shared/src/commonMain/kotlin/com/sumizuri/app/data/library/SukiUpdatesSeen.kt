package com.sumizuri.app.data.library

import androidx.room3.Dao
import androidx.room3.Query
import com.sumizuri.app.data.db.AppDatabase
import com.sumizuri.app.data.db.setting.SettingEntity
import com.sumizuri.app.data.model.Kind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

// Suki: the count of new chapters not read, as the badge of Updates shows it, of those out after the person last marked the updates seen. A kind under 0 counts every kind. The rest of the query is the one of observeUnreadUpdateCount in ChapterDao.
@Dao
interface SukiUpdatesDao {
    @Query(
        """
        SELECT COUNT(*) FROM title t
        JOIN chapter c ON c.titleId = t.id AND c.publishedAt >= t.addedAt - 86400000 AND c.publishedAt > 0 AND c.id > :after
        WHERE t.inLibrary = 1 AND (:kind < 0 OR t.kind = :kind)
        AND t.sourceId IN (SELECT id FROM source WHERE enabled = 1)
        AND NOT EXISTS (SELECT 1 FROM progress p WHERE p.chapterId = c.id AND p.read = 1)
        """,
    )
    fun observeUnseenUpdateCount(after: Long, kind: Int): Flow<Int>

    // The newest chapter saved. Chapters get rising ids as they are found, and a source that dates a chapter only by its day would hide it behind a mark by time.
    @Query("SELECT COALESCE(MAX(id), 0) FROM chapter")
    suspend fun newestChapterId(): Long
}

private const val UpdatesSeenKey = "updates.seenChapter"

// Suki: marking the updates seen clears the badge and leaves the chapters unread.
class UpdatesSeen(private val db: AppDatabase) {
    private val seenAt = db.settings().observe(UpdatesSeenKey).map { it?.toLongOrNull() ?: 0L }

    // The chapters out since the last mark, of one kind or of every kind.
    @OptIn(ExperimentalCoroutinesApi::class)
    fun count(kind: Kind? = null): Flow<Int> =
        seenAt.flatMapLatest { db.sukiUpdates().observeUnseenUpdateCount(it, kind?.code ?: -1) }

    suspend fun markSeen() =
        db.settings().put(SettingEntity(UpdatesSeenKey, db.sukiUpdates().newestChapterId().toString()))
}
