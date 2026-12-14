package com.sumizuri.app.ui.kit.page

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.sumizuri.app.ui.kit.focusRing

// An action of a page bar: its name shows when the pointer rests on it, and on a wide window a short name can sit beside the icon, so nobody has to guess what an icon means. A keyboard standing on it rings it in the accent, and it is never smaller than 40 dp to press. One that is on, such as hiding the titles for adults, is lit and says so.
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
    // Lit while the thing it switches is on.
    selected: Boolean = false,
    // Read as a switch, for the ones that turn a setting on and off.
    toggle: Boolean = false,
) {
    val density = LocalDensity.current
    val wide = with(density) {
        LocalWindowInfo.current.containerSize.width
            .toDp()
    } >= WideBarWindow
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val ringed = modifier
        .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
        .focusRing(focused)
        .then(if (toggle) Modifier.semantics { toggleableState = ToggleableState(selected) } else Modifier)
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        { PlainTooltip { Text(label) } },
        rememberTooltipState(),
    ) {
        if (wide && shortLabel != null) {
            TextButton(
                onClick,
                ringed,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = if (selected) colors.primaryContainer else Color.Transparent,
                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                ),
                interactionSource = source,
            ) {
                // The name beside the icon is read already, so the icon only adds the full label when the short one differs.
                val iconLabel = label.takeIf { it != shortLabel }
                Row {
                    if (badge != null) {
                        BadgedBox(badge = { badge() }) { Icon(icon, iconLabel, Modifier.size(20.dp)) }
                    } else {
                        Icon(icon, iconLabel, Modifier.size(20.dp))
                    }
                    Text(
                        shortLabel,
                        Modifier.padding(start = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        } else {
            IconButton(
                onClick,
                ringed,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (selected) colors.primaryContainer else Color.Transparent,
                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                ),
                interactionSource = source,
            ) {
                if (badge != null) {
                    BadgedBox(badge = { badge() }) { Icon(icon, label) }
                } else {
                    Icon(icon, label)
                }
            }
        }
    }
}

// From this width the bar has room for a name beside an icon, next to the wide side panel.
private val WideBarWindow = 1100.dp
