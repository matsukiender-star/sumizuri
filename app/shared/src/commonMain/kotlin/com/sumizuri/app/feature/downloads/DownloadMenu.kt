package com.sumizuri.app.feature.downloads

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_clear_failed
import com.sumizuri.app.shared.resources.download_clear_queue
import com.sumizuri.app.shared.resources.download_retry_all
import com.sumizuri.app.shared.resources.download_sort_latest
import com.sumizuri.app.shared.resources.download_sort_name
import com.sumizuri.app.shared.resources.download_sort_size
import com.sumizuri.app.shared.resources.more
import com.sumizuri.app.ui.kit.menu.AppMenu
import com.sumizuri.app.ui.kit.menu.AppMenuItem
import com.sumizuri.app.ui.language.stringResource
import org.jetbrains.compose.resources.StringResource

// The orders the saved titles can stand in.
internal enum class SavedSort(val label: StringResource, val icon: ImageVector) {
    Name(Res.string.download_sort_name, Icons.Outlined.SortByAlpha),
    Size(Res.string.download_sort_size, Icons.Outlined.DataUsage),
    Latest(Res.string.download_sort_latest, Icons.Outlined.Schedule),
}

internal fun List<DownloadGroup>.sortedFor(sort: SavedSort): List<DownloadGroup> = when (sort) {
    SavedSort.Name -> this
    SavedSort.Size -> sortedByDescending { it.bytes }
    SavedSort.Latest -> sortedByDescending { group -> group.rows.maxOf { it.download.queuedAt } }
}

// What can be done with the whole queue at once: asking again for all that failed, and clearing what failed or waits. The order of the saved titles is here too.
@Composable
internal fun QueueMenu(
    sort: SavedSort,
    onSort: (SavedSort) -> Unit,
    onRetry: (() -> Unit)?,
    onClearFailed: (() -> Unit)?,
    onClearQueue: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton({ menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(Res.string.more)) }
        AppMenu(menu, { menu = false }) {
            for (choice in SavedSort.entries) {
                AppMenuItem(stringResource(choice.label), choice.icon, {
                    menu = false
                    onSort(choice)
                }, chosen = choice == sort)
            }
            if (onRetry != null) {
                AppMenuItem(stringResource(Res.string.download_retry_all), Icons.Outlined.Refresh, {
                    menu = false
                    onRetry()
                })
            }
            if (onClearFailed != null) {
                AppMenuItem(stringResource(Res.string.download_clear_failed), Icons.Outlined.DeleteOutline, {
                    menu = false
                    onClearFailed()
                })
            }
            if (onClearQueue != null) {
                AppMenuItem(stringResource(Res.string.download_clear_queue), Icons.Outlined.DeleteSweep, {
                    menu = false
                    onClearQueue()
                }, danger = true)
            }
        }
    }
}
