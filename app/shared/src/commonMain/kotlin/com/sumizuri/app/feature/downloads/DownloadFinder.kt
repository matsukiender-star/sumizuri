package com.sumizuri.app.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.db.download.DownloadRow
import com.sumizuri.app.data.download.QueueOrder
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.all
import com.sumizuri.app.shared.resources.download_find
import com.sumizuri.app.ui.kit.chips.ChipRow
import com.sumizuri.app.ui.kit.chips.SoftChip
import com.sumizuri.app.ui.kit.input.AppSearchBar
import com.sumizuri.app.ui.language.stringResource

// How long the typing pauses before the downloads are looked through.
private const val TypingMs = 200L

// Looks through the downloads by words and by kind. The kinds only show when there is more than one.
@Composable
internal fun DownloadFinder(
    words: String,
    onWords: (String) -> Unit,
    kinds: List<Kind>,
    kind: Kind?,
    onKind: (Kind?) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppSearchBar(words, onWords, stringResource(Res.string.download_find), pauseMs = TypingMs)
        if (kinds.size > 1 || kind != null) {
            ChipRow {
                SoftChip(kind == null, { onKind(null) }, { Text(stringResource(Res.string.all)) })
                for (each in kinds) SoftChip(kind == each, { onKind(each) }, { Text(stringResource(each.label)) })
            }
        }
    }
}

// Whether every word typed is in the name of the title or the chapter.
internal fun DownloadRow.holds(words: String): Boolean {
    val name = titleName + " " + chapterName.orEmpty()
    return words.split(' ').all { name.contains(it, ignoreCase = true) }
}

// The waiting chapters as the queue takes them: those put ahead first, and the rest in the order chosen.
internal fun List<DownloadRow>.inQueueOrder(order: QueueOrder): List<DownloadRow> {
    val (ahead, rest) = partition { it.download.queuedAt <= 0 }
    return ahead + when (order) {
        QueueOrder.Asked -> rest
        QueueOrder.Latest -> rest.sortedByDescending { it.download.queuedAt }
        QueueOrder.Lowest -> rest.sortedBy { it.number }
    }
}
