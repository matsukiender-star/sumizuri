package com.sumizuri.app.feature.browse.extensions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.sumizuri.app.data.local.LocalSources
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.feature.language.rememberLinesSaver
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

// Suki: a source of the person's own as a file. The file is its code, with what the app shows about it in a comment on the first line, so it also runs where the comment is not known.
private const val FileMark = "// sumizuri-source "

// Only a source the person wrote or added by hand goes out. One from a repo is shared with the address of its repo.
internal val InstalledSource.isOwn: Boolean
    get() = repoUrl == null && engineKind == EngineKind.Current && !LocalSources.isLocal(id)

internal fun sourceFileText(source: InstalledSource): String {
    val about = buildJsonObject {
        put("name", source.name)
        put("lang", source.lang)
        put("kind", source.kind.name)
        put("baseUrl", source.baseUrl)
        put("iconUrl", source.iconUrl)
        put("extra", source.extra)
    }
    // These two end a comment in JavaScript, and JSON leaves them as they are.
    val line = about.toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
    return FileMark + line + "\n" + source.code
}

// Reads a file back. One without the comment is all code and takes its name from the file.
internal fun readSourceFile(text: String, fileName: String): ImportSourceState {
    val plain = ImportSourceState(
        name = fileName.substringBeforeLast('.').takeIf { it.lowercase() != "index" }.orEmpty(),
        code = text,
    )
    val first = text.substringBefore('\n')
    if (!first.startsWith(FileMark)) return plain
    val about = runCatching { Json.parseToJsonElement(first.removePrefix(FileMark)) }.getOrNull() as? JsonObject
        ?: return plain
    fun field(key: String) = (about[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
    return ImportSourceState(
        name = field("name").ifBlank { plain.name },
        lang = field("lang"),
        baseUrl = field("baseUrl"),
        iconUrl = field("iconUrl"),
        kind = Kind.entries.firstOrNull { it.name == field("kind") } ?: Kind.Manga,
        code = text.substringAfter('\n', ""),
        extra = field("extra"),
    )
}

// The name of the file, without what a file name cannot hold.
internal fun sourceFileName(name: String): String =
    name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), "-").trim(' ', '.', '-').take(80).ifEmpty { "source" } + ".js"

// Saves a source as a file where the person picks.
@Composable
internal fun rememberSourceExporter(): (InstalledSource) -> Unit {
    val save = rememberLinesSaver()
    return remember(save) { { source -> save(sourceFileName(source.name)) { sourceFileText(source) } } }
}
