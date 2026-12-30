package com.sumizuri.app.feature.browse.repo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.jars_off_title
import com.sumizuri.app.shared.resources.jars_turn_on
import com.sumizuri.app.ui.kit.art.InkButton
import com.sumizuri.app.ui.language.stringResource
import org.jetbrains.compose.resources.StringResource

// Says that extensions made for Mihon are off and why that matters here, with the button that turns them on.
@Composable
internal fun JarsOffNote(text: StringResource, onTurnOn: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.jars_off_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InkButton(onTurnOn) { Text(stringResource(Res.string.jars_turn_on)) }
    }
}
