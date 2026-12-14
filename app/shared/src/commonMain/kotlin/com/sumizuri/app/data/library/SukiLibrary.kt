package com.sumizuri.app.data.library

import com.sumizuri.app.data.db.AppDatabase
import com.sumizuri.app.data.model.Kind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Suki: what only the Suki reads of the library, kept out of LibraryRepository so it stays close to Akari's.
class SukiLibrary(private val db: AppDatabase) {
    // Told when something that syncs changed here: the library, favorites, read marks or bookmarks, so sync can send it soon.
    var onChanged: (() -> Unit)? = null

    // The titles that have chapters saved on this device, for the filter of downloads.
    val downloaded: Flow<Set<Long>> =
        db
            .downloads()
            .observeSavedByTitle()
            .map { saved ->
                saved.mapTo(
                    HashSet(),
                ) { it.titleId }
            }.distinctUntilChanged()

    // The kind of a title, so a notice can say watched for a show.
    suspend fun kindOf(titleId: Long): Kind? = db.titles().get(titleId)?.kind?.let { code ->
        Kind.entries.firstOrNull {
            it.code ==
                code
        }
    }
}
