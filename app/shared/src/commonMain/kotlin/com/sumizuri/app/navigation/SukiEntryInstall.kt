package com.sumizuri.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.data.sources.RepoProblem
import com.sumizuri.app.feature.browse.asTitle
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.extensions_trust
import com.sumizuri.app.shared.resources.suki_link_from
import com.sumizuri.app.shared.resources.suki_link_install_open
import com.sumizuri.app.shared.resources.suki_link_install_text
import com.sumizuri.app.shared.resources.suki_link_no_repo
import com.sumizuri.app.shared.resources.suki_link_no_source
import com.sumizuri.app.shared.resources.suki_link_open
import com.sumizuri.app.shared.resources.suki_link_searching
import com.sumizuri.app.shared.resources.suki_link_this_title
import com.sumizuri.app.shared.resources.try_again
import com.sumizuri.app.source.SourceResult
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.RepoSource
import com.sumizuri.app.source.repo.installIdFor
import com.sumizuri.app.source.valueOrNull
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.kit.art.InkCircularProgressIndicator
import com.sumizuri.app.ui.kit.cover.CoverArt
import com.sumizuri.app.ui.kit.page.AppSheet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

// Suki: where the card of a shared title is: looking for its source, ready to open, asking to install the source, or what went wrong.
private sealed interface Step {
    data object Busy : Step

    data class Ready(val source: InstalledSource) : Step

    data class Ask(val source: RepoSource, val repo: String) : Step

    data class Failed(val text: String) : Step
}

// Suki: the card a shared title opens in: its cover, its name, where it comes from, and one button that opens it, or first installs its source from the repo of the link. Nothing is installed without that tap, as sources are code written by other people. A phone shows it as a sheet from the bottom and a wide window as a panel in the middle.
@Composable
internal fun SukiEntryCard(
    link: EntryLink,
    container: AppContainer,
    onOpen: (InstalledSource) -> Unit,
    onClose: () -> Unit,
) {
    val noRepo = stringResource(Res.string.suki_link_no_repo)
    val noSource = stringResource(Res.string.suki_link_no_source)
    var step by remember(link) { mutableStateOf<Step>(Step.Busy) }
    var attempt by remember(link) { mutableIntStateOf(0) }
    var cover by remember(link) { mutableStateOf<String?>(null) }
    // The card stays while a source installs, so a repo is never left added without its source.
    var installing by remember(link) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(link, attempt) {
        step = Step.Busy
        val installed = sourceFor(container.sources.installed.first(), link)
        if (installed != null) {
            step = Step.Ready(installed)
            // Only a source already installed is run before the tap, for the cover.
            cover = withTimeoutOrNull(20.seconds) {
                container.manager
                    .open(
                        installed,
                    ).valueOrNull()
                    ?.details(SourceEntry(link.url, link.name))
                    ?.valueOrNull()
                    ?.coverUrl
            }
            return@LaunchedEffect
        }
        val repo = link.repo ?: return@LaunchedEffect run { step = Step.Failed(noRepo) }
        step = when (val index = container.manager.repos.fetchIndex(repo)) {
            is SourceResult.Err -> Step.Failed(index.error.message)

            is SourceResult.Ok ->
                index.value.sources
                    .firstOrNull { it.id == link.source }
                    ?.let { Step.Ask(it, index.value.name.ifBlank { repo }) }
                    ?: Step.Failed(noSource)
        }
    }
    val install: (Step.Ask) -> Unit = { ask ->
        scope.launch {
            step = Step.Busy
            installing = true
            val repo = link.repo ?: return@launch
            // The repo as this copy keeps it, so the source is found under it for updates. One not added yet is added first.
            val kept = container.repos.repos
                .first()
                .firstOrNull { sameRepo(it.url, repo) }
                ?.url
            val problem = if (kept == null) container.repos.add(repo) else null
            if (problem != null) {
                step = Step.Failed((problem as? RepoProblem.Detail)?.text ?: repo)
                installing = false
                return@launch
            }
            when (val got = container.manager.repos.fetchSource(ask.source, kept ?: repo)) {
                is SourceResult.Err -> {
                    step = Step.Failed(got.error.message)
                    installing = false
                }

                is SourceResult.Ok -> {
                    val all = container.sources.installed.first()
                    val source = got.value.copy(id = installIdFor(got.value.repoUrl, ask.source.id, all))
                    container.sources.save(source)
                    onOpen(source)
                }
            }
        }
    }
    val name = link.name.ifBlank { stringResource(Res.string.suki_link_this_title) }
    AppSheet({ if (!installing) onClose() }, title = name) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val kind = (step as? Step.Ready)?.source?.kind ?: (step as? Step.Ask)?.source?.kind
            if (kind != null) {
                CoverArt(
                    SourceEntry(link.url, link.name, coverUrl = cover).asTitle(kind, link.source),
                    Modifier.width(96.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (val now = step) {
                    Step.Busy -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InkCircularProgressIndicator(strokeWidth = 2.dp)
                        Text(
                            stringResource(Res.string.suki_link_searching),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    is Step.Ready -> Text(
                        stringResource(Res.string.suki_link_from, now.source.name),
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    is Step.Ask -> {
                        Text(
                            stringResource(Res.string.suki_link_install_text, name, now.source.name, now.repo),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(stringResource(Res.string.extensions_trust), style = MaterialTheme.typography.bodySmall)
                    }

                    is Step.Failed -> Text(now.text, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        when (val now = step) {
            Step.Busy -> Unit

            is Step.Ready -> InkButton({
                onOpen(now.source)
            }, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.suki_link_open)) }

            is Step.Ask -> InkButton({
                install(now)
            }, Modifier.fillMaxWidth()) { Text(stringResource(Res.string.suki_link_install_open)) }

            is Step.Failed -> InkButton(
                { attempt++ },
                Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.try_again)) }
        }
    }
}
