package com.sumizuri.app.feature.title.layout

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.sumizuri.app.feature.browse.manage.onRightClick
import com.sumizuri.app.feature.title.CoverMenu
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.feature.title.TitleState
import com.sumizuri.app.feature.title.info.TitleHeading
import com.sumizuri.app.ui.kit.cover.CoverArt
import com.sumizuri.app.ui.kit.cover.coverFlightTo

// How wide the small cover of the phone page is.
private val CoverWidth = 112.dp

// The top of the phone page when the cover stands small beside the name: the cover with its shadow on the left, where the cover of the library lands, and the name, the author, the facts and the source on its right. A tap on either opens the cover in full.
@Composable
// Suki: the button beside the name that looks in other sources.
internal fun PhoneBesideHeader(
    state: TitleState,
    title: Title,
    onPreview: () -> Unit,
    onOtherSources: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Suki: a right click or a long press on the cover opens its menu.
        var coverMenu by remember { mutableStateOf(false) }
        Box {
            CoverArt(
                title,
                Modifier
                    .width(CoverWidth)
                    .coverFlightTo(title.id)
                    .shadow(10.dp, MaterialTheme.shapes.small)
                    .onRightClick { coverMenu = true }
                    .combinedClickable(onLongClick = { coverMenu = true }, onClick = onPreview),
            )
            CoverMenu(title, coverMenu, { coverMenu = false })
        }
        TitleHeading(
            state,
            title,
            wide = false,
            modifier = Modifier.weight(1f),
            onClick = onPreview,
            beside = true,
            onOtherSources = onOtherSources,
        )
    }
}
