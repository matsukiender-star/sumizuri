package com.sumizuri.app.feature.updates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.library.UpdatesSeen
import kotlinx.coroutines.launch

@Composable
fun UpdatesRoute(onOpenTitle: (Long) -> Unit, onOpenMissing: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel =
        viewModel {
            UpdatesViewModel(
                container.library,
                container.sync,
                container.updatesPrefs,
                container.libraryPrefs,
                container.categories,
                container.sources,
            )
        }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val calls = remember(viewModel, onOpenTitle, onOpenMissing) {
        UpdatesCalls(
            onOpenTitle = onOpenTitle,
            onKind = viewModel::onKind,
            onShelf = viewModel::onShelf,
            onPrefs = viewModel::onPrefs,
            onCoverSize = viewModel::onCoverSize,
            onMarkRead = viewModel::onMarkRead,
            onClear = viewModel::onClear,
            onClearAll = viewModel::onClearAll,
            onUndoClear = viewModel::onUndoClear,
            onUpdate = viewModel::onUpdate,
            onCancelUpdate = viewModel::onCancelUpdate,
            onDismissFailures = viewModel::onDismissFailures,
            onOpenMissing = onOpenMissing,
        )
    }
    // Suki: the button that marks the updates seen, for the badge of the tab, and whether anything is still unseen.
    val unseen by remember(container) { UpdatesSeen(container.database).count() }.collectAsStateWithLifecycle(0)
    val scope = rememberCoroutineScope()
    UpdatesScreen(state, calls, unseen > 0) { scope.launch { UpdatesSeen(container.database).markSeen() } }
}
