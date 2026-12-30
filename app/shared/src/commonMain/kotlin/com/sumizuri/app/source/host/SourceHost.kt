package com.sumizuri.app.source.host

import com.notakari.hashiri.browser.PageBrowser
import com.notakari.hashiri.net.HostRules
import com.notakari.hashiri.net.HttpRules
import com.notakari.hashiri.net.SourceHttp
import com.notakari.hashiri.runtime.EngineHost
import com.notakari.hashiri.runtime.EngineOptions
import com.notakari.hashiri.runtime.LogLine
import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.source.browser.BrowserBroker
import com.sumizuri.app.source.browser.ChallengeSolver
import com.sumizuri.app.source.browser.HiddenBrowser
import com.sumizuri.app.source.host.net.HttpHost
import com.sumizuri.app.source.host.net.SiteLog
import com.sumizuri.app.source.host.store.BrowserFirstFlag
import com.sumizuri.app.source.host.store.StorageHost
import kotlin.concurrent.Volatile
import com.notakari.hashiri.runtime.LogLevel as LineLevel

// How the app wants its requests made. No name of a browser is made up, and a bot check nobody passed is an error the screens can show. The time limit counts the wait in the queue of the site too, so it is longer than the one of the network.
internal val AppRules = HttpRules(userAgent = null, failOnCheck = true, timeoutMillis = 90_000)

// The same for the app's own reads, which are never answered from an earlier one.
internal val FreshRules = AppRules.copy(cacheMillis = 0)

// What the shared engine gets from the app for one source: its settings and saved values, its own network and the hidden browser.
class SourceHost(
    val http: HttpHost,
    val storage: StorageHost,
    // The hidden browser, shared by every source.
    val broker: BrowserBroker,
    // The name the source goes by in the log.
    private val label: String,
    solver: ChallengeSolver,
    private val browserFirst: BrowserFirstFlag,
) : EngineHost {
    private val browser: PageBrowser = HiddenBrowser(broker, http, label, solver)

    // The settings as they are for the next call. A source reads them at once, where the database would have to be waited for.
    @Volatile
    var settings: Map<String, String> = emptyMap()

    // Pictures the source leaves to the app, asked for with its cookies and past a bot check the way its other calls are.
    val pictures by lazy { SourceHttp(label, http, HostRules(null), FreshRules, SiteLog(label), browser, this) }

    fun options(callTimeoutMs: Long) = EngineOptions(
        transport = http,
        host = this,
        rules = AppRules,
        listener = SiteLog(label),
        callTimeoutMillis = callTimeoutMs,
        browser = browser,
    )

    override fun setting(sourceId: String, key: String): String? = settings[key]

    override suspend fun store(sourceId: String, key: String, json: String) = storage.save(key, json)

    override suspend fun retrieve(sourceId: String, key: String): String? = storage.saved(key)

    override suspend fun needsBrowser(sourceId: String): Boolean = browserFirst.isSet()

    override suspend fun rememberBrowser(sourceId: String) {
        AppLog.info(label, "this source goes through the hidden browser first from now on")
        browserFirst.set()
    }

    // A line the extension wrote with console.log and its relatives.
    override fun log(line: LogLine) {
        val text = line.text.take(2000)
        when (line.level) {
            LineLevel.Error -> AppLog.error(label, text)
            LineLevel.Warn -> AppLog.warn(label, text)
            LineLevel.Debug -> AppLog.debug(label, text)
            else -> AppLog.info(label, text)
        }
    }

    fun close() = http.close()
}
