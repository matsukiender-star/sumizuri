package com.sumizuri.app.source.browser.adblock

import com.sumizuri.app.core.log.AppLog
import java.io.File

// Suki: the bridge to adblock-rust, built from app/adblock. An engine is a number that points to it on the Rust side, and 0 means none.
internal object AdBlockNative {
    val ready by lazy { load() }

    @JvmStatic external fun create(rules: String): Long

    @JvmStatic external fun load(data: ByteArray): Long

    @JvmStatic external fun save(engine: Long): ByteArray

    @JvmStatic external fun free(engine: Long)

    @JvmStatic external fun blocks(engine: Long, url: String, page: String, type: String): Boolean

    @JvmStatic external fun hideCss(engine: Long, url: String): String

    // As the AVIF reader: a computer finds it with the files of the app, and Android with its native libraries. Without it, as on a Mac or a run from Gradle without cargo, nothing is blocked.
    private fun load(): Boolean = runCatching {
        val name = System.mapLibraryName("sumizuri_adblock")
        val found = listOfNotNull(
            System.getProperty("sumizuri.adblock.dir"),
            System.getProperty("compose.application.resources.dir"),
        ).map { File(it, name) }.firstOrNull { it.isFile }
        if (found != null) System.load(found.absolutePath) else System.loadLibrary("sumizuri_adblock")
        true
    }.getOrElse {
        AppLog.warn("adblock", "the ad blocker could not load, ${it.message}")
        false
    }
}
