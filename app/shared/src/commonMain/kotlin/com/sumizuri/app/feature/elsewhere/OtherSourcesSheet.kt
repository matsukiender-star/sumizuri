package com.sumizuri.app.feature.elsewhere

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.elsewhere.OtherEntry
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.elsewhere_first
import com.sumizuri.app.shared.resources.elsewhere_pick
import com.sumizuri.app.shared.resources.elsewhere_remove
import com.sumizuri.app.shared.resources.elsewhere_sheet_none
import com.sumizuri.app.shared.resources.elsewhere_sheet_text
import com.sumizuri.app.shared.resources.elsewhere_sources
import com.sumizuri.app.ui.kit.card.AppListRow
import com.sumizuri.app.ui.kit.page.AppSheet
import com.sumizuri.app.ui.kit.text.NoteText
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch

// The sources a title is read from when its own gives nothing, in the order they are asked. A tap puts one first, and another can be looked for.
@Composable
fun OtherSourcesSheet(titleId: Long, onFind: () -> Unit, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val kept by remember(titleId) { container.others.kept(titleId) }.collectAsStateWithLifecycle(emptyList())
    val installed by remember(container) { container.sources.installed }.collectAsStateWithLifecycle(emptyList())
    AppSheet(onDismiss, spacing = 8.dp, title = stringResource(Res.string.elsewhere_sources)) {
        NoteText(stringResource(Res.string.elsewhere_sheet_text), Modifier.padding(bottom = 4.dp))
        if (kept.isEmpty()) NoteText(stringResource(Res.string.elsewhere_sheet_none))
        kept.forEachIndexed { index, entry ->
            AppListRow(
                title = installed.firstOrNull { it.id == entry.source }?.name ?: entry.source,
                subtitle = if (index == 0) stringResource(Res.string.elsewhere_first, entry.name) else entry.name,
                leading = { Icon(Icons.Outlined.CloudDone, null) },
                trailing = {
                    IconButton({ scope.launch { container.others.drop(titleId, entry.source) } }) {
                        Icon(Icons.Outlined.Close, stringResource(Res.string.elsewhere_remove))
                    }
                },
                onClick = { scope.launch { container.others.keep(titleId, first(entry)) } },
            )
        }
        AppListRow(
            title = stringResource(Res.string.elsewhere_pick),
            leading = { Icon(Icons.Outlined.Search, null) },
            onClick = {
                onDismiss()
                onFind()
            },
        )
    }
}

private fun first(entry: OtherEntry) = entry.copy(picked = true)
