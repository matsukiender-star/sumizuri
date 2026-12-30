package com.sumizuri.app.ui.kit.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.suki_experimental_tag
import com.sumizuri.app.ui.language.stringResource

// Suki: the small card that marks a feature as still being tried out.
@Composable
fun ExperimentalTag(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(Res.string.suki_experimental_tag),
        modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(colors.tertiaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = colors.onTertiaryContainer,
        maxLines = 1,
    )
}
