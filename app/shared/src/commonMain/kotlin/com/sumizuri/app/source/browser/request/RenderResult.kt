package com.sumizuri.app.source.browser.request

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class RenderResult(
    val html: String,
    val url: String,
    val resources: List<String> = emptyList(),
    val result: String? = null,
    // True when what was waited for never showed up. The page is still returned so the reason can be seen.
    val timedOut: Boolean = false,
)

val DefaultRenderTimeout: Duration = 20.seconds

val MaxRenderTimeout: Duration = 85.seconds
