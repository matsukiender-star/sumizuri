package com.sumizuri.app.ui.kit.page

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

// An action of a page bar: its name shows when the pointer rests on it, and on a wide window a short name can sit beside the icon, so nobody has to guess what an icon means.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBarButton(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    // A short name to show beside the icon on a wide window, when the full label is too long for the bar.
    shortLabel: String? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    val density = LocalDensity.current
    val wide = with(density) { LocalWindowInfo.current.containerSize.width.toDp() } >= WideBarWindow
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        { PlainTooltip { Text(label) } },
        rememberTooltipState(),
    ) {
        if (wide && shortLabel != null) {
            TextButton(onClick, modifier) {
                Row {
                    Icon(icon, label, Modifier.size(20.dp))
                    Text(
                        shortLabel,
                        Modifier.padding(start = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            IconButton(onClick, modifier) {
                if (badge != null) {
                    androidx.compose.material3.BadgedBox(badge = { badge() }) { Icon(icon, label) }
                } else {
                    Icon(icon, label)
                }
            }
        }
    }
}

// From this width the bar has room for a name beside an icon.
private val WideBarWindow = 900.dp
