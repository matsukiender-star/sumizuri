package com.sumizuri.app.feature.browse

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.browse_look
import com.sumizuri.app.ui.kit.setting.SettingHint
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.settingIconOf
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.motion.feedbackScale

// What Browse opens on, picked from a small drawing of each page, since the names alone do not tell them apart.
@Composable
internal fun BrowseLookPicker(selected: BrowseLook, onSelect: (BrowseLook) -> Unit) {
    Column(
        Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            settingIconOf(Res.string.browse_look)?.let { SettingIcon(it) }
            Text(stringResource(Res.string.browse_look), style = MaterialTheme.typography.bodyLarge)
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (look in BrowseLook.entries) {
                LookCard(look, look == selected, Modifier.weight(1f)) { onSelect(look) }
            }
        }
    }
}

// The drawing of a look with its name and a line under it. The one in use has a border of the accent and a tick, as the cards of the themes have.
@Composable
private fun LookCard(look: BrowseLook, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val edge by animateColorAsState(if (on) colors.primary else colors.outlineVariant, label = "edge")
    Column(
        modifier.feedbackScale(source).selectable(on, source, null, role = Role.RadioButton, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(shape)
                .background(colors.surface)
                .border(if (on) 2.dp else 1.dp, edge, shape),
        ) {
            Canvas(Modifier.fillMaxSize().padding(start = 12.dp, top = 12.dp)) {
                when (look) {
                    BrowseLook.Discovery -> drawDiscovery(colors)
                    BrowseLook.Sources -> drawSources(colors)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(look.label),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) colors.primary else colors.onSurface,
                )
                Icon(
                    Icons.Filled.CheckCircle,
                    null,
                    Modifier.size(18.dp).alpha(if (on) 1f else 0f),
                    tint = colors.primary,
                )
            }
            SettingHint(stringResource(look.hint))
        }
    }
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, width: Float, height: Float, round: Float = height / 2) =
    drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(round))

// Two rows of covers under their names, running out of the page as the real ones do.
private fun DrawScope.drawDiscovery(colors: ColorScheme) {
    val cover = Size(40.dp.toPx(), 56.dp.toPx())
    val gap = 7.dp.toPx()
    val inks = listOf(colors.primary, colors.tertiary, colors.secondary)
    for (row in 0..1) {
        val top = row * 86.dp.toPx()
        bar(colors.onSurface.copy(alpha = 0.7f), 0f, top, (if (row == 0) 46 else 34).dp.toPx(), 6.dp.toPx())
        var x = 0f
        var index = row
        while (x < size.width) {
            val ink = inks[index % inks.size]
            val at = Offset(x, top + 14.dp.toPx())
            val wash = Brush.verticalGradient(
                listOf(ink.copy(alpha = 0.75f), ink.copy(alpha = 0.3f)),
                at.y,
                at.y + cover.height,
            )
            drawRoundRect(wash, at, cover, CornerRadius(5.dp.toPx()))
            x += cover.width + gap
            index++
        }
    }
}

// The sources one under another, each with its icon, its name and the site under it.
private fun DrawScope.drawSources(colors: ColorScheme) {
    val inks = listOf(colors.primary, colors.secondary, colors.tertiary)
    val icon = 20.dp.toPx()
    val right = size.width - 12.dp.toPx()
    bar(colors.onSurface.copy(alpha = 0.7f), 0f, 0f, 38.dp.toPx(), 6.dp.toPx())
    for (row in 0..3) {
        val top = 14.dp.toPx() + row * 29.dp.toPx()
        bar(colors.onSurface.copy(alpha = 0.07f), 0f, top, right, 26.dp.toPx(), 6.dp.toPx())
        bar(inks[row % inks.size].copy(alpha = 0.75f), 3.dp.toPx(), top + 3.dp.toPx(), icon, icon, 5.dp.toPx())
        val name = right * (if (row % 2 == 0) 0.42f else 0.3f)
        bar(colors.onSurface.copy(alpha = 0.6f), 30.dp.toPx(), top + 7.dp.toPx(), name, 5.dp.toPx())
        bar(colors.onSurface.copy(alpha = 0.25f), 30.dp.toPx(), top + 15.dp.toPx(), right * 0.24f, 4.dp.toPx())
    }
}
