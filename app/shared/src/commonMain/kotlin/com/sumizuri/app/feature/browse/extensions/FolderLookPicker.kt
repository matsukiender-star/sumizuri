package com.sumizuri.app.feature.browse.extensions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.browse.FolderKey
import com.sumizuri.app.data.browse.FolderLook
import com.sumizuri.app.data.browse.folderLooks
import com.sumizuri.app.data.browse.setFolderLook
import com.sumizuri.app.data.browse.text
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.folder_look
import com.sumizuri.app.shared.resources.folder_look_color
import com.sumizuri.app.shared.resources.folder_look_icon
import com.sumizuri.app.shared.resources.folder_look_reset
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.kit.dialog.AppDialog
import com.sumizuri.app.ui.kit.dialog.CancelButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

// Suki: a color and an icon of the person's choice for each folder, so folders full of look-alike sources tell apart, and the full name of a source or a folder in a tip when the page has to cut it.

internal val FolderColors = listOf(
    Color(0xFFE57373),
    Color(0xFFFFB74D),
    Color(0xFFFFD54F),
    Color(0xFF81C784),
    Color(0xFF4DB6AC),
    Color(0xFF64B5F6),
    Color(0xFF9575CD),
    Color(0xFFF06292),
)

internal val FolderIcons: List<ImageVector> = listOf(
    Icons.Outlined.Star,
    Icons.Outlined.Favorite,
    Icons.Outlined.Bookmark,
    Icons.Outlined.LocalFireDepartment,
    Icons.Outlined.Bolt,
    Icons.Outlined.AutoStories,
    Icons.Outlined.Movie,
    Icons.Outlined.MusicNote,
    Icons.Outlined.Pets,
    Icons.Outlined.Translate,
    Icons.Outlined.Language,
    Icons.Outlined.Public,
)

// The look the person gave this folder, or null.
@Composable
internal fun rememberFolderLook(key: FolderKey): FolderLook? {
    val settings = LocalAppContainer.current.settings
    val looks by remember(settings) { settings.folderLooks() }.collectAsStateWithLifecycle(emptyMap())
    return looks[key.text()]
}

internal fun FolderLook.shownColor(): Color? = color?.let { FolderColors.getOrNull(it) }

internal fun FolderLook.shownIcon(): ImageVector? = icon?.let { FolderIcons.getOrNull(it) }

// The icon of a folder, the one the person chose first.
@Composable
internal fun folderIconShown(key: FolderKey): ImageVector = rememberFolderLook(key)?.shownIcon() ?: folderIcon(key)

// The full name over anything the page may cut, on a hover or a long press.
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun NameTip(name: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        { PlainTooltip { Text(name) } },
        rememberTooltipState(),
        modifier,
        content = content,
    )
}

// Picks a color and an icon for a folder, or takes them away.
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun FolderLookDialog(key: FolderKey, onDismiss: () -> Unit) {
    val settings = LocalAppContainer.current.settings
    val scope = rememberCoroutineScope()
    val start = rememberFolderLook(key) ?: FolderLook()
    var color by remember(start) { mutableStateOf(start.color) }
    var icon by remember(start) { mutableStateOf(start.icon) }
    val ink = MaterialTheme.colorScheme.primary
    fun save(look: FolderLook) {
        scope.launch { settings.setFolderLook(key, look) }
        onDismiss()
    }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.folder_look)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(Res.string.folder_look_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolderColors.forEachIndexed { index, shade ->
                        Box(
                            Modifier
                                .size(32.dp)
                                .background(shade, CircleShape)
                                .border(3.dp, if (color == index) ink else Color.Transparent, CircleShape)
                                .clickable { color = if (color == index) null else index },
                        )
                    }
                }
                Text(stringResource(Res.string.folder_look_icon), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolderIcons.forEachIndexed { index, vector ->
                        Box(
                            Modifier
                                .size(36.dp)
                                .border(2.dp, if (icon == index) ink else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { icon = if (icon == index) null else index },
                            contentAlignment = Alignment.Center,
                        ) { Icon(vector, null, Modifier.size(22.dp)) }
                    }
                }
            }
        },
        confirmButton = { InkButton({ save(FolderLook(color, icon)) }) { Text(stringResource(Res.string.folder_look)) } },
        dismissButton = {
            if (start != FolderLook()) TextButton({ save(FolderLook()) }) { Text(stringResource(Res.string.folder_look_reset)) } else CancelButton(onDismiss)
        },
    )
}
