package com.sumizuri.app.data.anilist

import com.sumizuri.app.data.db.AppDatabase
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.tracker.ShowSeasons
import com.sumizuri.app.feature.title.chapter.seasonLookupNames
import com.sumizuri.app.source.model.TimeRange
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs

private const val Api = "https://api.aniskip.com/v2/skip-times"

// Times are only right for the same cut of an episode, so a video whose length differs more than this is another cut.
private const val SameCutMs = 12_000L

// A real opening or ending is at least this long.
private const val ShortestMs = 10_000L

// Where the opening and the ending of an episode are. Either is null when nobody marked it.
class SkipRanges(val intro: TimeRange?, val outro: TimeRange?)

// Looks up where the opening and the ending of an anime episode are, for sources that do not say. People mark them on AniSkip by the number of the show on MyAnimeList, which is found by the trackers of the title or by its name.
class SkipTimes(private val db: AppDatabase, private val aniList: AniListLookup) {
    private val http = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 8_000 } }

    // The episode asked for last, since changing its quality or server asks again.
    private var last: Pair<Long, SkipRanges?>? = null

    suspend fun of(place: ChapterPlace, lengthMs: Long): SkipRanges? {
        if (place.kind != Kind.Anime || lengthMs <= 0) return null
        last?.takeIf { it.first == place.id }?.let { return it.second }
        val found = quietLookup("the opening and the ending") {
            whichShow(place)?.let { (show, episode) -> ask(show, episode, lengthMs) }
        }
        last = place.id to found
        return found
    }

    // The show of the episode on MyAnimeList and its number there. Each season is a show of its own there, and counts from one.
    private suspend fun whichShow(place: ChapterPlace): Pair<Long, Int>? {
        val links = db.trackerLinks().ofTitles(listOf(place.titleId))
        val names = listOfNotNull(place.titleName, db.titles().nameOf(place.titleId))
        val rows = db.chapters().allOf(place.titleId)
        val seasons = ShowSeasons.of(db.trackerLinks().seasonsOf(place.titleId))
        val mine = rows.firstOrNull { it.id == place.id }?.season
        val season = seasons?.list?.firstOrNull { it.mark.season == mine }
        val number = (season?.within(place.number) ?: place.number).takeIf { it >= 1 && it % 1.0 == 0.0 }?.toInt()
        if (number == null) return null
        val entry = if (seasons == null) {
            aniList.linked(links) ?: aniList.find(names.distinct(), Kind.Anime)
        } else {
            // An episode in no season, such as a film among the extras, is no episode of the show.
            season ?: return null
            val own = links.filter { seasons.keyOf(it) == season.key }
            val called = seasonLookupNames(place.titleName, rows.map { it.season to it.seasonName })[mine]
            aniList.linked(own) ?: aniList.find(listOf(called ?: place.titleName), Kind.Anime)
        }
        return entry?.malId?.let { it to number }
    }

    private suspend fun ask(show: Long, episode: Int, lengthMs: Long): SkipRanges? {
        val kinds = listOf("op", "ed", "mixed-op", "mixed-ed").joinToString("&") { "types[]=$it" }
        val answer = http.get("$Api/$show/$episode?$kinds&episodeLength=${lengthMs / 1000}")
        if (!answer.status.isSuccess()) return null
        val rows = (Json.parseToJsonElement(answer.bodyAsText()).jsonObject["results"] as? JsonArray).orEmpty()
        val found = rows.mapNotNull { read(it as? JsonObject, lengthMs) }
        fun of(kind: String) = found.firstOrNull { it.first.endsWith(kind) }?.second
        val ranges = SkipRanges(of("op"), of("ed"))
        return ranges.takeIf { it.intro != null || it.outro != null }
    }

    private fun read(row: JsonObject?, lengthMs: Long): Pair<String, TimeRange>? {
        val kind = (row?.get("skipType") as? JsonPrimitive)?.contentOrNull ?: return null
        val span = row["interval"] as? JsonObject
        fun at(of: JsonObject?, key: String) =
            (of?.get(key) as? JsonPrimitive)?.doubleOrNull?.let { (it * 1000).toLong() }
        val from = at(span, "startTime") ?: return null
        val to = at(span, "endTime")?.coerceAtMost(lengthMs) ?: return null
        val length = at(row, "episodeLength") ?: lengthMs
        if (abs(length - lengthMs) > SameCutMs || to - from < ShortestMs) return null
        return kind to TimeRange(from, to)
    }
}
