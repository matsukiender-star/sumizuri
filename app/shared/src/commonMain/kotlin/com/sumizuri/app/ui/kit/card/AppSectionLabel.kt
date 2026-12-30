package com.sumizuri.app.ui.kit.card

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumizuri.app.ui.language.stringResource
import org.jetbrains.compose.resources.StringResource

// The heading of a group of rows, quiet and in its own case, as the settings name theirs.
@Composable
fun AppSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// The same for a heading that is a resource.
@Composable
fun AppSectionLabel(text: StringResource, modifier: Modifier = Modifier) =
    AppSectionLabel(stringResource(text), modifier)
