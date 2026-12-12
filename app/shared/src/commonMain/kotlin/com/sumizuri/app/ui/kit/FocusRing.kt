package com.sumizuri.app.ui.kit

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// Suki: the ring a keyboard or a remote leaves on the part it stands on, the same 2 dp of accent the navigation tabs already draw. The ring is always there and only takes its color on focus, so nothing moves when the focus arrives.
@Composable
fun Modifier.focusRing(focused: Boolean, shape: Shape = CircleShape): Modifier = border(
    2.dp,
    if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
    shape,
)
