package com.sumizuri.app.data.download

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.db.AppDatabase

// Folders of chapters that are no longer saved or waiting, such as those of a title that was deleted, are cleared.
internal suspend fun clearLeftovers(db: AppDatabase, files: DownloadFiles) {
    val kept = db.downloads().doneIds().toHashSet()
    val gone = files.saved().filter { (_, chapterId) -> chapterId !in kept }
    for ((titleId, chapterId) in gone) files.delete(titleId, chapterId)
    val parts = files.clearParts(db.downloads().openIds().toHashSet())
    if (gone.isNotEmpty() || parts > 0) {
        AppLog.info("downloads", "cleared ${gone.size} saved chapters and $parts halves the library no longer has")
    }
}
