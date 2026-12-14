package com.sumizuri.app.feature.browse.extensions

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Theaters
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.browse.FolderFaceKind
import com.sumizuri.app.data.browse.FolderKey
import com.sumizuri.app.data.browse.FolderLook
import com.sumizuri.app.data.browse.folderLooks
import com.sumizuri.app.data.browse.folderPictureId
import com.sumizuri.app.data.browse.setFolderLook
import com.sumizuri.app.data.browse.text
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.folder_face
import com.sumizuri.app.shared.resources.folder_face_icon
import com.sumizuri.app.shared.resources.folder_face_pick
import com.sumizuri.app.shared.resources.folder_face_pick_again
import com.sumizuri.app.shared.resources.folder_face_pick_failed
import com.sumizuri.app.shared.resources.folder_face_picture
import com.sumizuri.app.shared.resources.folder_face_sources
import com.sumizuri.app.shared.resources.folder_look
import com.sumizuri.app.shared.resources.folder_look_color
import com.sumizuri.app.shared.resources.folder_look_icon
import com.sumizuri.app.shared.resources.folder_look_reset
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.kit.chips.SoftChip
import com.sumizuri.app.ui.kit.dialog.AppDialog
import com.sumizuri.app.ui.kit.dialog.CancelButton
import com.sumizuri.app.ui.kit.image.imageRequest
import com.sumizuri.app.ui.kit.input.rememberImagePicker
import com.sumizuri.app.ui.kit.input.squareAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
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
    // Suki: more of them, always added at the end, since a folder keeps its icon by its place in this list.
    Icons.Outlined.Home,
    Icons.Outlined.School,
    Icons.Outlined.SportsEsports,
    Icons.Outlined.Science,
    Icons.Outlined.Psychology,
    Icons.Outlined.Brush,
    Icons.Outlined.Theaters,
    Icons.Outlined.Spa,
    Icons.Outlined.Nightlight,
    Icons.Outlined.Diamond,
    Icons.Outlined.Flag,
    Icons.Outlined.Lock,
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

// Picks a color and an icon for a folder, what its circle shows, and a picture of the person's own, or takes them all away.
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun FolderLookDialog(key: FolderKey, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val start = rememberFolderLook(key) ?: FolderLook()
    var color by remember(start) { mutableStateOf(start.color) }
    var icon by remember(start) { mutableStateOf(start.icon) }
    var face by remember(start) { mutableStateOf(start.face) }
    // A new picture waits here until the look is saved, so leaving the dialog never loses the one there was.
    var picked by remember { mutableStateOf<ByteArray?>(null) }
    var failed by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { bytes ->
        scope.launch {
            val square = withContext(Dispatchers.Default) { squareAvatar(bytes, FolderPictureSize) }
            failed = square == null
            if (square != null) {
                picked = square
                face = FolderFaceKind.Picture
            }
        }
    }
    val ink = MaterialTheme.colorScheme.primary
    fun save(look: FolderLook) {
        val bytes = picked
        scope.launch {
            val id = folderPictureId(key)
            val next = when {
                look == FolderLook() -> look

                bytes != null && look.face == FolderFaceKind.Picture -> look.copy(
                    picture = container.coverFiles.save(id, bytes),
                )

                else -> look.copy(picture = start.picture)
            }
            if (next.picture == null) container.coverFiles.forget(id)
            settings.setFolderLook(key, next)
        }
        onDismiss()
    }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.folder_look)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(Res.string.folder_face), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((kind, label) in FaceChoices) {
                        SoftChip(face == kind, { face = kind }, { Text(stringResource(label)) })
                    }
                }
                if (face == FolderFaceKind.Picture) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val shown = remember(picked) { picked?.decodeToImageBitmap() }
                        val thumb = Modifier.size(48.dp).clip(CircleShape)
                        when {
                            shown != null -> Image(shown, null, thumb, contentScale = ContentScale.Crop)

                            start.picture != null -> AsyncImage(
                                imageRequest(start.picture),
                                null,
                                thumb,
                                contentScale = ContentScale.Crop,
                            )
                        }
                        val again = shown != null || start.picture != null
                        TextButton(pick) {
                            Text(
                                stringResource(
                                    if (again) Res.string.folder_face_pick_again else Res.string.folder_face_pick,
                                ),
                            )
                        }
                    }
                    if (failed) {
                        Text(
                            stringResource(Res.string.folder_face_pick_failed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Text(stringResource(Res.string.folder_look_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FolderIcons.forEachIndexed { index, vector ->
                        Box(
                            Modifier
                                .size(40.dp)
                                .border(2.dp, if (icon == index) ink else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { icon = if (icon == index) null else index },
                            contentAlignment = Alignment.Center,
                        ) { Icon(vector, null, Modifier.size(22.dp)) }
                    }
                }
            }
        },
        confirmButton = {
            // A picture face with no picture yet has nothing to show, so it waits for one.
            val ready = face != FolderFaceKind.Picture || picked != null || start.picture != null
            InkButton(
                { save(FolderLook(color, icon, face)) },
                enabled = ready,
            ) { Text(stringResource(Res.string.folder_look)) }
        },
        dismissButton = {
            if (start !=
                FolderLook()
            ) {
                TextButton({ save(FolderLook()) }) { Text(stringResource(Res.string.folder_look_reset)) }
            } else {
                CancelButton(onDismiss)
            }
        },
    )
}

// The pictures of folders are small, as they only fill a circle.
private const val FolderPictureSize = 256

private val FaceChoices = listOf(
    FolderFaceKind.Sources to Res.string.folder_face_sources,
    FolderFaceKind.Icon to Res.string.folder_face_icon,
    FolderFaceKind.Picture to Res.string.folder_face_picture,
)
