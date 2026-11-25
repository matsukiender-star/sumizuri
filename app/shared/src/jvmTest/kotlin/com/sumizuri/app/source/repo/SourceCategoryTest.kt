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
        val changed = categoryChanges(listOf(moved, same, otherRepo), index, "https://repo")
        assertEquals(listOf("x"), changed.map { it.id })
        assertEquals(SourceCategory.Manga, categoryOf(changed.single()))
        assertEquals("""["a.com"]""", Json.parseToJsonElement(changed.single().extra).jsonObject["hosts"].toString())
    }
}
