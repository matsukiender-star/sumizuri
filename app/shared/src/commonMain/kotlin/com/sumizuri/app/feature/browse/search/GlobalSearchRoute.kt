package com.sumizuri.app.feature.browse.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.navigation.SukiLinks
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import kotlinx.coroutines.launch

@Composable
fun GlobalSearchRoute(
    initial: String,
    kind: Int?,
    onBack: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    onOpenPreview: (InstalledSource, SourceEntry) -> Unit,
    onIdentify: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    // Suki: one model per search: without a key the app-wide store hands back the first one, still holding its old words.
    val viewModel = viewModel(key = "global_search_${initial}_$kind") {
        GlobalSearchViewModel(initial, kind, container.sources, container.manager, container.library, container.solver)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    GlobalSearchScreen(
        state = state,
        onBack = onBack,
        // Suki: a shared link pasted in the search opens what it shares instead of being searched.
        onQuery = { if (!SukiLinks.openPasted(state.query, it)) viewModel.onQuery(it) },
        onKind = viewModel::onKind,
        // Suki: one source tried again, or its bot check passed, without clearing the others.
        onRetrySource = viewModel::onRetrySource,
        onSolveSource = viewModel::onSolveSource,
        onMore = viewModel::onMore,
        onIdentify = onIdentify,
    ) { source, entry ->
        // An entry that is saved already opens as the saved title.
        scope.launch {
            val saved = viewModel.savedId(source, entry)
            if (saved != null) onOpenSaved(saved) else onOpenPreview(source, entry)
        }
    }
}
