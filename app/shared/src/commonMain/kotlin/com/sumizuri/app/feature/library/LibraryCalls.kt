package com.sumizuri.app.feature.library

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.Status
import com.sumizuri.app.data.model.library.LibraryPrefs
import com.sumizuri.app.data.model.library.LibrarySection
import com.sumizuri.app.data.model.library.SortRule
import com.sumizuri.app.feature.library.top.LibraryTab
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource

// Everything the library page can ask for, so the page is given one thing and not twenty.
internal class LibraryCalls(
    val onQuery: (String) -> Unit,
    val onKind: (Kind?) -> Unit,
    val onToggleUnreachable: () -> Unit,
    val onPrefs: ((LibraryPrefs) -> LibraryPrefs) -> Unit,
    val onShelfRule: (id: Long, rule: SortRule?, status: Status?) -> Unit,
    val onSelect: (Long) -> Unit,
    // Picks a title, or leaves it picked.
    val onPick: (Long) -> Unit,
    val onClearSelection: () -> Unit,
    val onSelectAll: () -> Unit,
    val onInvert: () -> Unit,
    val onMarkRead: (Boolean) -> Unit,
    val onFavorite: (Boolean) -> Unit,
    // Saves the unread chapters of the picked titles, and gives back the ones added so they can be taken out again.
    val onDownloadUnread: suspend () -> List<Long>,
    val onUndoDownload: (List<Long>) -> Unit,
    val onRemove: () -> Unit,
    val onShelves: (add: Set<Long>, remove: Set<Long>) -> Unit,
    // Puts titles on a shelf they were dragged onto, and gives back the ones that were not on it before so they can be taken off again.
    val onDropOnShelf: suspend (titles: Set<Long>, shelf: Long) -> Set<Long>,
    val onUndoDrop: (titles: Set<Long>, shelf: Long) -> Unit,
    val onCreateShelf: suspend (String) -> Long?,
    val onOpenTitle: (Long) -> Unit,
    val onOpenShelves: () -> Unit,
    val onMove: (Long) -> Unit,
    val onMigrate: (List<Long>) -> Unit,
    val onUpdate: () -> Unit,
    val onCancelUpdate: () -> Unit,
    val onDismissFailures: () -> Unit,
    val onRandom: () -> Unit,
    // Opens the whole page a part of the library stands for.
    val onSeeAll: (LibrarySection) -> Unit,
    // Opens the page where the titles whose source is missing or off are mended.
    val onOpenMissing: () -> Unit,
    // Opens the page of the chapters saved to the device and on the way.
    val onOpenDownloads: () -> Unit,
    // Opens the page of what was read in one year.
    val onOpenYear: (Int) -> Unit,
    // Shows what the search finds in the whole library, and not only in the open shelf, kind and filters.
    val onSearchEverywhere: () -> Unit,
    // Opens the search of every source for the words typed in the search of the library.
    val onSearchSources: (String) -> Unit,
    // Opens the chapter a title goes on from, as its continue button would.
    val onContinue: (Long) -> Unit,
    // Suki: a shelf of the single bar, or of Akari's bar on a tab of one kind.
    val onSelectShelf: (Long?) -> Unit,
    val onOpenLive: () -> Unit,
    // Plays a favorite channel from the live tab of the library.
    val onPlayLive: (playlistId: String, channelId: String) -> Unit = { _, _ -> },
    // Suki: opens a title of the row For you, the saved one when it is in the library.
    val onOpenPick: (InstalledSource, SourceEntry) -> Unit = { _, _ -> },
    // Suki: opens syncing with the QR code of the home computer ready to scan, from the button at the top of the library.
    val onOpenSync: () -> Unit = {},
) {
    // Opens one shelf, or all the titles for null.
    fun onShelf(id: Long?) = onSelectShelf(id)

    fun onTab(tab: LibraryTab) {
        when (tab) {
            LibraryTab.All -> onSelectShelf(null)
            is LibraryTab.ByKind -> onKind(tab.kind)
            LibraryTab.Uncategorized -> onSelectShelf(UncategorizedShelf)
            is LibraryTab.Shelf -> onSelectShelf(tab.id)
            LibraryTab.Live -> onOpenLive()
        }
    }
}

// What can be done to the picked titles of the library.
internal class LibraryPickCalls(
    val onClose: () -> Unit,
    val onSelectAll: () -> Unit,
    val onInvert: () -> Unit,
    val onMarkRead: (Boolean) -> Unit,
    val onFavorite: (Boolean) -> Unit,
    val onDownloadUnread: () -> Unit,
    val onShelves: () -> Unit,
    val onLists: () -> Unit,
    val onMove: () -> Unit,
    val onMigrate: () -> Unit,
    val onRemove: () -> Unit,
)
