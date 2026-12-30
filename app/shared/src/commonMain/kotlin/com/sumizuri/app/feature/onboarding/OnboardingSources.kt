package com.sumizuri.app.feature.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.local.LocalImport
import com.sumizuri.app.data.local.LocalSources
import com.sumizuri.app.data.local.importLocalFiles
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.Repo
import com.sumizuri.app.feature.browse.extensions.AddRepoDialog
import com.sumizuri.app.feature.browse.extensions.extensionsModel
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.extensions_add_repo
import com.sumizuri.app.shared.resources.onboarding_files_added
import com.sumizuri.app.shared.resources.onboarding_files_manga
import com.sumizuri.app.shared.resources.onboarding_files_manga_hint
import com.sumizuri.app.shared.resources.onboarding_files_novels
import com.sumizuri.app.shared.resources.onboarding_files_novels_hint
import com.sumizuri.app.shared.resources.onboarding_repo_hint
import com.sumizuri.app.shared.resources.onboarding_repo_open
import com.sumizuri.app.shared.resources.onboarding_repo_picked
import com.sumizuri.app.shared.resources.onboarding_sources_text
import com.sumizuri.app.shared.resources.onboarding_sources_title
import com.sumizuri.app.source.repo.sameRepo
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.card.ListChevron
import com.sumizuri.app.ui.kit.input.rememberFilesImporter
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingLinkRow
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Where titles come from: the repos that are in, each opening its list of sources, a way to add another, and files of the person's own.
@Composable
internal fun SourcesStep(kinds: Set<Kind>, onRepo: (Repo) -> Unit) {
    val container = LocalAppContainer.current
    val extensions = viewModel { extensionsModel(container) }
    val state by extensions.state.collectAsStateWithLifecycle()
    val installed by remember(container) { container.sources.shown }.collectAsStateWithLifecycle(emptyList())
    // A repo that was just added opens at once, since a repo gives nothing until a source of it is picked.
    var before by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(state.loaded, state.repos, state.adding) {
        if (!state.loaded) return@LaunchedEffect
        if (state.adding != null) {
            if (before == null) before = state.repos.map { it.url }.toSet()
            return@LaunchedEffect
        }
        val old = before ?: return@LaunchedEffect
        val new = state.repos.firstOrNull { it.url !in old } ?: return@LaunchedEffect
        before = null
        onRepo(new)
    }
    StepHeader(stringResource(Res.string.onboarding_sources_title), stringResource(Res.string.onboarding_sources_text))
    Box(Modifier.rise(3)) {
        SettingsSection {
            for (repo in state.repos) {
                row {
                    val count = installed.count { sameRepo(it.repoUrl, repo.url) }
                    val line = if (count > 0) {
                        pluralStringResource(Res.plurals.onboarding_repo_picked, count, count)
                    } else {
                        stringResource(Res.string.onboarding_repo_open)
                    }
                    SettingLinkRow(Icons.Outlined.Extension, repo.name, line) { onRepo(repo) }
                }
            }
            row {
                SettingLinkRow(
                    Icons.Rounded.Add,
                    stringResource(Res.string.extensions_add_repo),
                    stringResource(Res.string.onboarding_repo_hint),
                ) {
                    before = null
                    extensions.onAddOpen()
                }
            }
        }
    }
    val files = listOf(Kind.Manga, Kind.Novel).filter { it in kinds }
    if (files.isNotEmpty()) {
        Box(Modifier.rise(4)) {
            SettingsSection { for (kind in files) row { FilesRow(kind == Kind.Novel) } }
        }
    }
    state.adding?.let {
        AddRepoDialog(it, extensions::onAddress, extensions::onAddConfirm, extensions::onAddDismiss)
    }
}

// Brings files of the person into the folder of local titles, and says how many came in.
@Composable
private fun FilesRow(novels: Boolean) {
    var added by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val pick = rememberFilesImporter { files ->
        scope.launch {
            val id = if (novels) LocalSources.NovelId else LocalSources.MangaId
            val readable = LocalSources.readableFiles(novels)
            withContext(Dispatchers.IO) {
                importLocalFiles(id, files.map { LocalImport(it.name, it.path, it.temporary) })
            }
            added += files.count { it.name.substringAfterLast('.', "").lowercase() in readable }
        }
    }
    val hint = if (novels) Res.string.onboarding_files_novels_hint else Res.string.onboarding_files_manga_hint
    SettingRow(
        stringResource(if (novels) Res.string.onboarding_files_novels else Res.string.onboarding_files_manga),
        subtitle = if (added > 0) {
            pluralStringResource(Res.plurals.onboarding_files_added, added, added)
        } else {
            stringResource(hint)
        },
        subtitleLines = 3,
        leading = { SettingIcon(Icons.Outlined.FileOpen) },
        trailing = { ListChevron() },
        onClick = pick,
    )
}
