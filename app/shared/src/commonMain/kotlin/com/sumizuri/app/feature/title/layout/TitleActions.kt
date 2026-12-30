package com.sumizuri.app.feature.title.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.download.Online
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.feature.elsewhere.OtherSourcesSheet
import com.sumizuri.app.feature.lists.AddToListDialog
import com.sumizuri.app.feature.rules.TitleRulesSheet
import com.sumizuri.app.feature.title.TitleCallbacks
import com.sumizuri.app.feature.title.TitleState
import com.sumizuri.app.feature.title.chapter.ChapterOptionsSheet
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.chapter_menu_mark_all_read
import com.sumizuri.app.shared.resources.chapter_menu_mark_all_unread
import com.sumizuri.app.shared.resources.chapter_menu_more
import com.sumizuri.app.shared.resources.chapter_menu_select_all
import com.sumizuri.app.shared.resources.chapter_options
import com.sumizuri.app.shared.resources.download_all
import com.sumizuri.app.shared.resources.download_delete_all
import com.sumizuri.app.shared.resources.download_title
import com.sumizuri.app.shared.resources.download_unread
import com.sumizuri.app.shared.resources.elsewhere_sources
import com.sumizuri.app.shared.resources.library_remove
import com.sumizuri.app.shared.resources.list_add_to
import com.sumizuri.app.shared.resources.refresh
import com.sumizuri.app.shared.resources.rules_title
import com.sumizuri.app.shared.resources.title_action_background
import com.sumizuri.app.shared.resources.title_action_edit
import com.sumizuri.app.shared.resources.title_action_move
import com.sumizuri.app.shared.resources.title_action_web
import com.sumizuri.app.shared.resources.title_copy_name
import com.sumizuri.app.shared.resources.title_menu_group
import com.sumizuri.app.shared.resources.title_share_link
import com.sumizuri.app.shared.resources.title_share_send
import com.sumizuri.app.shared.resources.title_view_chapters
import com.sumizuri.app.ui.kit.input.rememberCopyText
import com.sumizuri.app.ui.kit.input.rememberTextSharer
import com.sumizuri.app.ui.kit.menu.AppMenu
import com.sumizuri.app.ui.kit.menu.AppMenuDivider
import com.sumizuri.app.ui.kit.menu.AppMenuItem
import com.sumizuri.app.ui.kit.menu.AppMenuLabel
import com.sumizuri.app.ui.kit.web.LocalOpenSite
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.text.displayName
import com.sumizuri.app.ui.text.forKind
import kotlinx.coroutines.launch
import com.sumizuri.app.ui.language.stringResource

