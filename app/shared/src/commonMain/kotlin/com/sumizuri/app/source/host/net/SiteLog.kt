package com.sumizuri.app.source.host.net

import com.notakari.hashiri.net.Exchange
import com.notakari.hashiri.net.ExchangeKind
import com.notakari.hashiri.net.ExchangeListener
import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.core.log.withoutQuery

// Writes what the requests of one source came to in the log, never with the part of an address that may hold a key.
internal class SiteLog(private val label: String) : ExchangeListener {
    override fun onExchange(exchange: Exchange) {
        val what = "${exchange.request.method} ${exchange.request.url.withoutQuery()}"
        val note = exchange.note?.let { ", ${it.withoutQuery()}" }.orEmpty()
        when (exchange.kind) {
            ExchangeKind.Failed, ExchangeKind.Blocked -> AppLog.warn(
                label,
                "$what failed after ${exchange.millis} ms$note",
            )

            ExchangeKind.Browser -> AppLog.info(
                label,
                "$what answered ${exchange.status} in the hidden browser after ${exchange.millis} ms$note",
            )

            ExchangeKind.Cache -> Unit

            else -> AppLog.debug(
                label,
                "$what answered ${exchange.status}, ${exchange.responseBytes} bytes in ${exchange.millis} ms$note",
            )
        }
    }
}
