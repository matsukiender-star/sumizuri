package com.sumizuri.app.source.jar

import kotlin.io.encoding.Base64

private const val Scheme = "sumizuri-page"
private val Words = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

// A page that only its source can fetch. It has an address like any other page, so it is loaded when the reader needs it and is kept in the same cache.
data class LazyPage(val sourceId: String, val titleId: String, val chapterId: String, val index: Int) {
    val address: String
        get() = "$Scheme://" +
            listOf(sourceId, titleId, chapterId).joinToString("/") { "p" + Words.encode(it.encodeToByteArray()) } +
            "/$index"

    companion object {
        fun fits(address: String): Boolean = address.startsWith("$Scheme://")

        fun of(address: String): LazyPage? {
            if (!fits(address)) return null
            val parts = address.removePrefix("$Scheme://").split('/')
            if (parts.size != 4) return null
            return runCatching {
                val (source, title, chapter) = parts.take(3).map { Words.decode(it.drop(1)).decodeToString() }
                LazyPage(source, title, chapter, parts[3].toInt())
            }.getOrNull()
        }
    }
}
