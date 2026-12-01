package com.sumizuri.app.feature.browse.discover

import com.sumizuri.app.source.repo.InstalledSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

// Suki: what the Browse page leaves out when the person asks it to, adult titles and the sources taken out of its mix.

// The genres that mark a title for adults, as sources write them in English or Spanish.
private val AdultGenre = Regex("""(?i)hentai|smut|ecchi|\badult|er[oó]tic|porn|\+1[89]|\b18\+""")

// A source its repo rates for adults only.
internal fun isAdult(source: InstalledSource): Boolean = runCatching {
    (Json.parseToJsonElement(source.extra) as? JsonObject)?.get("contentRating")?.jsonPrimitive?.content == "adult"
}.getOrDefault(false)

// The list without what the person hid: adult titles when they are hidden, and the suggestions hidden one by one.
internal fun FeedPage.shown(hideAdult: Boolean, hiddenTitles: Set<String>): FeedPage = copy(
    picks = picks.filter { pick ->
        pick.key !in hiddenTitles &&
            !(hideAdult && (isAdult(pick.source) || pick.entry.genres.any(AdultGenre::containsMatchIn)))
    },
)

// The favorite sources the page mixes: the pinned ones first, then the ones with the most titles in the library, each hidden suggestion of a source a point against it, without the sources sent to Hidden and, when adult titles are hidden, without adult sources. Ties keep the order of the strip, the last opened first.
internal fun favoritesOf(
    strip: List<InstalledSource>,
    held: Map<String, Int>,
    hiddenTitles: Set<String>,
    hiddenSources: Set<String>,
    hideAdult: Boolean,
    count: Int,
    pinned: Set<String> = emptySet(),
): List<InstalledSource> {
    val against = hiddenTitles.groupingBy { it.substringBefore('|') }.eachCount()
    return strip
        .filter { it.id !in hiddenSources && !(hideAdult && isAdult(it)) }
        .sortedWith(
            compareByDescending<InstalledSource> { it.id in pinned }
                .thenByDescending { (held[it.id] ?: 0) - (against[it.id] ?: 0) },
        ).take(count)
}
