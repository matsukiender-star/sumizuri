package com.sumizuri.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.data.sources.RepoProblem
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.extensions_trust
import com.sumizuri.app.shared.resources.suki_link_failed_title
import com.sumizuri.app.shared.resources.suki_link_install_open
import com.sumizuri.app.shared.resources.suki_link_install_text
import com.sumizuri.app.shared.resources.suki_link_install_title
import com.sumizuri.app.shared.resources.suki_link_no_repo
import com.sumizuri.app.shared.resources.suki_link_no_source
import com.sumizuri.app.shared.resources.suki_link_this_title
import com.sumizuri.app.source.SourceResult
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.RepoSource
import com.sumizuri.app.source.repo.installIdFor
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.kit.art.InkCircularProgressIndicator
import com.sumizuri.app.ui.kit.dialog.AppDialog
import com.sumizuri.app.ui.kit.dialog.CancelButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

// Suki: where the window is, looking in the repo, asking, installing, or what went wrong.
private sealed interface Step {
    data object Busy : Step

    data class Ask(val source: RepoSource, val repo: String) : Step

    data class Failed(val text: String) : Step
}

// Suki: a shared title whose source is not installed asks to install that one source from the repo of the link, adding the repo when it is not there, and then opens the title. Nothing is installed without a yes, as sources are code written by other people.
@Composable
internal fun SukiEntryInstall(
    link: EntryLink,
    container: AppContainer,
    onOpen: (InstalledSource) -> Unit,
    onClose: () -> Unit,
) {
    val noRepo = stringResource(Res.string.suki_link_no_repo)
    val noSource = stringResource(Res.string.suki_link_no_source)
    var step by remember(link) { mutableStateOf<Step>(Step.Busy) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(link) {
        val repo = link.repo
        step = if (repo == null) {
            Step.Failed(noRepo)
        } else {
            when (val index = container.manager.repos.fetchIndex(repo)) {
                is SourceResult.Err -> Step.Failed(index.error.message)

                is SourceResult.Ok ->
                    index.value.sources
                        .firstOrNull { it.id == link.source }
                        ?.let { Step.Ask(it, index.value.name.ifBlank { repo }) }
                        ?: Step.Failed(noSource)
            }
        }
    }
    val install: (Step.Ask) -> Unit = { ask ->
        scope.launch {
            step = Step.Busy
            val repo = link.repo ?: return@launch
            // The repo as this copy keeps it, so the source is found under it for updates. One not added yet is added first.
            val kept = container.repos.repos
                .first()
                .firstOrNull { sameRepo(it.url, repo) }
                ?.url
            val problem = if (kept == null) container.repos.add(repo) else null
            if (problem != null) {
                step = Step.Failed((problem as? RepoProblem.Detail)?.text ?: repo)
                return@launch
            }
            when (val got = container.manager.repos.fetchSource(ask.source, kept ?: repo)) {
                is SourceResult.Err -> step = Step.Failed(got.error.message)

                is SourceResult.Ok -> {
                    val all = container.sources.installed.first()
                    val source = got.value.copy(id = installIdFor(got.value.repoUrl, ask.source.id, all))
                    container.sources.save(source)
                    onOpen(source)
                }
            }
        }
    }
    AppDialog(
        onDismissRequest = onClose,
        title = {
            Text(
                stringResource(
                    if (step is Step.Failed) Res.string.suki_link_failed_title else Res.string.suki_link_install_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (val now = step) {
                    Step.Busy -> InkCircularProgressIndicator(strokeWidth = 2.dp)

                    is Step.Ask -> {
                        val name = link.name.ifBlank { stringResource(Res.string.suki_link_this_title) }
                        Text(stringResource(Res.string.suki_link_install_text, name, now.source.name, now.repo))
                        Text(stringResource(Res.string.extensions_trust), style = MaterialTheme.typography.bodySmall)
                    }

                    is Step.Failed -> Text(now.text, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = (step as? Step.Ask)?.let { ask ->
            { InkButton({ install(ask) }) { Text(stringResource(Res.string.suki_link_install_open)) } }
        },
        dismissButton = { CancelButton(onClose) },
    )
}
