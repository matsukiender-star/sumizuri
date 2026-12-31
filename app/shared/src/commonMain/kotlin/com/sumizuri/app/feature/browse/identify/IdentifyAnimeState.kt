package com.sumizuri.app.feature.browse.identify

import com.sumizuri.app.data.identify.TraceMoeError
import com.sumizuri.app.data.identify.TraceMoeMatch

// Wraps picked bytes with an id so Compose keys and remembers compare cheaply.
class PickedScreenshot(val id: Long, val bytes: ByteArray)

data class IdentifyAnimeState(
    val picked: PickedScreenshot? = null,
    val searching: Boolean = false,
    val matches: List<TraceMoeMatch> = emptyList(),
    val empty: Boolean = false,
    val error: TraceMoeError? = null,
    val errorDetail: String? = null,
    val clipboardEmpty: Boolean = false,
)
