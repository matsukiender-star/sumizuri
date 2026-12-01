package com.sumizuri.app.feature.browse.hub

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.folder_none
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
