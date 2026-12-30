package com.sumizuri.app.source.browser.request

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class RenderRequest(
    val url: String,
    val waitFor: String? = null,
    val waitForResource: String? = null,
    val capture: String? = null,
    val script: String? = null,
    // Runs before the page's own scripts and answers through the same result as script.
    val early: String? = null,
    val userAgent: String? = null,
    // Markup shown at the address instead of what the site would send.
    val html: String? = null,
    val timeout: Duration = DefaultRenderTimeout,
    val settle: Duration = 300.milliseconds,
)
