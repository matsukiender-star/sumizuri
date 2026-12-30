package com.sumizuri.app.source.host.net

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Dispatcher

internal actual fun siteEngine(): HttpClientEngine = OkHttp.create {
    config {
        dispatcher(
            Dispatcher().apply {
                maxRequests = MostAtOnce * 4
                maxRequestsPerHost = MostAtOnce
            },
        )
    }
}
