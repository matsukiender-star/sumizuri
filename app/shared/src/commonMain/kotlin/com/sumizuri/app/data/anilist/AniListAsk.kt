package com.sumizuri.app.data.anilist

import com.sumizuri.app.data.tracker.list
import com.sumizuri.app.data.tracker.obj
import com.sumizuri.app.data.tracker.text
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

// What a question asks for to learn every name of a title.
internal const val AniListNames = "title { romaji english native } synonyms"

private val http by lazy { HttpClient { install(HttpTimeout) { requestTimeoutMillis = 10_000 } } }

// Asks AniList a question that needs no account, and gives the data of its answer. A title it no longer has is answered as missing, which is an answer and no fault, so the data is empty then.
internal suspend fun askAniList(query: String, words: JsonObjectBuilder.() -> Unit): JsonObject {
    val body = buildJsonObject {
        put("query", query)
        put("variables", buildJsonObject(words))
    }
    val answer = http.post("https://graphql.anilist.co") {
        contentType(ContentType.Application.Json)
        setBody(body.toString())
    }
    if (answer.status == HttpStatusCode.NotFound) return JsonObject(emptyMap())
    if (!answer.status.isSuccess()) throw IllegalStateException("AniList answered ${answer.status.value}")
    return Json
        .parseToJsonElement(answer.bodyAsText())
        .obj()
        ?.get("data")
        .obj() ?: JsonObject(emptyMap())
}

// Searches for several names in one request, and gives what was found for each in the same order. Each is how many to find for a name, and anime tells by its place whether a name is one of an anime.
internal suspend fun searchAniList(
    names: List<String>,
    each: Int,
    fields: String,
    // Suki: whether to ask only for adult titles, only for the others, or for both when null.
    adult: Boolean? = null,
    anime: (Int) -> Boolean,
): List<List<JsonObject>> {
    val only = adult?.let { ", isAdult: $it" }.orEmpty()
    val searches = names.indices.joinToString(" ") {
        val type = if (anime(it)) "ANIME" else "MANGA"
        "a$it: Page(perPage: $each) { media(search: \$s$it, type: $type$only) { $fields } }"
    }
    val params = names.indices.joinToString(", ") { "\$s$it: String" }
    val data = askAniList("query($params) { $searches }") {
        names.forEachIndexed { index, name -> put("s$index", name) }
    }
    return names.indices.map { index ->
        data["a$index"]
            .obj()
            ?.get("media")
            .list()
            .mapNotNull { it.obj() }
    }
}

// Every name a found title has: English, in Latin letters, in the first language, and the others people know it by.
internal fun aniListNamesOf(media: JsonObject): List<String> {
    val title = media["title"].obj()
    val others = media["synonyms"].list().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    return listOf("english", "romaji", "native").mapNotNull { title.text(it) } + others
}
