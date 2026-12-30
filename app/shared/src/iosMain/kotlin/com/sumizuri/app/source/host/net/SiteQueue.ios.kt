package com.sumizuri.app.source.host.net

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin

internal actual fun siteEngine(): HttpClientEngine = Darwin.create {
    configureSession { HTTPMaximumConnectionsPerHost = MostAtOnce.toLong() }
}
