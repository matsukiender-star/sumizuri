package com.sumizuri.app.feature.browse.discover

import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.sumizuri.app.feature.browse.manage.onRightClick
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.browse_open_source
import com.sumizuri.app.shared.resources.discover_hide
import com.sumizuri.app.shared.resources.discover_hide_suggestion
import com.sumizuri.app.shared.resources.discover_hide_suggestion_message
import com.sumizuri.app.shared.resources.title_add
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.ui.kit.dialog.ConfirmDialog
import com.sumizuri.app.ui.kit.menu.AppMenu
import com.sumizuri.app.ui.kit.menu.AppMenuItem
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.language.stringResource

// Hiding a suggestion of Browse: a long press or the right button on a title of a source opens its menu, which asks to hide it. It stays out of every list, and each title hidden from a source counts against that source when All picks the sources it mixes.

// Suki: what the menu of a suggestion does, given by the page to every list of it: add it to the library, open its source, or ask to hide it.
internal class SuggestionActions(
    val onAdd: (Pick) -> Unit,
    val onOpenSource: (InstalledSource) -> Unit,
    val onHide: (Pick) -> Unit,
)

internal val LocalSuggestionActions = compositionLocalOf<SuggestionActions?> { null }

// Whether the menu of one suggestion is open. Only a title of a source has one, not one of the library.
@Stable
internal class SuggestionMenuState(val pick: Pick) {
    var open by mutableStateOf(false)
    val show: () -> Unit = { open = true }
}

@Composable
internal fun rememberSuggestionMenu(shown: Shown): SuggestionMenuState? {
    val pick = shown as? Pick
    val state = remember(pick) { pick?.let(::SuggestionMenuState) }
    return state.takeIf { LocalSuggestionActions.current != null }
}

// The right button of a mouse does what a long press does, through the one helper every menu of the app uses.
@Composable
internal fun Modifier.menuPress(onMenu: (() -> Unit)?): Modifier = if (onMenu == null) this else onRightClick(onMenu)

// A title that opens with a tap and opens its menu with a long press or the right button.
@Composable
internal fun Modifier.suggestionClick(menu: SuggestionMenuState?, onClick: () -> Unit): Modifier =
    menuPress(menu?.show).combinedClickable(onLongClick = menu?.show, onClick = onClick)

// The menu of a suggestion, opened under the part it belongs to.
@Composable
internal fun SuggestionMenu(menu: SuggestionMenuState?) {
    val actions = LocalSuggestionActions.current
    if (menu == null || actions == null) return
    val pick = menu.pick
    fun choose(action: () -> Unit) {
        menu.open = false
        action()
    }
    AppMenu(menu.open, { menu.open = false }) {
        AppMenuItem(
            text = { Text(stringResource(Res.string.title_add)) },
            leadingIcon = { Icon(Icons.Outlined.LibraryAdd, null) },
            onClick = { choose { actions.onAdd(pick) } },
        )
        AppMenuItem(
            text = { Text(stringResource(Res.string.browse_open_source, pick.source.name)) },
            leadingIcon = { Icon(Icons.Outlined.Explore, null) },
            onClick = { choose { actions.onOpenSource(pick.source) } },
        )
        AppMenuItem(
            text = { Text(stringResource(Res.string.discover_hide_suggestion)) },
            leadingIcon = { Icon(Icons.Outlined.VisibilityOff, null) },
            onClick = { choose { actions.onHide(pick) } },
        )
    }
}

// Asks before a suggestion is hidden, saying its source moves down in All.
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

// The list without the suggestions hidden one by one.
internal fun FeedPage.withoutHidden(hidden: Set<String>): FeedPage =
    if (hidden.isEmpty()) this else copy(picks = picks.filter { it.key !in hidden })

// The sources All mixes: the pinned ones first, then the ones with the most titles in the library, each hidden suggestion of a source a point against it. Ties keep the order of the strip.
internal fun mixOf(
    strip: List<InstalledSource>,
    pinned: Set<String>,
    held: Map<String, Int>,
    hidden: Set<String>,
    count: Int,
): List<InstalledSource> {
    val against = hidden.groupingBy { it.substringBefore('|') }.eachCount()
    return strip
        .sortedWith(
            compareByDescending<InstalledSource> { it.id in pinned }
                .thenByDescending { (held[it.id] ?: 0) - (against[it.id] ?: 0) },
        ).take(count)
}
