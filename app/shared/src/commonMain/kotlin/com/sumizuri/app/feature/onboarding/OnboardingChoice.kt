package com.sumizuri.app.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sumizuri.app.ui.kit.setting.SettingRow

// One answer that can be picked, as a row on the same plate as every other row of the steps. A picked one has a wash of the accent and a tick. With many it is one of several that can be on together.
@Composable
internal fun PickRow(icon: ImageVector, title: String, hint: String, on: Boolean, many: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val wash by animateColorAsState(colors.primary.copy(alpha = if (on) 0.14f else 0f), label = "wash")
    val sign by animateColorAsState(if (on) colors.primary else colors.onSurfaceVariant, label = "sign")
    val tick by animateFloatAsState(if (on) 1f else 0f, label = "tick")
    val press = if (many) {
        Modifier.toggleable(on, role = Role.Checkbox) { onClick() }
    } else {
        Modifier.selectable(on, role = Role.RadioButton, onClick = onClick)
    }
    SettingRow(
        title,
        Modifier.background(wash).then(press),
        subtitle = hint,
        subtitleLines = 3,
        leading = { Icon(icon, null, Modifier.size(22.dp), tint = sign) },
        trailing = { Icon(Icons.Rounded.Check, null, Modifier.size(22.dp).alpha(tick), tint = colors.primary) },
    )
}
