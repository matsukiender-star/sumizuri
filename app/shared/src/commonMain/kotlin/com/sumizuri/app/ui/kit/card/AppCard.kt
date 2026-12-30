package com.sumizuri.app.ui.kit.card

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sumizuri.app.ui.kit.glass.glassPane
import com.sumizuri.app.ui.motion.feedbackScale

// The corners of every card, the ones the theme gives cards.
val CardShape: CornerBasedShape
    @Composable get() = MaterialTheme.shapes.medium

// How long a card takes to brighten under the mouse, quick enough to follow a pointer moving down a list.
private const val HoverMs = 120

// Whether the page is dark, where cards and the ink behind them are drawn a little differently.
@Composable
internal fun darkPage(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

// A card, the base of every list row, in the look of the settings: a light plain wash with no border. One that can be tapped brightens under the mouse and gives under a press. It never grows or rises under the mouse, which would cover the cards beside it and blur its words.
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    // A long press, which only a card that can be tapped has.
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (onClick == null) {
        Surface(
            modifier.background(plateFill(), CardShape).glassPane(CardShape),
            CardShape,
            Color.Transparent,
        ) {
            Column(content = content)
        }
    } else {
        val source = remember { MutableInteractionSource() }
        val hovered by source.collectIsHoveredAsState()
        val fill by animateColorAsState(plateFill(lit = hovered), tween(HoverMs), label = "fill")
        if (onLongClick != null) {
            Surface(
                modifier
                    .feedbackScale(source, hover = false)
                    .background(fill, CardShape)
                    .glassPane(CardShape)
                    .clip(CardShape)
                    .combinedClickable(
                        interactionSource = source,
                        indication = LocalIndication.current,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    ),
                shape = CardShape,
                color = Color.Transparent,
            ) {
                Column(content = content)
            }
            return
        }
        Surface(
            onClick,
            modifier.feedbackScale(source, hover = false).background(fill, CardShape).glassPane(CardShape),
            shape = CardShape,
            color = Color.Transparent,
            interactionSource = source,
        ) {
            Column(content = content)
        }
    }
}
