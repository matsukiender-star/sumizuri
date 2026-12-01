package com.sumizuri.app.ui.kit.image

import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JxlDecoderTest {
    private val art = checkNotNull(javaClass.getResourceAsStream("/jxl/art.jxl")).readBytes()

    @Test
    fun aJpegXlFileIsKnownByItsStart() {
        assertTrue(isJxl(Buffer().write(art)))
        assertFalse(isJxl(Buffer().write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))))
    }

    @Test
    fun aJpegXlFileBecomesOpaquePixels() {
        val pixels = jxlPixels(art)
        assertTrue(pixels.width > 0 && pixels.height > 0)
        assertEquals(pixels.width * pixels.height, pixels.argb.size)
        assertTrue(pixels.argb.all { it ushr 24 == 255 })
    }
}
