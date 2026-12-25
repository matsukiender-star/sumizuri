package com.sumizuri.app.feature.browse.discover

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.browse.BrowseSection
import com.sumizuri.app.data.browse.SectionContent
import com.sumizuri.app.data.browse.SectionStyle
import com.sumizuri.app.data.browse.browseData
import com.sumizuri.app.data.browse.newSectionId
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.share.ShareKind
import com.sumizuri.app.feature.browse.manage.SourceCalls
import com.sumizuri.app.feature.lists.libraryGrid
import com.sumizuri.app.feature.share.ShareDialog
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.browse_add_section
import com.sumizuri.app.shared.resources.browse_arrange
import com.sumizuri.app.shared.resources.browse_edit
import com.sumizuri.app.shared.resources.browse_edit_copy
import com.sumizuri.app.shared.resources.browse_edit_done
import com.sumizuri.app.shared.resources.browse_edit_reset
import com.sumizuri.app.shared.resources.browse_edit_share
import com.sumizuri.app.shared.resources.browse_look_to_sources
import com.sumizuri.app.shared.resources.browse_manage
import com.sumizuri.app.shared.resources.browse_refresh
import com.sumizuri.app.shared.resources.browse_title
import com.sumizuri.app.shared.resources.discover_show_hidden
import com.sumizuri.app.shared.resources.global_search_title
import com.sumizuri.app.shared.resources.more
import com.sumizuri.app.shared.resources.share_kind_browse
import com.sumizuri.app.shared.resources.share_title
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.ui.kit.chips.FilterTabs
import com.sumizuri.app.ui.kit.page.HidingBarFrame
import com.sumizuri.app.ui.kit.page.PageGutter
import com.sumizuri.app.ui.kit.page.PageList
import com.sumizuri.app.ui.kit.page.ReadableColumn
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import com.sumizuri.app.ui.language.stringResource

// What the Browse page can ask for.
internal class DiscoverCalls(
    val onKind: (Kind) -> Unit,
    val onSource: (String?) -> Unit,
    val onMore: (String) -> Unit,
    val onNeed: (String, Int) -> Unit,
    val onDetail: (String, List<Pick>) -> Unit,
    val onRefresh: () -> Unit,
    val onSearch: (Kind?) -> Unit,
    val onManage: () -> Unit,
    val onOpenSource: (InstalledSource) -> Unit,
    val onOpenEntry: (InstalledSource, SourceEntry) -> Unit,
    val onOpenSaved: (Long) -> Unit,
    val layout: LayoutCalls,
    // The menu of a source in the strip.
    val source: SourceCalls,
    // Hides one suggestion, and shows every hidden one again.
    val onHide: (Pick) -> Unit = {},
    val onShowHidden: () -> Unit = {},
    // Suki: adds a suggestion to the library from its menu.
    val onAdd: (Pick) -> Unit = {},
    // Turns Browse into the list of the sources.
    val onShowSources: () -> Unit = {},
)

// What changes the parts of the page.
internal class LayoutCalls(
    val onSections: (List<BrowseSection>) -> Unit,
    val onReset: () -> Unit,
    val onCopy: (Kind) -> Unit,
    val onMix: (Int) -> Unit,
)

// The widest the page grows before it is centered when it only has words to show.
private val PageWidth = 1100.dp

// How close to the end of the page more titles are asked for the endless grid.
private const val MoreWithin = 6

// The room under the button that adds a part, so the bar of the app that floats over the page never covers it.
private val AddRoom = 96.dp

// Browse: a tab for each kind, then the parts the person laid out for that kind, which by default are the strip of sources, a spotlight and a chart of the popular, rows of the latest and of the ones for the person, and a grid of more that pages in as the page scrolls. The pencil in the bar turns the page into its editor, where each part has a bar that moves, changes, hides or removes it, and a button at the end adds one.
@Composable
internal fun DiscoverScreen(state: DiscoverState, calls: DiscoverCalls) {
    // The suggestion its menu asks to hide.
    var asking by remember { mutableStateOf<Pick?>(null) }
    asking?.let { pick ->
        HideSuggestionDialog(pick, {
            calls.onHide(pick)
            asking = null
        }, { asking = null })
    }
    // Made once, so every title that reads it is not drawn again each time the page changes.
    val actions = remember(calls) { SuggestionActions(calls.onAdd, calls.onOpenSource) { pick -> asking = pick } }
    CompositionLocalProvider(LocalSuggestionActions provides actions) { DiscoverPage(state, calls) }
}

