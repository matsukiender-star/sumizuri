package com.sumizuri.app.feature.browse.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.folder_back
import com.sumizuri.app.shared.resources.folder_none
import com.sumizuri.app.shared.resources.folder_sources
import com.sumizuri.app.ui.kit.card.softPress
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// Suki: the words and the icon of a folder of Browse.
@Composable
internal fun folderTitle(key: FolderKey, name: String?): String = when (key) {
    is FolderKey.Factory -> stringResource(key.category.label)
    is FolderKey.Own -> name.orEmpty()
    FolderKey.None -> stringResource(Res.string.folder_none)
}

internal fun folderIcon(key: FolderKey): ImageVector = when (key) {
    is FolderKey.Factory -> key.category.icon
    is FolderKey.Own -> Icons.Outlined.Folder
    FolderKey.None -> Icons.Outlined.FolderOff
}

// One folder as a tile the size of a source: its icon, its name and how many sources it holds. A tap opens it.
@Composable
internal fun FolderTile(
    folder: SourceFolder,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    menu: @Composable () -> Unit = {},
) {
    Row(
        modifier.softPress(onOpen).padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(folderIcon(folder.key), null, Modifier.size(40.dp).padding(6.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                folderTitle(folder.key, folder.name),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(Res.plurals.folder_sources, folder.sources.size, folder.sources.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        menu()
    }
}

// The top of an open folder: a way back to the folders, its name and how many sources it holds.
@Composable
internal fun FolderHeader(folder: SourceFolder, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(Res.string.folder_back)) }
        Icon(folderIcon(folder.key), null, tint = MaterialTheme.colorScheme.primary)
        Text(
            folderTitle(folder.key, folder.name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            pluralStringResource(Res.plurals.folder_sources, folder.sources.size, folder.sources.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}
