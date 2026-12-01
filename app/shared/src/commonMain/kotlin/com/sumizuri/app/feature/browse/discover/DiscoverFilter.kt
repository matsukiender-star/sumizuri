package com.sumizuri.app.feature.browse.discover

import com.sumizuri.app.source.repo.InstalledSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

// Suki: what Browse leaves out while adult titles are hidden. The sources for adults wait in Hidden, and the titles with an adult genre leave every list.

// The genres that mark a title for adults, as sources write them in English or Spanish.
private val AdultGenre = Regex("""(?i)hentai|smut|ecchi|\badult|er[oó]tic|porn|\+1[89]|\b18\+""")

// A source its repo rates for adults only.
internal fun isAdult(source: InstalledSource): Boolean = runCatching {
    (Json.parseToJsonElement(source.extra) as? JsonObject)?.get("contentRating")?.jsonPrimitive?.content == "adult"
}.getOrDefault(false)

// The list without the titles for adults.
internal fun FeedPage.withoutAdult(): FeedPage = copy(
    picks = picks.filter { pick -> !isAdult(pick.source) && pick.entry.genres.none(AdultGenre::containsMatchIn) },
)
