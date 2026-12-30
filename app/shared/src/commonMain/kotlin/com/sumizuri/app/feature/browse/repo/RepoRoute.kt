package com.sumizuri.app.feature.browse.repo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.Repo
import com.sumizuri.app.ui.kit.input.rememberCopyText

// The page of a repo. It can open on a kind, such as the one the person said they like in the first steps.
@Composable
fun RepoRoute(repo: Repo, kind: Kind? = null, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel =
        viewModel(
            key = "repo_${repo.url}",
        ) { RepoViewModel(repo, container.sources, container.manager, container.library, container.jarSwitch) }
    LaunchedEffect(viewModel) { kind?.let(viewModel::onKind) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val copy = rememberCopyText()
    val actions = RepoActions(
        onLoad = viewModel::onLoad,
        onInstall = viewModel::onInstall,
        onInstallAll = viewModel::onInstallAll,
        onRemove = viewModel::onRemove,
        onQuery = viewModel::onQuery,
        onKind = viewModel::onKind,
        onLanguage = viewModel::onLanguage,
        onShowNsfw = viewModel::onShowNsfw,
        onUpdateAll = viewModel::onUpdateAll,
        onCopyAddress = { copy(repo.url) },
        onTurnOnJars = viewModel::onTurnOnJars,
        onBack = onBack,
    )
    RepoScreen(state, actions)
    state.removing?.let { RemoveSourceDialog(it, viewModel::onConfirmRemove, viewModel::onCancelRemove) }
}
