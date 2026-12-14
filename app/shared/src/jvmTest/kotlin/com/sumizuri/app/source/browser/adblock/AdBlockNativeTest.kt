package com.sumizuri.app.source.browser.adblock

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Suki: the names of the bridge on both sides match, with the library cargo built for this computer. Without it, as on a computer with no cargo, there is nothing to check.
class AdBlockNativeTest {
    @Test
    fun theBridgeBlocksAdsAndHidesThem() {
        val folder = File("../adblock/target/release")
        if (!File(folder, System.mapLibraryName("sumizuri_adblock")).isFile) return
        System.setProperty("sumizuri.adblock.dir", folder.absolutePath)
        assertTrue(AdBlockNative.ready)
        val engine = AdBlockNative.create("||doubleclick.net^\nexample.com##.ad-banner")
        assertTrue(
            AdBlockNative.blocks(engine, "https://ad.doubleclick.net/x.js", "https://es.mangacrab.org/", "script"),
        )
        assertFalse(
            AdBlockNative.blocks(engine, "https://es.mangacrab.org/cover.jpg", "https://es.mangacrab.org/", "image"),
        )
        assertEquals(".ad-banner{display:none!important}", AdBlockNative.hideCss(engine, "https://example.com/"))
        val again = AdBlockNative.load(AdBlockNative.save(engine))
        assertTrue(AdBlockNative.blocks(again, "https://ad.doubleclick.net/x.js", "https://example.com/", "script"))
        AdBlockNative.free(engine)
        AdBlockNative.free(again)
    }
}
