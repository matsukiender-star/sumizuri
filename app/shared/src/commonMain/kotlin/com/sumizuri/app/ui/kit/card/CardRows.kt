package com.sumizuri.app.ui.kit.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.sumizuri.app.ui.kit.glass.glassLight
import com.sumizuri.app.ui.kit.glass.glassOn

// Where a row stands among the rows of one card: its place and how many there are.
class CardPlace(val index: Int, val count: Int) {
    val first: Boolean get() = index == 0
    val last: Boolean get() = index == count - 1
}

// The gap between the rows of a group and the small corners they have toward each other.
internal val CardRowGap = 2.dp
private val InnerCorner = CornerSize(4.dp)

// The shape of a row in a group of many: round at the top for the first, at the bottom for the last, and nearly square toward its neighbors. With glass on the group is one pane, so its rows meet with no corners.
@Composable
fun cardRowShape(place: CardPlace): Shape {
    val card = CardShape
    val inner = if (glassOn) CornerSize(0) else InnerCorner
    return card.copy(
        topStart = if (place.first) card.topStart else inner,
        topEnd = if (place.first) card.topEnd else inner,
        bottomStart = if (place.last) card.bottomStart else inner,
        bottomEnd = if (place.last) card.bottomEnd else inner,
    )
}

// Draws a row as its part of a group that holds a long list, as the sections of the settings look: a plate of its own close to the next. A list too long to put in one group, such as the chapters of a title, keeps its rows lazy this way. A tint, such as for a picked row, is laid over the plate.
@Composable
fun Modifier.cardRow(place: CardPlace, tint: Color? = null): Modifier {
    val shape = cardRowShape(place)
    val fill = plateFill()
    val over = tint ?: Color.Transparent
    if (!glassOn) {
        val gap = if (place.first) 0.dp else CardRowGap
        return padding(top = gap).clip(shape).background(fill).background(over)
    }
    // The light of glass is even over the rows, so the rows together still look like one pane.
    val light = glassLight().let { it.copy(alpha = it.alpha * 0.6f) }
    val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    return clip(shape).background(fill).background(light).background(over).drawBehind {
        if (!place.first) {
            val inset = 14.dp.toPx()
            drawLine(divider, Offset(inset, 0f), Offset(size.width - inset, 0f), strokeWidth = 1.dp.toPx())
        }
    }
}
