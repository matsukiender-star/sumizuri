package com.sumizuri.app.feature.tv.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.browse.FolderKey
import com.sumizuri.app.data.browse.OwnFolder
import com.sumizuri.app.data.browse.SourceFolder
import com.sumizuri.app.data.browse.addBrowseFolder
import com.sumizuri.app.data.browse.folderOf
import com.sumizuri.app.data.browse.moveChoices
import com.sumizuri.app.data.browse.moveSource
import com.sumizuri.app.data.browse.text
import com.sumizuri.app.feature.browse.extensions.folderTitle
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.folder_move
import com.sumizuri.app.shared.resources.folder_name
import com.sumizuri.app.shared.resources.folder_new
import com.sumizuri.app.shared.resources.tv_cancel
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.ui.tv.TvButton
import com.sumizuri.app.ui.tv.TvOverlay
import com.sumizuri.app.ui.tv.TvShape
import com.sumizuri.app.ui.tv.TvTextEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

// Suki: the video sources of Browse on a TV, one row per folder with its name above. The first tile of the first row takes the focus.
internal fun LazyListScope.tvFolderRows(
    folders: List<SourceFolder>,
    first: FocusRequester,
    onOpen: (InstalledSource) -> Unit,
    onHold: (InstalledSource) -> Unit,
) {
    for (folder in folders) {
        item(key = "folder:${folder.key.text()}") {
            Text(
                folderTitle(folder.key, folder.name),
                Modifier.padding(start = 48.dp, top = 6.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item(key = "row:${folder.key.text()}") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(folder.sources, key = { it.id }) { source ->
                    val start = folder == folders.first() && source == folder.sources.first()
                    SourceTile(
                        source,
                        { onOpen(source) },
                        if (start) Modifier.focusRequester(first) else Modifier,
                    ) { onHold(source) }
                }
            }
        }
    }
}

// What can be done to a held video source: move it to one of the video folders or the person's, or to a new one. The folder it is in now is marked.
@Composable
internal fun TvMovePanel(
    source: InstalledSource,
    own: List<OwnFolder>,
    current: FolderKey,
    onMove: (FolderKey) -> Unit,
    onNewFolder: () -> Unit,
    onClose: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(4) {
            delay(120)
            runCatching { first.requestFocus() }
        }
    }
    val choices = moveChoices(source, own)
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(420.dp)
                .heightIn(max = 560.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, TvShape)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                source.name,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Res.string.folder_move),
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            for ((index, choice) in choices.withIndex()) {
                val (key, name) = choice
                val mark = if (key == current) "✓  " else ""
                TvButton(
                    mark + folderTitle(key, name),
                    { onMove(key) },
                    Modifier.fillMaxWidth().then(if (index == 0) Modifier.focusRequester(first) else Modifier),
                    main = key == current,
                )
            }
            TvButton(stringResource(Res.string.folder_new), onNewFolder, Modifier.fillMaxWidth(), main = false)
            TvButton(stringResource(Res.string.tv_cancel), onClose, Modifier.fillMaxWidth(), main = false)
        }
    }
}

// Suki: over the rows of the TV, the panel that moves a held video source to a folder, and the name of a new folder for it.
@Composable
internal fun TvFolderOverlays(
    holding: InstalledSource?,
    naming: InstalledSource?,
    own: List<OwnFolder>,
    moved: Map<String, String>,
    onHolding: (InstalledSource?) -> Unit,
    onNaming: (InstalledSource?) -> Unit,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    holding?.let { source ->
        NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = true) {
            onHolding(null)
        }
        TvMovePanel(
            source,
            own,
            folderOf(source, own, moved),
            onMove = { to ->
                onHolding(null)
                scope.launch { container.session.moveSource(source, to) }
            },
            onNewFolder = {
                onHolding(null)
                onNaming(source)
            },
            onClose = { onHolding(null) },
        )
    }
    naming?.let { source ->
        NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = true) {
            onNaming(null)
        }
        TvOverlay {
            TvTextEntry(
                stringResource(Res.string.folder_new),
                stringResource(Res.string.folder_name),
                "",
                false,
            ) { name ->
                onNaming(null)
                if (name.isNotBlank()) {
                    scope.launch {
                        container.session.moveSource(
                            source,
                            container.session.addBrowseFolder(name.trim()),
                        )
                    }
                }
            }
        }
    }
}
