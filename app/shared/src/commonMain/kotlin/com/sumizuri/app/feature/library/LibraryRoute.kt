package com.sumizuri.app.feature.library

import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.library.LibrarySection
import kotlinx.coroutines.launch

@Composable
fun LibraryRoute(kind: Kind?, onOpenTitle: (Long) -> Unit, onOpenChapter: (Long) -> Unit, onOpenShelves: () -> Unit, onMove: (Long) -> Unit, onMigrate: (List<Long>) -> Unit, onSeeAll: (LibrarySection) -> Unit, onOpenMissing: () -> Unit, onOpenDownloads: () -> Unit, onSearchSources: (String) -> Unit, onOpenYear: (Int) -> Unit, showLive: Boolean = false, onOpenLive: () -> Unit = {}, onPlayLive: (String, String) -> Unit = { _, _ -> }, onOpenPreview: (InstalledSource, SourceEntry) -> Unit = { _, _ -> }, onOpenSync: () -> Unit = {}) {
    val container = LocalAppContainer.current
    // Each tab of a split library has a model of its own, so the kinds keep their own place.
    val viewModel = viewModel(key = "library-" + (kind?.name ?: "all")) {
        LibraryViewModel(container.library, container.session, container.libraryPrefs, container.categories, container.sources, container.sync, container.downloads, container.autoDownloads, kind)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val calls = remember(viewModel, onOpenTitle, onOpenChapter, onOpenShelves, onMove, onMigrate, onSeeAll, onOpenMissing, onOpenDownloads, onSearchSources, onOpenYear, showLive, onOpenLive, onPlayLive, onOpenPreview, onOpenSync) {
        LibraryCalls(
            onQuery = viewModel::onQuery,
            onKind = viewModel::onKind,
            onToggleUnreachable = viewModel::onToggleUnreachable,
            onPrefs = viewModel::onPrefs,
            onShelfRule = viewModel::onShelfRule,
            onSelect = viewModel::onSelect,
            onPick = viewModel::onPick,
            onClearSelection = viewModel::onClearSelection,
            onSelectAll = viewModel::onSelectAll,
            onInvert = viewModel::onInvertSelection,
            onMarkRead = viewModel::onMarkRead,
            onFavorite = viewModel::onFavorite,
            onDownloadUnread = viewModel::onDownloadUnread,
            onUndoDownload = viewModel::onUndoDownload,
            onRemove = viewModel::onRemove,
            onShelves = viewModel::onShelves,
            onDropOnShelf = viewModel::onDropOnShelf,
            onUndoDrop = viewModel::onUndoDrop,
            onCreateShelf = viewModel::onCreateShelf,
            onOpenTitle = onOpenTitle,
            onOpenShelves = onOpenShelves,
            onSeeAll = onSeeAll,
            onMove = onMove,
            onMigrate = onMigrate,
            onUpdate = viewModel::onUpdate,
            onCancelUpdate = viewModel::onCancelUpdate,
            onDismissFailures = viewModel::onDismissFailures,
            onRandom = { viewModel.randomTitle()?.let(onOpenTitle) },
            onOpenMissing = onOpenMissing,
            onOpenDownloads = onOpenDownloads,
            onOpenYear = onOpenYear,
            onSearchEverywhere = viewModel::onSearchEverywhere,
            onSearchSources = onSearchSources,
            onContinue = { id -> scope.launch { continueChapterOf(container.library, id)?.let(onOpenChapter) ?: onOpenTitle(id) } },
            onSelectShelf = viewModel::onSelectShelf,
            onOpenLive = onOpenLive,
            onPlayLive = onPlayLive,
            onOpenPick = { source, entry ->
                // A title that is saved already opens as the saved title.
                scope.launch { container.library.savedId(source.id, entry)?.let(onOpenTitle) ?: onOpenPreview(source, entry) }
            },
            // Suki: the button that opens the QR code of the home computer.
            onOpenSync = onOpenSync,
        )
    }
    // Suki: the library as one tab has the single bar of kinds and shelves, with Live.
    LibraryScreen(state, calls, unified = kind == null, showLive = showLive && kind == null)
}
