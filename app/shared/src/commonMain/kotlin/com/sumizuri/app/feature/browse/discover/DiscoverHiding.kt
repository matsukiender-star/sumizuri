package com.sumizuri.app.feature.browse.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sumizuri.app.feature.browse.hub.folderIcon
import com.sumizuri.app.feature.browse.hub.folderTitle
import com.sumizuri.app.feature.browse.hub.text
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.discover_bring_back
import com.sumizuri.app.shared.resources.discover_favorites
import com.sumizuri.app.shared.resources.discover_hidden
import com.sumizuri.app.shared.resources.discover_hide
import com.sumizuri.app.shared.resources.discover_hide_adult
import com.sumizuri.app.shared.resources.discover_hide_suggestion
import com.sumizuri.app.shared.resources.discover_hide_suggestion_message
import com.sumizuri.app.shared.resources.discover_more
import com.sumizuri.app.shared.resources.discover_send_hidden
import com.sumizuri.app.shared.resources.discover_show_hidden
import com.sumizuri.app.shared.resources.discover_update_sources
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.ui.kit.cover.SourceMark
import com.sumizuri.app.ui.kit.dialog.ConfirmDialog
import com.sumizuri.app.ui.kit.menu.AppMenu
import com.sumizuri.app.ui.kit.menu.AppMenuItem
import com.sumizuri.app.ui.kit.page.PageGutter
import com.sumizuri.app.ui.kit.page.bleed
import com.sumizuri.app.ui.kit.scroll.ArrowRow
import com.sumizuri.app.ui.kit.scroll.mouseDragScroll
import org.jetbrains.compose.resources.stringResource

// Suki: hiding on the Browse page. A long press or the right button on a suggestion hides it, and on a source sends it to Hidden; the strip shows the favorites, the folders of the sources and Hidden.

// What a long press on a suggestion does, given by the page to every list of it.
internal val LocalHideSuggestion = compositionLocalOf<((Pick) -> Unit)?> { null }

// The right button of a mouse does what a long press does, since a mouse has no long press people think of.
internal fun Modifier.menuPress(onMenu: (() -> Unit)?): Modifier = if (onMenu == null) {
    this
} else {
    pointerInput(onMenu) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    event.changes.forEach { it.consume() }
                    onMenu()
                }
            }
        }
    }
}

// A suggestion that opens with a tap and offers to be hidden with a long press or the right button.
@Composable
internal fun Modifier.suggestionClick(pick: Pick, onClick: () -> Unit): Modifier {
    val hide = LocalHideSuggestion.current?.let { { it(pick) } }
    return menuPress(hide).combinedClickable(onLongClick = hide, onClick = onClick)
}

// What a long press on a suggestion shown as a cover does.
@Composable
internal fun hideOf(pick: Pick): (() -> Unit)? = LocalHideSuggestion.current?.let { { it(pick) } }

// Asks before a suggestion is hidden, saying its source moves down in the favorites.
@Composable
internal fun HideSuggestionDialog(pick: Pick, onHide: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        stringResource(Res.string.discover_hide_suggestion),
        stringResource(Res.string.discover_hide_suggestion_message, pick.entry.title, pick.source.name),
        stringResource(Res.string.discover_hide),
        onConfirm = onHide,
        onDismiss = onDismiss,
    )
}

// The strip: the favorites mixed, then a circle for each folder that opens its sources in place, then Hidden at the end.
@Composable
internal fun FolderStrip(state: DiscoverState, calls: DiscoverCalls) {
    val list = rememberLazyListState()
    var open by remember(state.kind) { mutableStateOf<String?>(null) }
    val chosen = state.chosen?.id
    ArrowRow(list, Modifier.bleed(PageGutter).fillMaxWidth()) {
        LazyRow(
            Modifier.fillMaxWidth().mouseDragScroll(list, horizontal = true),
            state = list,
            contentPadding = PaddingValues(horizontal = PageGutter),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item("all") {
                StripItem(
                    stringResource(Res.string.discover_favorites),
                    chosen == null,
                    { calls.onSource(null) },
                ) { MixedMark() }
            }
            for (folder in state.folders) {
                val key = "folder:" + folder.key.text()
                val opened = open == key
                item(key) {
                    StripItem(
                        folderTitle(folder.key, folder.name),
                        opened || folder.sources.any { it.id == chosen },
                        { open = if (opened) null else key },
                    ) { CircleMark(folderIcon(folder.key)) }
                }
                if (opened) {
                    items(
                        folder.sources,
                        key = { "$key/${it.id}" },
                    ) { StripSource(it, chosen, hidden = false, calls) }
                }
            }
            if (state.hidden.isNotEmpty()) {
                val opened = open == "hidden"
                item("hidden") {
                    StripItem(
                        stringResource(Res.string.discover_hidden),
                        opened || state.hidden.any { it.id == chosen },
                        { open = if (opened) null else "hidden" },
                    ) { CircleMark(Icons.Outlined.VisibilityOff) }
                }
                if (opened) {
                    items(
                        state.hidden,
                        key = { "hidden/${it.id}" },
                    ) { StripSource(it, chosen, hidden = true, calls) }
                }
            }
        }
    }
}

// One source of an open folder, with its menu to send it to Hidden or bring it back.
@Composable
private fun StripSource(source: InstalledSource, chosen: String?, hidden: Boolean, calls: DiscoverCalls) {
    var menu by remember { mutableStateOf(false) }
    Box {
        StripItem(source.name, chosen == source.id, { calls.onSource(source.id) }, onMenu = { menu = true }) {
            SourceMark(source.iconUrl, Modifier.clip(CircleShape), size = StripPicture, sourceId = source.id)
        }
        AppMenu(menu, { menu = false }) {
            AppMenuItem(
                stringResource(if (hidden) Res.string.discover_bring_back else Res.string.discover_send_hidden),
                if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                {
                    menu = false
                    calls.onHideSource(source.id, !hidden)
                },
            )
        }
    }
}

// The mark of a folder or of Hidden: its icon on a soft circle.
@Composable
private fun CircleMark(icon: ImageVector) {
    Box(
        Modifier.size(StripPicture).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
}

// The menu of the bar: adult titles shown or hidden, the hidden suggestions shown again, and the sources with a newer version updated.
@Composable
internal fun DiscoverMenu(state: DiscoverState, calls: DiscoverCalls) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(Icons.Outlined.MoreVert, stringResource(Res.string.discover_more)) }
        AppMenu(open, { open = false }) {
            AppMenuItem(
                stringResource(Res.string.discover_hide_adult),
                Icons.Outlined.VisibilityOff,
                { calls.onHideAdult(!state.hideAdult) },
                chosen = state.hideAdult,
            )
            if (state.hiddenTitles > 0) {
                AppMenuItem(
                    stringResource(Res.string.discover_show_hidden),
                    Icons.Outlined.Visibility,
                    {
                        open = false
                        calls.onShowHiddenTitles()
                    },
                    trailing = state.hiddenTitles.toString(),
                )
            }
            if (state.updates > 0) {
                AppMenuItem(
                    stringResource(Res.string.discover_update_sources),
                    Icons.Outlined.Update,
                    {
                        open = false
                        calls.onUpdateAll()
                    },
                    trailing = state.updates.toString(),
                )
            }
        }
    }
}
