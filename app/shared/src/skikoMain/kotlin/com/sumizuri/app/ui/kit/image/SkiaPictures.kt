package com.sumizuri.app.ui.kit.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.sumizuri.app.source.model.Descramble
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode

// The picture at half its size, each new pixel the average of the four it covers. Null when it could not be made.
internal fun halved(image: Image): Image? {
    val half = Bitmap().apply {
        allocPixels(
            ImageInfo.makeN32(image.width / 2, image.height / 2, ColorAlphaType.PREMUL),
        )
    }
    if (!image.scalePixels(half.peekPixels() ?: return null, SamplingMode.LINEAR, false)) return null
    half.setImmutable()
    val image = Image.makeFromBitmap(half)
    // The picture holds the pixels now, so the bitmap that made it is let go of at once.
    half.close()
    return image
}

// Puts the tiles of a shuffled picture back. Tile number n of the order goes where tile n of the grid is, and the edge left over after the division is dropped.
internal fun Bitmap.putBack(spec: Descramble): Bitmap {
    val tileWidth = width / spec.cols
    val tileHeight = height / spec.rows
    if (tileWidth <= 0 || tileHeight <= 0) return this
    val out = Bitmap()
    out.allocN32Pixels(tileWidth * spec.cols, tileHeight * spec.rows)
    val canvas = Canvas(out)
    val picture = Image.makeFromBitmap(this)
    spec.order.forEachIndexed { place, from ->
        if (from !in 0 until spec.cols * spec.rows) return@forEachIndexed
        val source = Rect.makeXYWH(
            (from % spec.cols * tileWidth).toFloat(),
            (from / spec.cols * tileHeight).toFloat(),
            tileWidth.toFloat(),
            tileHeight.toFloat(),
        )
        val target = Rect.makeXYWH(
            (place % spec.cols * tileWidth).toFloat(),
            (place / spec.cols * tileHeight).toFloat(),
            tileWidth.toFloat(),
            tileHeight.toFloat(),
        )
        canvas.drawImageRect(picture, source, target)
    }
    canvas.close()
    picture.close()
    return out
}

internal actual fun encodePicture(image: ImageBitmap): ByteArray? = runCatching {
    Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.JPEG, 95)?.bytes
}.getOrNull()
