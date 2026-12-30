package com.sumizuri.app.ui.kit.input

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

actual fun squareAvatar(bytes: ByteArray, size: Int): ByteArray? {
    val picture = runCatching { Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
    val side = minOf(picture.width, picture.height).toFloat()
    val from = Rect.makeXYWH((picture.width - side) / 2f, (picture.height - side) / 2f, side, side)
    val surface = Surface.makeRaster(ImageInfo.makeN32(size, size, ColorAlphaType.PREMUL))
    surface.canvas.drawImageRect(
        picture,
        from,
        Rect.makeWH(size.toFloat(), size.toFloat()),
        SamplingMode.MITCHELL,
        null,
        true,
    )
    return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)?.bytes
}
