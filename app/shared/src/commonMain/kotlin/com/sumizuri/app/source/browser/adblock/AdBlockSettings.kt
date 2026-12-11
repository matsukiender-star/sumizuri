package com.sumizuri.app.source.browser.adblock

import kotlin.concurrent.Volatile

// Suki: what the ad blocker of the browsers the person sees needs to know from the app: whether it is on, and the folder it keeps its lists in. The blocker itself lives with the Android and computer code.
object AdBlockSettings {
    const val Key = "suki.blockAds"

    @Volatile var on: Boolean = true

    @Volatile var folder: String? = null
}
