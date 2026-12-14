package com.sumizuri.app.feature.browse.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sumizuri.app.playback.touchPlayer
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.browse_add_sources
import com.sumizuri.app.shared.resources.browse_feed_end
import com.sumizuri.app.shared.resources.browse_none_hint
import com.sumizuri.app.shared.resources.browse_none_title
import com.sumizuri.app.shared.resources.browse_retry
import com.sumizuri.app.shared.resources.browse_row_empty
import com.sumizuri.app.shared.resources.more
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.kit.card.softCard
import com.sumizuri.app.ui.kit.cover.CoverTile
import com.sumizuri.app.ui.kit.cover.PlaceGroup
import com.sumizuri.app.ui.kit.cover.TilePlace
import com.sumizuri.app.ui.kit.cover.rememberPlaceGlow
import com.sumizuri.app.ui.kit.page.EdgeRow
import com.sumizuri.app.ui.kit.page.PageGutter
import com.sumizuri.app.ui.motion.entrance
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

// How wide a cover is in a row unless the page says, and how close to the end of a row the next page is asked for.
private val RowCover = 124.dp
private const val RowMoreWithin = 4

// How wide a cover in a row is and the space between them, which the page sets to match its grid.
@Immutable
internal class RowLook(val cover: Dp, val gap: Dp)

internal val LocalRowLook = staticCompositionLocalOf { RowLook(RowCover, 12.dp) }

// The size the grid of a page this wide gives each cell, so the rows above it have covers just as big.
internal fun rowLook(width: Dp, cell: Dp, gap: Dp): RowLook {
    val room = (width - PageGutter * 2).coerceAtLeast(cell)
    val columns = ceil(room / (cell + gap)).toInt().coerceAtLeast(1)
    return RowLook((room - gap * (columns - 1)) / columns, gap)
}

// Asks for more once the row is near its end.
@Composable
internal fun MoreNearEnd(list: LazyListState, onMore: () -> Unit) {
    val latest by rememberUpdatedState(onMore)
    LaunchedEffect(list) {
        snapshotFlow {
            val info = list.layoutInfo
            info.totalItemsCount > 0 &&
                (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - RowMoreWithin
        }.distinctUntilChanged().collect { near -> if (near) latest() }
    }
}

// A row of covers that scrolls sideways to the edges of the page and asks for more as it nears its end.
@Composable
internal fun CoverRow(
    picks: List<Shown>,
    loading: Boolean,
    owned: Set<String>,
    showSource: Boolean,
    cover: Dp,
    onOpen: (Shown) -> Unit,
    onMore: () -> Unit,
) {
    val list = rememberLazyListState()
    val look = LocalRowLook.current
    // The places at the end breathe together.
    val glow = rememberPlaceGlow()
    MoreNearEnd(list, onMore)
    EdgeRow(list, look.gap) {
        items(picks, key = { it.key }) { pick ->
            SuggestionCover(pick, owned, showSource, onOpen, Modifier.animateItem().width(cover))
        }
        // The places have no key, so covers that arrive in front of them do not move the row.
        if (loading) {
            items(if (picks.isEmpty()) 6 else 2) { PlaceGroup(Modifier.width(cover), glow) { TilePlace() } }
        }
    }
}

// One title of a row or a grid: its cover, marked when the library has it, with the name of its source under it when the list mixes sources. A long press, the right button or the three dots open its menu.
@Composable
internal fun SuggestionCover(
    pick: Shown,
    owned: Set<String>,
    showSource: Boolean,
    onOpen: (Shown) -> Unit,
    modifier: Modifier,
) {
    val menu = rememberSuggestionMenu(pick)
    // Suki: the three dots show while the pointer rests on the cover, over the dots too, so the menu is not only behind the right button.
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Column(modifier.hoverable(hover), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box {
            CoverTile(
                pick.title,
                { onOpen(pick) },
                Modifier.menuPress(menu?.show),
                saved = pick is Pick && pick.name in owned,
                showUnread = false,
                onLongClick = menu?.show,
            )
            if (menu != null && !touchPlayer) {
                CoverMenuButton(
                    hovered || menu.open,
                    remember {
                        MutableInteractionSource()
                    },
                    Modifier.align(Alignment.TopEnd).padding(4.dp),
                    onClick = menu.show,
                )
            }
            SuggestionMenu(menu)
        }
        if (showSource) SourceLabel(pick)
    }
}

// The name of the source under a cover, for lists that mix sources.
@Composable
internal fun SourceLabel(pick: Shown, modifier: Modifier = Modifier) {
    Text(
        pick.from,
        modifier,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// The end of a list: nothing came back, with a way to ask again, or a quiet word that there is no more.
@Composable
internal fun FeedEnd(empty: Boolean, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (empty) Res.string.browse_row_empty else Res.string.browse_feed_end),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (empty) TextButton(onRetry) { Text(stringResource(Res.string.browse_retry)) }
    }
}

// The page with no source at all, which leads to adding some.
@Composable
internal fun NoSources(onManage: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .padding(horizontal = PageGutter)
            .fillMaxWidth()
            .entrance()
            .softCard()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Explore, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(Res.string.browse_none_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            stringResource(Res.string.browse_none_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InkButton(onManage) { Text(stringResource(Res.string.browse_add_sources)) }
    }
}

// Suki: the three dots over a suggestion, shown only while the pointer rests on it.
@Composable
private fun CoverMenuButton(
    shown: Boolean,
    source: MutableInteractionSource,
    modifier: Modifier = Modifier,
    onCover: Boolean = true,
    onClick: () -> Unit,
) {
    if (!shown) return
    IconButton(
        onClick,
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(if (onCover) Modifier.background(Color.Black.copy(alpha = 0.55f)) else Modifier),
        interactionSource = source,
    ) {
        Icon(
            Icons.Outlined.MoreVert,
            stringResource(Res.string.more),
            tint = if (onCover) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
