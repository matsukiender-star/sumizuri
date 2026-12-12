package com.sumizuri.app.feature.trackers

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer

// Suki: small round logos of the trackers a title is on, over a corner of its cover, so the library shows at a glance what is already kept on MyAnimeList, AniList and the rest.
@Composable
internal fun TrackerMarks(titleId: Long, modifier: Modifier = Modifier) {
    val sync = LocalAppContainer.current.trackerSync
    val linked by remember(sync) { sync.linkedByTitle }.collectAsStateWithLifecycle(emptyMap())
    val trackers = linked[titleId].orEmpty()
    if (trackers.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (tracker in trackers) {
            Box(Modifier.clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)) {
                TrackerLogo(tracker, MarkSize)
            }
        }
    }
}

private val MarkSize = 18.dp
