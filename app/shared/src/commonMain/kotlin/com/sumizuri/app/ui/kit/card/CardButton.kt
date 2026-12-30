package com.sumizuri.app.ui.kit.card

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sumizuri.app.ui.kit.focusRing
import com.sumizuri.app.ui.kit.glass.glassOn
import com.sumizuri.app.ui.kit.glass.glassPane
import com.sumizuri.app.ui.motion.AppMotion
import com.sumizuri.app.ui.motion.feedbackScale
import com.sumizuri.app.ui.motion.motionMs

// The space between soft cards in a list, so each stands on its own like the tracker rows.
val SoftGap = 6.dp

// A wash of the accent, for the parts that are used or picked: text fields, chips, tracks and the card that stands out, such as the next chapter.
@Composable
fun softFill(lit: Boolean = false, strong: Boolean = false): Color = MaterialTheme.colorScheme.primary.copy(
    alpha = when {
        strong -> 0.24f
        lit -> if (glassOn) 0.13f else 0.19f
        else -> if (glassOn) 0.07f else 0.13f
    },
)

// The fill of every card: a light wash without a color of its own, so a card stays as clear over the waves of the page as over its plain part, and a bit stronger under the mouse. The one that stands out has the accent.
@Composable
fun plateFill(lit: Boolean = false, strong: Boolean = false): Color {
    if (glassOn || strong) return softFill(lit, strong)
    val alpha = if (darkPage()) {
        if (lit) 0.12f else 0.075f
    } else {
        if (lit) 0.085f else 0.05f
    }
    return MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
}

// Draws a part as a card, the same on every page and in the settings, whose fill moves to a new state.
@Composable
fun Modifier.softCard(lit: Boolean = false, strong: Boolean = false, shape: CornerBasedShape = CardShape): Modifier =
    washed(plateFill(lit, strong), shape)

// Draws a part that is typed in or picked, such as a text field, in the wash of the accent.
@Composable
fun Modifier.softWash(lit: Boolean = false, shape: CornerBasedShape = MaterialTheme.shapes.small): Modifier =
    washed(softFill(lit), shape)

@Composable
private fun Modifier.washed(color: Color, shape: CornerBasedShape): Modifier {
    val fill by animateColorAsState(color, tween(motionMs(AppMotion.Fast)), label = "soft")
    return clip(shape).background(fill, shape).glassPane(shape)
}

// A soft card that is pressed like a button: lighter under the mouse and a little smaller under the finger, with an optional long press.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.softPress(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val press = remember { MutableInteractionSource() }
    val hovered by press.collectIsHoveredAsState()
    val focused by press.collectIsFocusedAsState()
    return feedbackScale(press, hover = false)
        .softCard(lit = hovered)
        .focusRing(focused, MaterialTheme.shapes.small)
        .combinedClickable(press, indication = null, onLongClick = onLongClick, onClick = onClick)
}

// A small soft card that is a button, a little lighter under the mouse. One that is on, such as a title in the library, says so with its icon and words in the accent, which the caller gives.
@Composable
fun CardButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    enabled: Boolean = true,
    shape: CornerBasedShape = CardShape,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    Surface(
        onClick,
        modifier
            .softCard(lit = hovered && enabled, strong = on && hovered, shape = shape)
            .focusRing(focused && enabled, shape),
        enabled = enabled,
        shape = shape,
        color = Color.Transparent,
        interactionSource = source,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}
