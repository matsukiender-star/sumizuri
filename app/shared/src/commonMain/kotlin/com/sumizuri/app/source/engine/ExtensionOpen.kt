package com.sumizuri.app.source.engine

import com.notakari.hashiri.jar.JarBody
import com.notakari.hashiri.repo.SourceEntry
import com.notakari.hashiri.runtime.CallResult
import com.notakari.hashiri.source.Answer
import com.notakari.hashiri.source.InkstoneSource
import com.notakari.hashiri.source.ScriptBody
import com.sumizuri.app.source.host.SourceHost
import com.sumizuri.app.source.host.store.FilledHeaders
import com.sumizuri.app.source.host.store.StorageHost
import com.sumizuri.app.source.host.store.ValueStore
import com.sumizuri.app.source.model.SourceInfo
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.originId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// The methods the format asks of every source.
private val Required = listOf("getSearchResults", "getMangaDetails", "getChapters", "getChapterDetails")

// Loads an installed extension and reads what its repo entry and its Source say about it.
suspend fun ExtensionSource.Companion.open(
    installed: InstalledSource,
    host: SourceHost,
    callTimeoutMs: Long = 90_000,
    // What an extension in a JAR is started from, in place of its code.
    jar: JarBody? = null,
): ExtensionSource {
    val extra = extraOf(installed)
    var schema = schemaOf(extra?.get("settingsSchema"))
    host.settings = settingTexts(schema, host.storage)
    // The hosts are checked where the requests are made, together with the addresses of the home network.
    val entry = SourceEntry(
        id = if (jar == null) installed.id else installed.originId,
        name = installed.name,
        capabilities = if (jar == null) emptyList() else listOf("genres"),
    )
    val body = jar ?: ScriptBody(installed.code)
    val engine = when (val opened = InkstoneSource.open(entry, body, host.options(callTimeoutMs))) {
        is Answer.Ok -> opened.value
        is Answer.Problem -> throw ExtensionDefinitionException(opened.message)
    }
    try {
        val methods = engine.runtime.methods.toSet()
        val missing = Required - methods
        if (missing.isNotEmpty()) {
            throw ExtensionDefinitionException("The Source class is missing ${missing.joinToString(", ")}.")
        }
        val listed = if ("getSourceFeeds" in methods) engine.call("getSourceFeeds") else null
        val feeds = (listed as? CallResult.Value)?.value as? JsonArray ?: JsonArray(emptyList())
        // An extension in a JAR only says what its settings and filters are once it runs.
        if (jar != null) {
            schema = schemaOf((engine.call("getSettings") as? CallResult.Value)?.value)
            host.settings = settingTexts(schema, host.storage)
        }
        val info = SourceInfo(
            name = installed.name,
            lang = installed.lang,
            iconUrl = installed.iconUrl.ifEmpty { null },
            baseUrl = installed.baseUrl.ifEmpty { null },
            hasDetails = true,
            hasFilters = if (jar == null) {
                "getSearchTags" in methods || "getSortOptions" in methods
            } else {
                listOf("getSearchTags", "getSortOptions").any { gives(engine, it) }
            },
            hasCatalogs = feeds.size > 2,
            hasPreferences = schema.isNotEmpty(),
        )
        return ExtensionSource(
            engine,
            host,
            info,
            schema,
            feeds,
            callTimeoutMs,
            installed.id,
            installed.settingImageHeaders(),
            (extra?.get("medium") as? JsonPrimitive)?.content,
            jar = jar != null,
        )
    } catch (error: Throwable) {
        engine.close()
        throw error
    }
}

// An extension that cannot run, such as one whose Source lacks a method the format requires.
class ExtensionDefinitionException(message: String) : Exception(message)

// Whether a method of the source gives a list with something in it.
private suspend fun gives(engine: InkstoneSource, method: String): Boolean =
    ((engine.call(method) as? CallResult.Value)?.value as? JsonArray).orEmpty().isNotEmpty()

private fun extraOf(installed: InstalledSource): JsonObject? =
    runCatching { Json.parseToJsonElement(installed.extra) }.getOrNull() as? JsonObject

// The settings the repo lists for the source, without the section headings.
private fun schemaOf(listed: JsonElement?): List<JsonObject> = (listed as? JsonArray)
    .orEmpty()
    .mapNotNull { it as? JsonObject }
    .filter { ResultParser.text(it, "type") != "section" && ResultParser.text(it, "key") != null }

// Fills the picture headers of an installed source from its saved settings without starting it, so covers in the library load at once after a start.
suspend fun fillSettingHeaders(installed: InstalledSource, values: ValueStore) {
    val templates = installed.settingImageHeaders()
    if (templates.isEmpty()) return FilledHeaders.forget(installed.id)
    val storage = StorageHost(installed.id, values, installed.secureSettingKeys())
    val settings = settingTexts(schemaOf(extraOf(installed)?.get("settingsSchema")), storage)
    FilledHeaders.update(installed.id, templates, settings)
}
