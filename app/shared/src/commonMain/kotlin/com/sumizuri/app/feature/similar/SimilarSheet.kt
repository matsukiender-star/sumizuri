package com.sumizuri.app.feature.similar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.anilist.SimilarTitle
import com.sumizuri.app.data.anilist.quietLookup
import com.sumizuri.app.data.lists.ListTitle
import com.sumizuri.app.data.model.Status
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.feature.lists.LibraryMatch
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.similar_hint
import com.sumizuri.app.shared.resources.similar_in_library
import com.sumizuri.app.shared.resources.similar_liked
import com.sumizuri.app.shared.resources.similar_none
import com.sumizuri.app.shared.resources.similar_same_story
import com.sumizuri.app.shared.resources.similar_title
import com.sumizuri.app.source.model.AgeLimit
import com.sumizuri.app.ui.kit.cover.CoverTile
import com.sumizuri.app.ui.kit.page.AppSheet
import com.sumizuri.app.ui.kit.page.LoadStatus
import com.sumizuri.app.ui.kit.scroll.mouseDragScroll
import com.sumizuri.app.ui.kit.text.NoteText
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Cell = 112.dp

// One title of the sheet, with the one of the library it is when there is one.
private class Similar(val title: SimilarTitle, val saved: Title?)

// The titles that go with one: those of the same story, and those the people who liked it like. One in the library opens, and any other is looked for on the sources.
@Composable
fun SimilarSheet(title: Title, onOpen: (Long) -> Unit, onSearch: (String, Int) -> Unit, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val found by produceState<List<Similar>?>(null, title.id, title.name) { value = similarOf(container, title) }
    val all = found
    AppSheet(onDismiss, spacing = 14.dp, title = stringResource(Res.string.similar_title)) {
        NoteText(stringResource(Res.string.similar_hint))
        if (all == null) LoadStatus(true, null, {})
        if (all?.isEmpty() == true) NoteText(stringResource(Res.string.similar_none))
        val open = { one: Similar ->
            onDismiss()
            if (one.saved != null) onOpen(one.saved.id) else onSearch(one.title.name, one.title.kind.code)
        }
        val (same, liked) = all.orEmpty().partition { it.title.relation != null }
        if (same.isNotEmpty()) SimilarRow(stringResource(Res.string.similar_same_story), same, open)
        if (liked.isNotEmpty()) SimilarRow(stringResource(Res.string.similar_liked), liked, open)
    }
}

@Composable
private fun SimilarRow(heading: String, titles: List<Similar>, onOpen: (Similar) -> Unit) {
    val list = rememberLazyListState()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(heading, style = MaterialTheme.typography.titleSmall)
        LazyRow(
            Modifier.fillMaxWidth().mouseDragScroll(list, horizontal = true),
            state = list,
            contentPadding = PaddingValues(0.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(titles, key = { it.title.id }) { one ->
                Column(Modifier.width(Cell)) {
                    val shown = remember(one) { one.saved ?: one.title.asTitle() }
                    CoverTile(shown, { onOpen(one) }, saved = one.saved != null, showUnread = false)
                    Text(
                        factsOf(one),
                        Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// What stands under a title: that it is in the library, or its kind and year.
@Composable
private fun factsOf(one: Similar): String = if (one.saved != null) {
    stringResource(Res.string.similar_in_library)
} else {
    listOfNotNull(stringResource(one.title.kind.label), one.title.year?.toString()).joinToString(", ")
}

// A title made only to paint its cover and its name.
private fun SimilarTitle.asTitle() = Title(-id, name, kind, cover, 0, Status.Unknown, "", inLibrary = false)

private suspend fun similarOf(container: AppContainer, title: Title): List<Similar> {
    val links = container.database.trackerLinks().ofTitles(listOf(title.id))
    val found = quietLookup("titles like this") {
        val entry = container.aniList.linked(links)
            ?: container.aniList.find(listOf(title.name) + title.altNames.map { it.name }, title.kind)
        entry?.let { container.aniList.similarTo(it.id) }
    }
    val adultHidden = AgeLimit.hides(18)
    val shown = found.orEmpty().filter { !(it.adult && adultHidden) }
    if (shown.isEmpty()) return emptyList()
    val library = container.library.library.first()
    return withContext(Dispatchers.Default) {
        val byKey = LibraryMatch().byKey(library)
        shown.map { one -> Similar(one, one.names.firstNotNullOfOrNull { byKey[ListTitle(it, one.kind).key] }) }
    }
}
