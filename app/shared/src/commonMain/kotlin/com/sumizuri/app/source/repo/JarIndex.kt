package com.sumizuri.app.source.repo

import com.notakari.hashiri.jar.JarList
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.net.siteNameOf
import com.sumizuri.app.source.jar.JarNotes
import com.sumizuri.app.source.jar.jarsRun

// Reads a list of extensions in JARs, or gives null when the bytes are something else. Every source inside an extension becomes a source of its own, under the number the phone apps know it by, so a title of a backup finds the one it came from.
internal fun jarIndex(bytes: ByteArray, address: String): RepoIndex? {
    val list = JarList.read(bytes, address) ?: return null
    if (list.items.isEmpty()) {
        throw RepoFormatException(
            "This list only has files for a phone app, and none in a JAR, which is what this app can run.",
        )
    }
    if (!jarsRun) {
        throw RepoFormatException(
            "This device is too old for extensions in JARs. They need Android 8 or newer.",
        )
    }
    val signer = list.signer
        ?: throw RepoFormatException("This list does not say who signs its extensions, so they could not be checked.")
    val sources = list.items.flatMap { item ->
        val extra = JarNotes(item.packageName, item.jarUrl, signer).write(item.adult)
        item.sources.map { source ->
            RepoSource(
                id = source.id,
                name = source.name.ifBlank { item.name },
                lang = source.language.ifBlank { "all" },
                kind = Kind.Manga,
                engineKind = EngineKind.Jar,
                version = versionNumber(item.version),
                iconUrl = item.iconUrl.orEmpty(),
                baseUrl = source.home.orEmpty(),
                fileUrl = item.jarUrl,
                nsfw = item.adult,
                extra = extra,
            )
        }
    }
    return RepoIndex(list.name.ifBlank { siteNameOf(address) }, sources.distinctBy { it.id })
}
