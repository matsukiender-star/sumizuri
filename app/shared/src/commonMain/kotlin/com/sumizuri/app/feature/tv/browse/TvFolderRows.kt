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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.feature.browse.hub.FolderKey
import com.sumizuri.app.feature.browse.hub.OwnFolder
import com.sumizuri.app.feature.browse.hub.SourceFolder
import com.sumizuri.app.feature.browse.hub.folderTitle
import com.sumizuri.app.feature.browse.hub.text
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.folder_move
import com.sumizuri.app.shared.resources.folder_new
import com.sumizuri.app.shared.resources.tv_cancel
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.SourceCategory
import com.sumizuri.app.ui.tv.TvButton
import com.sumizuri.app.ui.tv.TvShape
import kotlinx.coroutines.delay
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
    val choices =
        SourceCategory.entries.filter { it.kind == Kind.Anime }.map { FolderKey.Factory(it) to null as String? } +
            own.sortedBy { it.name.lowercase() }.map { FolderKey.Own(it.id) to it.name }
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
