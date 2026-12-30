package com.sumizuri.app.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import coil3.compose.LocalPlatformContext
import com.sumizuri.app.data.model.reader.ReaderMode
import com.sumizuri.app.data.model.reader.ReaderSettings
import com.sumizuri.app.data.model.reader.ReaderWidth
import com.sumizuri.app.ui.kit.image.PageSnapshots
import com.sumizuri.app.ui.kit.image.pageFilterOf
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

// Suki: parts of the reader kept apart from its screen, so that one stays short.

// How long a page must stay on the screen before its picture is kept as the place to go on from.
private const val SnapshotAfterMs = 1500L

// A small picture of the page the person rests on is kept for the cards that ask them to go on, unless they read without leaving a trace.
@Composable
internal fun KeepRestingPage(state: ReaderState, restingOn: String?) {
    val context = LocalPlatformContext.current
    LaunchedEffect(restingOn, state.titleId) {
        val url = restingOn ?: return@LaunchedEffect
        if (state.titleId == 0L || state.settings.incognito) return@LaunchedEffect
        delay(SnapshotAfterMs.milliseconds)
        PageSnapshots.save(context, state.titleId, url, state.imageHeaders)
    }
}

// The colors the pages are drawn with.
@Composable
internal fun rememberPageFilter(settings: ReaderSettings, pdfDark: Boolean) =
    remember(settings.grayscale, settings.invertColors, settings.sepia, settings.contrast, pdfDark) {
        pageFilterOf(settings.grayscale, settings.invertColors, settings.sepia, settings.contrast, pdfDark)
    }

// What the wheel with the control key does to the column of the long scroll in a window this wide: a step wider or narrower, or false once there is none left. Null where it only zooms.
internal fun wheelWidening(state: ReaderState, window: Int, onSettings: (ReaderSettings) -> Unit): ((Boolean) -> Boolean)? {
    val settings = state.settings
    if (state.mode != ReaderMode.Continuous || !settings.wheelWidens) return null
    return { grow ->
        val next = ReaderWidth.nextStripWidth(settings.width.widest(settings.customWidth) ?: window, grow, window)
        next?.let { onSettings(settings.copy(width = ReaderWidth.Custom, customWidth = it)) }
        next != null
    }
}
