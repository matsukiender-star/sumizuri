package com.sumizuri.app.source.engine

import com.notakari.hashiri.source.Answer
import com.notakari.hashiri.source.Trouble
import com.sumizuri.app.source.SourceError
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// The words of the address check when a source asks for an address it may not have, which says how to fix it by itself.
private val Refusals =
    listOf("is on your home network", "This source may not reach", "Not a valid absolute URL", "Only http and https")

// What went wrong in a call, as the shared engine worked it out from the requests of the source, in the form the screens show.
internal fun failureOf(method: String, problem: Answer.Problem): SourceError {
    val message = problem.message
    return when {
        problem.trouble == Trouble.BotCheck -> SourceError.Challenge(problem.url.orEmpty(), message)
        problem.trouble == Trouble.NotOffered -> SourceError.NotImplemented(method)
        Refusals.any { it in message } -> SourceError.Script(message)
        "Refusing to fetch" in message || problem.trouble == Trouble.HostNotListed -> SourceError.Blocked(message)
        "Could not reach" in message || problem.trouble == Trouble.NoNetwork -> SourceError.Network(message)
        else -> SourceError.Script(message)
    }
}

// A plain Kotlin value as JSON, for arguments and stored values.
internal fun anyToJson(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    is Collection<*> -> JsonArray(value.map(::anyToJson))
    is Map<*, *> -> JsonObject(value.entries.associate { it.key.toString() to anyToJson(it.value) })
    else -> JsonPrimitive(value.toString())
}

// A JSON value as a plain Kotlin value: text, number, flag, list or map.
fun primitiveValue(value: JsonElement?): Any? = when (value) {
    null, is JsonNull -> null

    is JsonPrimitive -> when {
        value.isString -> value.content
        value.content == "true" -> true
        value.content == "false" -> false
        else -> value.content.toLongOrNull() ?: value.content.toDoubleOrNull() ?: value.content
    }

    is JsonArray -> value.map { primitiveValue(it) }

    is JsonObject -> value.mapValues { primitiveValue(it.value) }
}
