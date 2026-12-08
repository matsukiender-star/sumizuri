package com.sumizuri.app.feature.migration.single

import com.sumizuri.app.data.migration.MatchScoring
import com.sumizuri.app.data.model.Kind
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

// Suki: a found title counts as the same work when one of its names is at least this close to the name searched.
private const val SameWork = 0.75

// Suki: at most this many other names, so the chips stay one or two lines.
private const val MostNames = 8

private val http = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 10_000 } }

// Suki: the other names of a title on AniList (romaji, English, native and synonyms, which are the same ones MyAnimeList lists), to search a source that names it another way. AniList is asked without an account. Empty when nothing alike is found or AniList cannot be reached.
suspend fun otherNamesOf(name: String, kind: Kind): List<String> {
    val type = if (kind == Kind.Anime) "ANIME" else "MANGA"
    val body = buildJsonObject {
        put(
            "query",
            "query(\$s: String) { Media(search: \$s, type: $type) { title { romaji english native } synonyms } }",
        )
        put("variables", buildJsonObject { put("s", name) })
    }
    val answer = runCatching {
        http.post("https://graphql.anilist.co") {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
    }.getOrNull() ?: return emptyList()
    if (!answer.status.isSuccess()) return emptyList()
    val media = runCatching {
        (Json.parseToJsonElement(answer.bodyAsText()).jsonObject["data"] as? JsonObject)?.get("Media") as? JsonObject
    }.getOrNull() ?: return emptyList()
    return otherNamesIn(name, media)
}

// Suki: the names of the media found, kept only when one of them is close to the name searched, without the name itself and without repeats.
internal fun otherNamesIn(name: String, media: JsonObject): List<String> {
    val title = media["title"] as? JsonObject
    val names = listOf("romaji", "english", "native").mapNotNull { (title?.get(it) as? JsonPrimitive)?.contentOrNull } +
        (media["synonyms"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    if (names.none { MatchScoring.titleSimilarity(name, it) >= SameWork }) return emptyList()
    val seen = mutableSetOf(name.trim().lowercase())
    return names.map { it.trim() }.filter { it.isNotEmpty() && seen.add(it.lowercase()) }.take(MostNames)
}
