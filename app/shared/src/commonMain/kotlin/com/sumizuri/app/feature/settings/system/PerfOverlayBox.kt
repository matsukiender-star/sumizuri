package com.sumizuri.app.feature.settings.system

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.LocalPlatformContext
import com.sumizuri.app.core.perf.PerfOverlay
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.data.settings.SettingKey
import kotlinx.coroutines.launch

// Suki: the performance box over the app, while the person asked for it, with what the settings say about it.
@Composable
internal fun PerfOverlayBox(container: AppContainer) {
    val settings = container.settings
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val shown by remember(container) { settings.flag(SettingKey.PerfOverlay, false) }.collectAsStateWithLifecycle(false)
    val level by remember(container) { settings.text(SettingKey.PerfOverlayLevel) }.collectAsStateWithLifecycle(null)
    val at by remember(container) { settings.text(SettingKey.PerfOverlayAt) }.collectAsStateWithLifecycle(null)
    val lines = remember(container, context, level) { if (level == "advanced") perfDetails(container, context) else null }
    if (!shown) return
    // The box stays where it was dragged to, and starts in a corner that suits the screen.
    val place = at
        ?.split(",")
        ?.mapNotNull { it.toFloatOrNull() }
        ?.takeIf { it.size == 2 }
        ?.let { Offset(it[0], it[1]) }
    PerfOverlay(
        lines,
        place,
        { moved -> scope.launch { settings.setText(SettingKey.PerfOverlayAt, "${moved.x},${moved.y}") } },
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp),
    )
}
