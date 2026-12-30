package com.sumizuri.app.feature.library.shelves

import androidx.compose.runtime.Composable
import com.sumizuri.app.data.model.library.LibrarySortField
import com.sumizuri.app.data.model.library.SortRule
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.sort_ascending
import com.sumizuri.app.shared.resources.sort_by
import com.sumizuri.app.shared.resources.sort_descending
import com.sumizuri.app.shared.resources.sort_direction
import com.sumizuri.app.shared.resources.sort_then
import com.sumizuri.app.shared.resources.sort_then_direction
import com.sumizuri.app.shared.resources.sort_then_none
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingsRows
import com.sumizuri.app.ui.language.stringResource

// The rows of an order of its own: the field, its direction, a second field for ties and the direction of that one.
internal fun SettingsRows.orderRows(own: SortRule, onRule: (SortRule) -> Unit) {
    val directions = listOf(true, false)
    padded {
        ChoiceSetting(Res.string.sort_by, LibrarySortField.entries, own.sort, { stringResource(it.label) }) {
            onRule(own.copy(sort = it, then = own.then?.takeIf { next -> next != it }))
        }
    }
    padded {
        ChoiceSetting(Res.string.sort_direction, directions, own.ascending, { directionLabel(it) }) {
            onRule(own.copy(ascending = it))
        }
    }
    padded {
        ChoiceSetting(
            Res.string.sort_then,
            listOf<LibrarySortField?>(null) + LibrarySortField.entries.filter { it != own.sort },
            own.then,
            { it?.let { field -> stringResource(field.label) } ?: stringResource(Res.string.sort_then_none) },
        ) { onRule(own.copy(then = it)) }
    }
    if (own.then != null) {
        padded {
            ChoiceSetting(Res.string.sort_then_direction, directions, own.thenAscending, { directionLabel(it) }) {
                onRule(own.copy(thenAscending = it))
            }
        }
    }
}

@Composable
private fun directionLabel(ascending: Boolean): String =
    stringResource(if (ascending) Res.string.sort_ascending else Res.string.sort_descending)