@Composable
private fun DiscoverPage(state: DiscoverState, calls: DiscoverCalls) {
    val kind = state.kind
    if (kind == null) {
        ReadableColumn(PageWidth) {
            Column(Modifier.fillMaxSize()) {
                DiscoverTopBar(state, calls, EditTools(), onEdit = {})
                // Until the sources are read, the shape of the page stands in for it, so it does not jump when it fills.
                if (state.loaded) NoSources(calls.onManage, Modifier.padding(top = 8.dp)) else BrowsePlace()
            }
        }
        return
    }
    var editing by rememberSaveable { mutableStateOf(false) }
    var changing by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var arranging by rememberSaveable { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    val onOpen = remember(calls) { open(calls) }
    val kept = remember { HashMap<String, List<Shown>>() }
    val slices = remember(state, editing) { slicesOf(state, editing, kept) }
    // Kept outside the part that starts over for each choice, so the strip stays as it was.
    val strip = rememberStripMemory(kind)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val look = libraryGrid()
        val room = maxWidth - PageGutter * 2
        val rows =
            remember(maxWidth, look.cellWidth, look.gridGap) { rowLook(maxWidth, look.cellWidth.dp, look.gridGap.dp) }
        val page = SectionPage(state, calls, onOpen, room, look.cellWidth.dp, look.gridGap.dp, editing, strip)
        CompositionLocalProvider(LocalRowLook provides rows) {
            HidingBarFrame(
                hold = editing,
                top = {
                    DiscoverTopBar(
                        state,
                        calls,
                        EditTools(
                            editing,
                            arranging,
                            { arranging = !arranging },
                            { adding = true },
                            { sharing = true },
                        ),
                    ) {
                        editing = it
                        if (!it) arranging = false
                    }
                },
            ) {
                if (editing && arranging) {
                    ArrangeList(kind, state.sections, calls.layout) { changing = it }
                    return@HidingBarFrame
                }
                // Each choice has its own place on the page, so a new choice starts at its top.
                key(state.place) {
                    val list = rememberLazyListState()
                    EndlessMore(list, slices, calls)
                    PageList(state = list, gap = 10.dp) {
                        if (state.kinds.size > 1) {
                            item(key = "tabs") {
                                FilterTabs(state.kinds.map { it to stringResource(it.label) }, kind, calls.onKind)
                            }
                        }
                        val sections = state.sections
                        slices.forEach { slice ->
                            val id = slice.section.id
                            if (editing) {
                                item(key = "bar:$id") {
                                    SectionBar(
                                        slice.section,
                                        kind,
                                        movesOf(sections, id, calls.layout) { changing = id },
                                        Modifier.animateItem(),
                                    )
                                }
                            }
                            sectionParts(slice, page)
                        }
                        if (!editing && nothingCame(slices)) {
                            item(key = "nothing") { NothingCame(state.chosen, calls, Modifier.animateItem()) }
                        }
                        if (editing) {
                            item(key = "add") { AddSectionButton({ adding = true }, Modifier.animateItem()) }
                            item(key = "room") { Spacer(Modifier.height(AddRoom)) }
                        }
                    }
                }
            }
        }
    }
    val sections = state.sections
    changing?.let { id ->
        // A part that was just added shows its sheet once it is kept, which takes a moment.
        val section = sections.firstOrNull { it.id == id } ?: return@let
        SectionSheet(
            section,
            kind,
            state.strip,
            state.mixCount to calls.layout.onMix,
            { calls.layout.onSections(sections.changed(id) { _ -> it }) },
            {
                changing = null
                calls.layout.onSections(sections.filter { it.id != id })
            },
        ) { changing = null }
    }
    if (sharing) {
        ShareDialog(
            stringResource(Res.string.share_title, stringResource(Res.string.share_kind_browse)),
            "Browse",
            ShareKind.Browse,
            remember(kind, sections) { browseData(kind, sections) },
        ) { sharing = false }
    }
    if (adding) {
        AddSectionSheet(kind, sections.any { it.content == SectionContent.Strip }, { content ->
            adding = false
            val made = newSection(newSectionId(), content)
            calls.layout.onSections(sections.withNew(made))
            if (content != SectionContent.Strip) changing = made.id
        }) { adding = false }
    }
}

// Asks for more of the last endless grid as the end of the page comes near.
@Composable
private fun EndlessMore(list: LazyListState, slices: List<Slice>, calls: DiscoverCalls) {
    val key = slices.lastOrNull { it.section.style == SectionStyle.Grid && it.count == null }?.key
    val latest by rememberUpdatedState(key)
    LaunchedEffect(list) {
        // The count is part of what is watched, so a page that is still near its end after more came asks again.
        snapshotFlow {
            val info = list.layoutInfo
            val near = (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - MoreWithin
            near to info.totalItemsCount
        }.distinctUntilChanged().collect { (near, _) -> if (near) latest?.let(calls.onMore) }
    }
}


private fun open(calls: DiscoverCalls): (Shown) -> Unit = { shown ->
    when (shown) {
        is Pick -> calls.onOpenEntry(shown.source, shown.entry)
        is Held -> calls.onOpenSaved(shown.title.id)
    }
}
