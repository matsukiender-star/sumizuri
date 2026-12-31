package com.sumizuri.app.feature.browse.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sumizuri.app.feature.settings.system.AgeLimitButton
import com.sumizuri.app.shared.resources.browse_look_to_sources
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.browse_add_section
import com.sumizuri.app.shared.resources.browse_arrange
import com.sumizuri.app.shared.resources.browse_edit
import com.sumizuri.app.shared.resources.browse_edit_copy
import com.sumizuri.app.shared.resources.browse_edit_done
import com.sumizuri.app.shared.resources.browse_edit_reset
import com.sumizuri.app.shared.resources.browse_edit_share
import com.sumizuri.app.shared.resources.browse_manage
import com.sumizuri.app.shared.resources.browse_refresh
import com.sumizuri.app.shared.resources.browse_title
import com.sumizuri.app.shared.resources.discover_show_hidden
import com.sumizuri.app.shared.resources.global_search_title
import com.sumizuri.app.shared.resources.more
import com.sumizuri.app.shared.resources.nav_search
import com.sumizuri.app.shared.resources.profile_edit_short
import com.sumizuri.app.shared.resources.sources_count
import com.sumizuri.app.shared.resources.suki_identify_short
import com.sumizuri.app.shared.resources.suki_identify_title
import com.sumizuri.app.ui.kit.art.InkTonalButton
import com.sumizuri.app.ui.kit.menu.AppMenu
import com.sumizuri.app.ui.kit.menu.AppMenuItem
import com.sumizuri.app.ui.kit.page.PageTopBar
import com.sumizuri.app.ui.kit.page.TopBarButton
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource

// What the bar has while the page is changed: whether it is, whether the parts are arranged, and the ways to arrange them, add one and share them.
internal class EditTools(
    val editing: Boolean = false,
    val arranging: Boolean = false,
    val onArrange: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onShare: () -> Unit = {},
)

// The bar of the page: its name, how many sources there are, and the ways to search, ask again, manage the sources and change the page. While the page is changed it has the ways to arrange the parts, add one, start over, copy another kind or share them, and Done.
@Composable
internal fun DiscoverTopBar(state: DiscoverState, calls: DiscoverCalls, tools: EditTools, onEdit: (Boolean) -> Unit) {
    val editing = tools.editing
    val subtitle = if (state.loaded && !editing) {
        pluralStringResource(Res.plurals.sources_count, state.sourceCount, state.sourceCount)
    } else {
        null
    }
    PageTopBar(stringResource(if (editing) Res.string.browse_edit else Res.string.browse_title), subtitle = subtitle) {
        if (editing) {
            TopBarButton(
                tools.onArrange,
                Icons.Outlined.SwapVert,
                stringResource(Res.string.browse_arrange),
                shortLabel = stringResource(Res.string.browse_arrange),
                selected = tools.arranging,
            )
            TopBarButton(
                tools.onAdd,
                Icons.Outlined.Add,
                stringResource(Res.string.browse_add_section),
                shortLabel = stringResource(Res.string.browse_add_section),
            )
            EditMenu(state, calls, tools.onShare)
            InkTonalButton({ onEdit(false) }, Modifier.padding(start = 4.dp, end = 8.dp)) {
                Text(stringResource(Res.string.browse_edit_done))
            }
            return@PageTopBar
        }
        // Hides the sources and titles for adults, the same setting as on the page of the sources and in the library.
        AgeLimitButton()
        TopBarButton(
            calls.onIdentify,
            Icons.Outlined.ImageSearch,
            stringResource(Res.string.suki_identify_title),
            shortLabel = stringResource(Res.string.suki_identify_short),
        )
        if (state.sourceCount > 0) {
            // Suki: with one source chosen, the search is its own page, with its whole catalog, the one before Browse.
            val one = state.chosen
            TopBarButton(
                { if (one != null) calls.onOpenSource(one) else calls.onSearch(state.kind) },
                Icons.Outlined.Search,
                stringResource(Res.string.global_search_title),
                shortLabel = stringResource(Res.string.nav_search),
            )
            TopBarButton(
                calls.onRefresh,
                Icons.Outlined.Refresh,
                stringResource(Res.string.browse_refresh),
                shortLabel = stringResource(Res.string.browse_refresh),
            )
        }
        if (state.kind != null) {
            TopBarButton(
                { onEdit(true) },
                Icons.Outlined.Edit,
                stringResource(Res.string.browse_edit),
                shortLabel = stringResource(Res.string.profile_edit_short),
            )
        }
        TopBarButton(
            calls.onManage,
            Icons.Outlined.Extension,
            stringResource(Res.string.browse_manage),
            shortLabel = stringResource(Res.string.browse_manage),
            badge = { if (state.updates > 0) Badge() },
        )
    }
}

// The menu of the editor: the parts Browse came with, the parts of another kind, or sharing the parts as a file.
@Composable
private fun EditMenu(state: DiscoverState, page: DiscoverCalls, onShare: () -> Unit) {
    val calls = page.layout
    var open by remember { mutableStateOf(false) }
    Box {
        TopBarButton(
            { open = true },
            Icons.Outlined.MoreVert,
            stringResource(Res.string.more),
            shortLabel = stringResource(Res.string.more),
        )
        AppMenu(open, { open = false }) {
            AppMenuItem(
                text = { Text(stringResource(Res.string.browse_look_to_sources)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ViewList, null) },
                onClick = {
                    open = false
                    page.onShowSources()
                },
            )
            AppMenuItem(
                text = { Text(stringResource(Res.string.browse_edit_share)) },
                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                onClick = {
                    open = false
                    onShare()
                },
            )
            if (state.hidden.isNotEmpty()) {
                AppMenuItem(
                    text = { Text(stringResource(Res.string.discover_show_hidden, state.hidden.size)) },
                    leadingIcon = { Icon(Icons.Outlined.Visibility, null) },
                    onClick = {
                        open = false
                        page.onShowHidden()
                    },
                )
            }
            AppMenuItem(
                text = { Text(stringResource(Res.string.browse_edit_reset)) },
                leadingIcon = { Icon(Icons.Outlined.RestartAlt, null) },
                onClick = {
                    open = false
                    calls.onReset()
                },
            )
            for (other in state.kinds) {
                if (other == state.kind) continue
                AppMenuItem(
                    text = { Text(stringResource(Res.string.browse_edit_copy, stringResource(other.label))) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                    onClick = {
                        open = false
                        calls.onCopy(other)
                    },
                )
            }
        }
    }
}

internal fun open(calls: DiscoverCalls): (Shown) -> Unit = { shown ->
    when (shown) {
        is Pick -> calls.onOpenEntry(shown.source, shown.entry)
        is Held -> calls.onOpenSaved(shown.title.id)
    }
}
