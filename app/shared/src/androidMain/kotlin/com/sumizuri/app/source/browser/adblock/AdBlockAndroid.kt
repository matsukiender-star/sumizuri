package com.sumizuri.app.source.browser.adblock

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

// Suki: an empty answer for a request the ad blocker stops, or null to let it through.
fun blockedAd(request: WebResourceRequest, page: String?): WebResourceResponse? {
    val url = request.url.toString()
    val type = AdBlock.typeOf(url, request.requestHeaders["Accept"], request.isForMainFrame)
    if (!AdBlock.blocks(url, page ?: url, type)) return null
    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
}
