package com.sumizuri.app.source.repo

import com.sumizuri.app.data.model.Kind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SourceCategoryTest {
    private fun installed(extra: String) = InstalledSource(
        id = "x",
        repoUrl = "https://repo",
        name = "X",
        lang = "es",
        kind = Kind.Manga,
        engineKind = EngineKind.Current,
        version = 1,
        iconUrl = "",
        baseUrl = "",
        code = "",
        extra = extra,
    )

    @Test
    fun decodeKeepsCategory() {
        val index = decodeRepoIndex(
            """{"repositoryName":"R","sources":[{"id":"manhwaweb","medium":"comics","category":"manhwa"}]}""",
            "https://repo/versioning.json",
        )
        val extra = Json.parseToJsonElement(index.sources.single().extra).jsonObject
        assertEquals("manhwa", extra["category"]?.jsonPrimitive?.content)
    }

    @Test
    fun unknownCategoryIsNone() {
        assertNull(categoryOf(installed("""{"category":"manhua"}""")))
        assertNull(categoryOf(installed("""{"hosts":["a.com"]}""")))
        assertNull(categoryOf(installed("")))
        assertEquals(SourceCategory.Manhwa, categoryOf(installed("""{"category":"manhwa"}""")))
    }

    @Test
    fun withCategoryKeepsOtherFields() {
        val added = Json.parseToJsonElement(withCategory("""{"hosts":["a.com"]}""", "anime")).jsonObject
        assertEquals("anime", added["category"]?.jsonPrimitive?.content)
        assertEquals("""["a.com"]""", added["hosts"].toString())
        val removed = Json.parseToJsonElement(withCategory(added.toString(), null)).jsonObject
        assertNull(removed["category"])
        assertEquals("""["a.com"]""", removed["hosts"].toString())
    }

    @Test
    fun orderAndKinds() {
        assertEquals(
            "manga manhwa comics scans general adult books fanfic lightnovels anime donghua dramas movies hentai".split(
                ' ',
            ),
            SourceCategory.entries.map { it.key },
        )
        val kinds = SourceCategory.entries.map { it.kind }
        assertEquals(List(6) { Kind.Manga } + List(3) { Kind.Novel } + List(5) { Kind.Anime }, kinds)
    }

    @Test
    fun categoryChangesOnlyWhatChanged() {
        val index = decodeRepoIndex(
            """{"sources":[{"id":"x","category":"manga"},{"id":"y","category":"anime"}]}""",
            "https://repo/versioning.json",
        )
        val moved = installed("""{"category":"general","hosts":["a.com"]}""")
        val same = installed("""{"category":"anime"}""").copy(id = "y")
        val otherRepo = installed("").copy(id = "x2", repoUrl = "https://other")
        val changed = borrowedCategories(listOf(moved, same, otherRepo), mapOf("https://repo" to index))
        assertEquals(listOf("x"), changed.map { it.id })
        assertEquals(SourceCategory.Manga, categoryOf(changed.single()))
        assertEquals("""["a.com"]""", Json.parseToJsonElement(changed.single().extra).jsonObject["hosts"].toString())
    }

    @Test
    fun categoryGoesOnTheFreshRow() {
        // The row was updated while the repos were asked: its new code and version stay, only the category comes from the check.
        val seen = installed("""{"category":"general"}""")
        val changed = seen.copy(extra = withCategory(seen.extra, "manga"))
        val fresh = installed("""{"category":"general","hosts":["b.com"]}""").copy(version = 2, code = "new")
        val saved = withCategoryFrom(fresh, changed)
        assertEquals(2, saved.version)
        assertEquals("new", saved.code)
        assertEquals(SourceCategory.Manga, categoryOf(saved))
        assertEquals("""["b.com"]""", Json.parseToJsonElement(saved.extra).jsonObject["hosts"].toString())
        assertNull(categoryOf(withCategoryFrom(fresh, seen.copy(extra = "{}"))))
    }

    @Test
    fun aSourceTakesTheFolderOfTheSameSourceInAnotherRepo() {
        val ours = decodeRepoIndex("""{"sources":[{"id":"x","category":"manhwa"}]}""", "https://suki/versioning.json")
        val official = decodeRepoIndex("""{"sources":[{"id":"x"},{"id":"z"}]}""", "https://official/versioning.json")
        val fromOfficial = installed("{}").copy(id = "x@o", repoUrl = "https://official")
        val unknown = installed("{}").copy(id = "z@o", repoUrl = "https://official")
        val sorted = installed("""{"category":"scans"}""").copy(id = "x@o2", repoUrl = "https://official")
        val got = borrowedCategories(
            listOf(fromOfficial, unknown, sorted),
            mapOf("https://suki" to ours, "https://official" to official),
        )
        // The one with no folder and the one with an old folder both take the folder of suki; the one no repo sorts stays as it is.
        assertEquals(listOf("x@o", "x@o2"), got.map { it.id })
        assertEquals(listOf(SourceCategory.Manhwa, SourceCategory.Manhwa), got.map { categoryOf(it) })
    }
}
