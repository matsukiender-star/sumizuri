package com.sumizuri.app.source.browser

import com.notakari.hashiri.browser.BrowserFetchRequest
import com.notakari.hashiri.browser.BrowserFetchResult
import com.notakari.hashiri.browser.PageBrowser
import com.notakari.hashiri.browser.RenderRequest
import com.notakari.hashiri.browser.RenderResult
import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.source.browser.page.RenderPage
import com.sumizuri.app.source.browser.request.MaxRenderTimeout
import com.sumizuri.app.source.host.BridgeException
import com.sumizuri.app.source.host.net.AddressGuard
import com.sumizuri.app.source.host.net.HttpHost
import kotlin.time.Duration.Companion.seconds
import com.notakari.hashiri.browser.ChallengeStillShowing as CheckStillShowing
import com.notakari.hashiri.browser.RenderPage as EnginePage
import com.sumizuri.app.source.browser.request.BrowserFetchRequest as AppFetchRequest
import com.sumizuri.app.source.browser.request.RenderRequest as AppRenderRequest

// The hidden browser of the app as the shared engine asks for it. Every address is one the source may reach, also when the source gives the markup of the page.
class HiddenBrowser(
    private val broker: BrowserBroker,
    private val http: HttpHost,
    // The name the source goes by in the log.
    private val label: String,
    // Shows a page to the person, for a check only a person can pass. Pictures and the like have none.
    private val solver: ChallengeSolver? = null,
) : PageBrowser {
    override val passedAt: Long get() = broker.passedAt

    override suspend fun render(request: RenderRequest): RenderResult {
        http.checked(request.url)
        if ((request.html?.length ?: 0) > MaxMarkup) {
            throw BridgeException("The html is longer than ${MaxMarkup / 1_000_000} MB")
        }
        val shown = passing {
            broker.render(
                AppRenderRequest(
                    url = AddressGuard.check(request.url),
                    waitFor = request.waitFor,
                    waitForResource = request.waitForResource,
                    capture = request.capture,
                    script = request.script,
                    early = request.early,
                    userAgent = request.userAgent,
                    html = request.html,
                    timeout = minOf(request.timeout, MaxRenderTimeout),
                    settle = request.settle,
                ),
            )
        }
        return RenderResult(shown.html, shown.url, shown.resources, shown.result, shown.timedOut)
    }

    override suspend fun fetch(request: BrowserFetchRequest): BrowserFetchResult {
        val answer = passing {
            broker.browserFetch(
                AppFetchRequest(
                    url = http.checked(request.url),
                    method = request.method,
                    headers = request.headers,
                    body = request.body,
                    binary = request.binary,
                    page = request.page,
                    timeout = FetchLimit,
                ),
            )
        }
        return BrowserFetchResult(answer.statusCode, answer.url, answer.body, answer.headers, answer.binary)
    }

    override suspend fun page(userAgent: String?): EnginePage = OwnPage(broker.page(userAgent))

    // A page an extension opens by itself, which may only go where the source may.
    private inner class OwnPage(private val page: RenderPage) : EnginePage {
        override val waits: Boolean get() = page.waits

        override suspend fun load(url: String) = page.load(http.checked(url))

        override suspend fun loadMarkup(html: String, baseUrl: String) {
            if (html.length > MaxMarkup) throw BridgeException("The html is longer than ${MaxMarkup / 1_000_000} MB")
            page.loadMarkup(html, http.checked(baseUrl))
        }

        override suspend fun eval(script: String): String = page.eval(script)

        override suspend fun runFirst(script: String) = page.runFirst(script)

        override suspend fun close() = page.close()
    }

    // Shows the page to the person and waits until they close it. The cookies stay in the browser, so what was passed holds for the hidden pages too.
    override suspend fun solve(url: String) {
        val person = solver ?: throw BridgeException("Showing a page to pass a check is not available here.")
        val address = http.checked(url)
        if (!OnScreen.shown) {
            throw BridgeException(
                "The site wants a check passed, which needs the app on the screen. Open it again with the app in front.",
            )
        }
        AppLog.info(
            label,
            "showing ${address.substringAfter("://").substringBefore('/')} for a person to pass its check",
        )
        person.solve(address)
    }

    // A check the browser could not pass, told in the way the engine knows.
    private inline fun <T> passing(work: () -> T): T = try {
        work()
    } catch (error: ChallengeStillShowing) {
        throw CheckStillShowing(error.url)
    }

    private companion object {
        const val MaxMarkup = 5_000_000
        val FetchLimit = 30.seconds
    }
}
