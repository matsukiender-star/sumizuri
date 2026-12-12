package com.sumizuri.app.ui.kit.image

import coil3.Image
import coil3.ImageLoader
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.traneptora.jxlatte.JXLDecoder
import com.traneptora.jxlatte.JXLOptions
import com.traneptora.jxlatte.color.ColorFlags
import com.traneptora.jxlatte.color.ColorManagement
import com.traneptora.jxlatte.util.ImageBuffer
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okio.BufferedSource
import okio.ByteString.Companion.toByteString
import java.io.ByteArrayInputStream

// Suki: JPEG XL, read in Java with jxlatte, since neither Skia nor Android reads it. Kagane serves its pages only this way.

// The two ways a JPEG XL file starts: a bare codestream, or the box of the container.
private val Codestream = byteArrayOf(0xFF.toByte(), 0x0A).toByteString()
private val Container = byteArrayOf(0, 0, 0, 0x0C, 0x4A, 0x58, 0x4C, 0x20, 0x0D, 0x0A, 0x87.toByte(), 0x0A)
    .toByteString()

// A page of several thousand pixels takes a few hundred megabytes while it is read, so one is read at a time.
private val JxlDecodes = Semaphore(1)

// The pixels of a picture, one Int each as alpha, red, green and blue.
internal class JxlPixels(val width: Int, val height: Int, val argb: IntArray)

internal fun isJxl(source: BufferedSource): Boolean {
    val head = source.peek()
    return head.rangeEquals(0, Container) || source.peek().rangeEquals(0, Codestream)
}

// Reads a JPEG XL file into 8 bit sRGB pixels, the way jxlatte writes a PNG. A picture with its own color profile keeps its colors as they are.
internal fun jxlPixels(bytes: ByteArray): JxlPixels {
    val decoded = JXLDecoder(ByteArrayInputStream(bytes)).decode()
    val image = if (decoded.hasICCProfile()) {
        decoded
    } else {
        decoded.transform(
            ColorManagement.PRI_SRGB,
            ColorManagement.WP_D65,
            ColorFlags.TF_SRGB,
            JXLOptions.PEAK_DETECT_AUTO,
        )
    }
    val colors = if (image.colorEncoding == ColorFlags.CE_GRAY) 1 else 3
    val alphaAt = image.alphaIndex
    val all = image.getBuffer(false)
    fun eightBit(at: Int): Array<IntArray> {
        val channel = ImageBuffer(all[at])
        if (channel.isInt && image.getTaggedBitDepth(at) != 8) channel.castToFloat(image.getTaggedBitDepth(at))
        if (channel.isFloat) channel.castToIntWithMax(255)
        channel.clamp(255)
        return channel.intBuffer
    }
    val red = eightBit(0)
    val green = if (colors == 3) eightBit(1) else red
    val blue = if (colors == 3) eightBit(2) else red
    val alpha = if (alphaAt >= 0) eightBit(colors + alphaAt) else null
    val width = image.width
    val height = image.height
    val argb = IntArray(width * height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val a = alpha?.get(y)?.get(x) ?: 255
            argb[y * width + x] = (a shl 24) or (red[y][x] shl 16) or (green[y][x] shl 8) or blue[y][x]
        }
    }
    return JxlPixels(width, height, argb)
}

// The decoder Coil asks first: it takes only JPEG XL and hands the pixels to the system to make its picture.
internal class JxlDecoder(private val result: SourceFetchResult, private val toImage: (Int, Int, IntArray) -> Image) :
    Decoder {
    override suspend fun decode(): DecodeResult = JxlDecodes.withPermit {
        val pixels = jxlPixels(result.source.source().use { it.readByteArray() })
        DecodeResult(toImage(pixels.width, pixels.height, pixels.argb), isSampled = false)
    }

    class Factory(private val toImage: (Int, Int, IntArray) -> Image) : Decoder.Factory {
        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? =
            if (result.mimeType == "image/jxl" || isJxl(result.source.source())) JxlDecoder(result, toImage) else null
    }
}
