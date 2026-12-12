package com.sumizuri.app.feature.library.tile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.data.model.library.LibraryDisplayStyle
import com.sumizuri.app.feature.browse.manage.onRightClick
import com.sumizuri.app.feature.title.CoverMenu
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.more
import com.sumizuri.app.ui.kit.cover.CoverPick
import com.sumizuri.app.ui.kit.focusRing
import com.sumizuri.app.ui.motion.entrance
import com.sumizuri.app.ui.motion.feedbackScale
import com.sumizuri.app.ui.text.displayName
import org.jetbrains.compose.resources.stringResource

// One title of the library in the layout the person chose.
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryTile(
    title: Title,
    style: LibraryDisplayStyle,
    context: TileContext,
    pick: CoverPick,
    calls: TileCalls,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val tileHovered by source.collectIsHoveredAsState()
    val tileFocused by source.collectIsFocusedAsState()
    // Suki: the menu button sits over the tile, not inside it, so the tile alone loses the pointer the moment it reaches the button and the button would vanish under it. The box around both keeps the hover, and the button keeps itself shown while it holds the keyboard focus.
    val boxSource = remember { MutableInteractionSource() }
    val boxHovered by boxSource.collectIsHoveredAsState()
    val buttonSource = remember { MutableInteractionSource() }
    val buttonHovered by buttonSource.collectIsHoveredAsState()
    val buttonFocused by buttonSource.collectIsFocusedAsState()
    val hovered = tileHovered || boxHovered || buttonHovered
    // Suki: a right click on a cover opens its menu; the long press stays what the person set it to.
    var coverMenu by remember { mutableStateOf(false) }
    val tap = Modifier
        .onRightClick { coverMenu = true }
        .entrance()
        .feedbackScale(
            source,
        ).combinedClickable(
            interactionSource = source,
            indication = null,
            onClick = calls.onClick,
            onLongClick = calls.onLongClick,
            onDoubleClick = calls.onDoubleClick,
        )
    val menuShown = hovered || tileFocused || buttonFocused || coverMenu
    val listStyle = style == LibraryDisplayStyle.List || style == LibraryDisplayStyle.CompactList
    Box(modifier.hoverable(boxSource)) {
        when (style) {
            LibraryDisplayStyle.ComfortableGrid -> Column(tap) {
                HoverCover(title, hovered, calls.onContinue) { TileCover(title, context, pick, nameOver = false) }
                Text(
                    title.displayName(),
                    Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall.scaled(context.nameScale),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LibraryDisplayStyle.CompactGrid -> Box(tap) {
                HoverCover(title, hovered, calls.onContinue) { TileCover(title, context, pick, nameOver = true) }
            }

            LibraryDisplayStyle.CoverGrid -> Box(tap) {
                HoverCover(title, hovered, calls.onContinue) { TileCover(title, context, pick, nameOver = false) }
            }

            LibraryDisplayStyle.PanoramaGrid -> Box(tap) {
                HoverCover(title, hovered, calls.onContinue) {
                    TileCover(title, context, pick, nameOver = true, aspect = context.panoramaAspect)
                }
            }

            LibraryDisplayStyle.List -> ListRow(title, context, pick, tap, hovered, compact = false) {
                CoverMenuButton(menuShown, buttonSource, buttonFocused, onCover = false) { coverMenu = true }
            }

            LibraryDisplayStyle.CompactList -> ListRow(title, context, pick, tap, hovered, compact = true) {
                CoverMenuButton(menuShown, buttonSource, buttonFocused, onCover = false) { coverMenu = true }
            }
        }
        // Suki: the cover menu also opens from a button that shows while the pointer rests on the tile or the tile or the button has the keyboard focus, so the right click is not the only way in. On a cover it steps below the marks at the top end when any show there, instead of sitting on the count of unread chapters. A row keeps a place for it at its end, in ListRow.
        if (!listStyle) {
            CoverMenuButton(
                menuShown,
                buttonSource,
                buttonFocused,
                Modifier.align(Alignment.TopEnd).padding(
                    top = if (hasTopEndMarks(title, context)) 34.dp else 4.dp,
                    end = 4.dp,
                ),
            ) { coverMenu = true }
        }
        CoverMenu(title, coverMenu, { coverMenu = false })
    }
}

// Suki: the three dots over a cover or at the end of a row, shown only while the tile is rested on or focused, with the ring of the keyboard focus on it.
@Composable
private fun CoverMenuButton(
    shown: Boolean,
    source: MutableInteractionSource,
    focused: Boolean,
    modifier: Modifier = Modifier,
    onCover: Boolean = true,
    onClick: () -> Unit,
) {
    if (!shown) return
    IconButton(
        onClick,
        modifier.size(40.dp).clip(CircleShape)
            .then(if (onCover) Modifier.background(Color.Black.copy(alpha = 0.55f)) else Modifier)
            .focusRing(focused),
        interactionSource = source,
    ) {
        Icon(
            Icons.Outlined.MoreVert,
            stringResource(Res.string.more),
            tint = if (onCover) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
