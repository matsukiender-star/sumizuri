package com.sumizuri.app.ui.kit.input

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

private val ImageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

actual val canPasteImage: Boolean = true

actual suspend fun readClipboardImage(): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val contents = Toolkit.getDefaultToolkit().systemClipboard.getContents(null) ?: return@runCatching null
        if (contents.isDataFlavorSupported(DataFlavor.imageFlavor)) {
            val image = contents.getTransferData(DataFlavor.imageFlavor) as? Image ?: return@runCatching null
            encodeAwtImage(image)?.let { return@runCatching it }
        }
        if (contents.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            val files = (contents.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>).orEmpty()
            val file = files.filterIsInstance<File>().firstOrNull {
                it.isFile && it.extension.lowercase() in ImageExtensions
            }
            return@runCatching file?.readBytes()
        }
        null
    }.getOrNull()
}

private fun encodeAwtImage(image: Image): ByteArray? {
    val width = image.getWidth(null)
    val height = image.getHeight(null)
    if (width <= 0 || height <= 0) return null
    val buffered = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val graphics = buffered.createGraphics()
    try {
        graphics.drawImage(image, 0, 0, null)
    } finally {
        graphics.dispose()
    }
    return ByteArrayOutputStream().use { out ->
        if (ImageIO.write(buffered, "png", out)) out.toByteArray() else null
    }
}
