package com.sumizuri.app.feature.library.shelves

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.EmojiSymbols
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sumizuri.app.navigation.bar.NavGlyph
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.shelves_icon
import com.sumizuri.app.shared.resources.shelves_icon_none
import com.sumizuri.app.ui.kit.setting.SettingName
import com.sumizuri.app.ui.language.stringResource

// The icon the tab of a shelf carries, out of the same ones the tabs of the app can have, or none.
@Composable
internal fun ShelfIconPicker(icon: NavGlyph?, onPick: (NavGlyph?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingName(stringResource(Res.string.shelves_icon), null, Icons.Outlined.EmojiSymbols, Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Glyph(Icons.Outlined.Block, stringResource(Res.string.shelves_icon_none), icon == null) { onPick(null) }
            for (glyph in NavGlyph.entries) {
                val picked = glyph == icon
                Glyph(if (picked) glyph.filled else glyph.outlined, glyph.name, picked) { onPick(glyph) }
            }
        }
    }
}

@Composable
private fun Glyph(image: ImageVector, name: String, picked: Boolean, onPick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(40.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (picked) colors.primary else colors.surfaceContainerHighest)
            .selectable(picked, role = Role.RadioButton, onClick = onPick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(image, name, Modifier.size(20.dp), tint = if (picked) colors.onPrimary else colors.onSurfaceVariant)
    }
}