// The buttons at the right of the bar of a title page, the same on a phone and a computer: ask the source again, the options of the chapter list, and one menu with the things to do with all the chapters and then with the title itself. Each sits on the same round shade as the back arrow, so it reads over the cover.
@Composable
internal fun RowScope.TitleBarActions(
    state: TitleState,
    title: Title,
    calls: TitleCallbacks,
    onBackground: () -> Unit,
    shade: IconButtonColors,
) {
    var options by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    val openSite = LocalOpenSite.current
    // Suki: the menu copies the name and a link to share the title.
    val copy = rememberCopyText()
    val share = rememberTextSharer()
    val scope = rememberCoroutineScope()
    val name = title.displayName()
    val online by Online.state.collectAsStateWithLifecycle()
    if (state.readable) {
        IconButton(calls.onRefresh, enabled = !state.loading, colors = shade) {
            Icon(Icons.Outlined.Refresh, stringResource(Res.string.refresh))
        }
    }
    // The options of the list, tinted while a filter hides some chapters.
    IconButton({ options = true }, colors = shade) {
        Icon(
            Icons.Outlined.FilterList,
            stringResource(Res.string.chapter_options),
            tint = if (state.filtering) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
    }
    var lists by remember { mutableStateOf(false) }
    var others by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(false) }
    val web = title.webUrl?.takeIf { it.isNotBlank() }
    // The menu opens under its button, so the two are in one box.
    Box {
        IconButton({
            open = true
        }, colors = shade) { Icon(Icons.Outlined.MoreVert, stringResource(Res.string.chapter_menu_more)) }
        AppMenu(open, { open = false }) {
            @Composable
            fun item(text: String, icon: ImageVector, danger: Boolean = false, action: () -> Unit) =
                AppMenuItem(text, icon, {
                    open = false
                    action()
                }, danger = danger)
            // A preview has nothing to mark, pick or save.
            if (!state.preview) {
                AppMenuLabel(stringResource(Res.string.title_view_chapters.forKind(title.kind)))
                item(
                    stringResource(Res.string.chapter_menu_select_all),
                    Icons.Outlined.Checklist,
                    action = calls.selection.onSelectAll,
                )
                item(
                    stringResource(Res.string.chapter_menu_mark_all_read.forKind(title.kind)),
                    Icons.Outlined.DoneAll,
                ) { calls.onMarkAll(true) }
                item(
                    stringResource(Res.string.chapter_menu_mark_all_unread.forKind(title.kind)),
                    Icons.Outlined.RemoveDone,
                ) { calls.onMarkAll(false) }
                calls.downloads?.let { downloads ->
                    val start = downloads.onDownloadAll
                    if (start != null || state.downloads.isNotEmpty()) {
                        AppMenuDivider()
                        AppMenuLabel(stringResource(Res.string.download_title))
                    }
                    start?.let {
                        item(
                            stringResource(Res.string.download_unread.forKind(title.kind)),
                            Icons.Outlined.Download,
                        ) { it(true) }
                        item(stringResource(Res.string.download_all), Icons.Outlined.DownloadForOffline) { it(false) }
                    }
                    if (state.downloads.isNotEmpty()) {
                        item(
                            stringResource(Res.string.download_delete_all),
                            Icons.Outlined.DeleteOutline,
                            danger = true,
                            action = downloads.onRemoveAll,
                        )
                    }
                }
                AppMenuDivider()
                AppMenuLabel(stringResource(Res.string.title_menu_group))
                item(stringResource(Res.string.title_action_edit), Icons.Outlined.Edit, action = calls.onEdit)
                if (title.inLibrary) {
                    item(stringResource(Res.string.rules_title), Icons.AutoMirrored.Outlined.Rule) {
                        rules =
                            true
                    }
                }
            }
            if (state.preview) AppMenuLabel(stringResource(Res.string.title_menu_group))
            web?.let { address ->
                item(stringResource(Res.string.title_action_web), Icons.Outlined.Public) { openSite(address) }
            }
            item(stringResource(Res.string.title_copy_name), Icons.Outlined.ContentCopy) { copy(name) }
            // Suki: the phone sends the link with its share sheet, and a computer copies it. A title with no source to name, such as one read from a file, has no link.
            if (state.readable) {
                item(
                    stringResource(
                        if (share !=
                            null
                        ) {
                            Res.string.title_share_send
                        } else {
                            Res.string.title_share_link
                        },
                    ),
                    Icons.Outlined.Share,
                ) {
                    scope.launch { calls.shareLink()?.let(share ?: copy) }
                }
            }
            item(stringResource(Res.string.list_add_to), Icons.AutoMirrored.Outlined.PlaylistAdd) { lists = true }
            // A title that cannot be reached has a button for moving it of its own, and moving needs a connection.
            if (!state.preview && state.readable && online) {
                item(stringResource(Res.string.title_action_move), Icons.Outlined.SwapHoriz, action = calls.onMigrate)
            }
            if (!state.preview && online) {
                item(stringResource(Res.string.elsewhere_sources), Icons.Outlined.CloudSync) { others = true }
            }
            if (!state.preview && !title.coverUrl.isNullOrBlank()) {
                item(
                    stringResource(Res.string.title_action_background),
                    Icons.Outlined.CenterFocusStrong,
                    action = onBackground,
                )
            }
            if (!state.preview && title.inLibrary) {
                item(
                    stringResource(Res.string.library_remove),
                    Icons.Outlined.PlaylistRemove,
                    danger = true,
                    action = calls.onToggleLibrary,
                )
            }
        }
    }
    if (options) ChapterOptionsSheet(state, calls) { options = false }
    if (others) OtherSourcesSheet(title.id, calls.onFindOther) { others = false }
    if (rules) TitleRulesSheet(title) { rules = false }
    if (lists) AddToListDialog(listOf(title.name to title.kind)) { lists = false }
}
