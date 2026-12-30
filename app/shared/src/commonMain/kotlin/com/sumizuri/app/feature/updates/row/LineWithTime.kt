package com.sumizuri.app.feature.updates.row

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.sumizuri.app.ui.text.agoText

// What is new in one line with how long ago after it. A narrow row cuts the text and never the time.
@Composable
internal fun LineWithTime(text: String, at: Long) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "  ·  " + agoText(at),
            style = MaterialTheme.typography.labelMedium,
            color = colors.outline,
            maxLines = 1,
        )
    }
}
