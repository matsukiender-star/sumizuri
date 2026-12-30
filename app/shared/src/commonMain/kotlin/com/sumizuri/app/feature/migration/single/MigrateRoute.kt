package com.sumizuri.app.feature.migration.single

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.elsewhere.OtherEntry
import kotlinx.coroutines.launch

@Composable
fun MigrateRoute(titleId: Long, onBack: () -> Unit, onMoved: (Long) -> Unit, beside: Boolean = false) {
    val scope = rememberCoroutineScope()
    val container = LocalAppContainer.current
    val viewModel = viewModel(key = "migrate_${titleId}_$beside") {
        MigrateViewModel(titleId, container.library, container.sources, container.manager, container.migration)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    MigrateScreen(
        state = state,
        onBack = onBack,
        onQuery = viewModel::onQuery,
        onToggleSource = viewModel::onToggleSource,
        onChooseAll = viewModel::onChooseAll,
        onPick = { source, entry ->
            if (beside) {
                // The entry is only kept beside the title, which stays where it is.
                scope.launch {
                    container.others.keep(titleId, OtherEntry(source.id, entry.url, entry.title, picked = true))
                    onBack()
                }
            } else {
                viewModel.onPick(source, entry)
            }
        },
        beside = beside,
    )
    MigrateConfirmDialog(state, viewModel::onToggleKeep, { viewModel.onConfirm(onMoved) }, viewModel::onDismissPick)
}
