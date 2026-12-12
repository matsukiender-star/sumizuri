package com.sumizuri.app.source.browser.adblock

import com.sumizuri.app.core.log.AppLog
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

// Suki: blocks ads and trackers in the browsers the person sees, the one inside the app and the window of a bot check, with the lists uBlock uses. The pages the sources read hidden are left alone. The lists are fetched the first time and again every few days, and the engine built from them is kept in a file so the app does not read them on every start.
object AdBlock {
    private val Lists = listOf(
        "https://easylist.to/easylist/easylist.txt",
        "https://easylist.to/easylist/easyprivacy.txt",
        "https://ublockorigin.github.io/uAssets/filters/filters.txt",
        "https://easylist-downloads.adblockplus.org/easylistspanish.txt",
    )
    private const val FreshMs = 4L * 24 * 60 * 60 * 1000
    private const val FileName = "adblock.engine"
    private const val Tag = "adblock"

    @Volatile private var engine = 0L
    private val started = AtomicBoolean(false)
    private val blocked = AtomicInteger(0)

    // Whether the request is an ad or a tracker. The page itself is never blocked.
    fun blocks(url: String, page: String, type: String): Boolean {
        val at = ready() ?: return false
        if (type == "document" || !url.startsWith("http")) return false
        val hit = runCatching { AdBlockNative.blocks(at, url, page, type) }.getOrDefault(false)
        if (hit && blocked.incrementAndGet() % 50 == 0) AppLog.info(Tag, "${blocked.get()} requests blocked so far")
        return hit
    }

    // A script that hides the ads of the page with the rules of the lists, or null when there is nothing to hide.
    fun hideScript(page: String): String? {
        val at = ready() ?: return null
        val css = runCatching { AdBlockNative.hideCss(at, page) }.getOrDefault("")
        if (css.isEmpty()) return null
        val quoted = css.replace("\\", "\\\\").replace("`", "\\`").replace("$", "\\$")
        return "(function(){var s=document.createElement('style');s.textContent=`$quoted`;(document.head||document.documentElement).appendChild(s);})();"
    }

    // The kind of a request as the lists name it, from what Android tells of it, which is not its kind.
    fun typeOf(url: String, accept: String?, mainFrame: Boolean): String {
        if (mainFrame) return "document"
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".js") || path.endsWith(".mjs") -> "script"
            path.endsWith(".css") -> "stylesheet"
            listOf(".png", ".jpg", ".jpeg", ".gif", ".webp", ".avif", ".svg", ".ico").any { path.endsWith(it) } -> "image"
            accept?.contains("text/html") == true -> "sub_frame"
            accept?.startsWith("image/") == true -> "image"
            accept?.contains("text/css") == true -> "stylesheet"
            else -> "xmlhttprequest"
        }
    }

    private fun ready(): Long? {
        if (!AdBlockSettings.on || !AdBlockNative.ready) return null
        if (started.compareAndSet(false, true)) thread(isDaemon = true, name = "adblock-lists") { prepare() }
        return engine.takeIf { it != 0L }
    }

    private fun prepare() {
        val file = AdBlockSettings.folder?.let { File(it, FileName) }
        runCatching {
            if (file != null && file.isFile) {
                engine = AdBlockNative.load(file.readBytes())
                if (engine != 0L && System.currentTimeMillis() - file.lastModified() < FreshMs) return
            }
            val rules = Lists.mapNotNull { fetch(it) }
            if (rules.isEmpty()) return
            val made = AdBlockNative.create(rules.joinToString("\n"))
            if (made == 0L) return
            val old = engine
            engine = made
            // ponytail: the old engine is left to leak a few MB once per refresh, since a request may still be using it; free it after a grace period if it matters.
            if (old != 0L) AppLog.info(Tag, "lists renewed")
            file?.let {
                it.parentFile?.mkdirs()
                val part = File(it.path + ".part")
                part.writeBytes(AdBlockNative.save(made))
                part.renameTo(it)
            }
            AppLog.info(Tag, "engine built from ${rules.size} lists")
        }.onFailure { AppLog.warn(Tag, "could not get the lists, ${it.message}") }
    }

    private fun fetch(address: String): String? = runCatching {
        val connection = URI(address).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        try {
            if (connection.responseCode != 200) null else connection.inputStream.bufferedReader().readText()
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
