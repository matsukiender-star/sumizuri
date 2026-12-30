package com.sumizuri.app.source.jar

import com.sumizuri.app.source.host.string
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// What is kept of an extension beside its file: where the file comes from, the name of its package and the key it must be signed with.
class JarNotes(val packageName: String, val address: String, val signer: String) {
    fun write(adult: Boolean): String = buildJsonObject {
        put("package", packageName)
        put("jar", address)
        put("signer", signer)
        if (adult) put("contentRating", "adult")
    }.toString()

    companion object {
        // Null when the text says nothing about a file.
        fun of(extra: String): JarNotes? {
            val json = runCatching { Json.parseToJsonElement(extra) }.getOrNull() as? JsonObject ?: return null
            return JarNotes(
                json.string("package") ?: return null,
                json.string("jar") ?: return null,
                json.string("signer") ?: return null,
            )
        }
    }
}
