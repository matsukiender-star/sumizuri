package com.sumizuri.app.feature.browse.discover

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoverFilterTest {
    private fun source(id: String, rating: String? = null) = InstalledSource(
        id = id,
        repoUrl = "https://repo",
        name = id,
        lang = "es",
        kind = Kind.Manga,
        engineKind = EngineKind.Current,
        version = 1,
        iconUrl = "",
        baseUrl = "",
        code = "",
        extra = rating?.let { """{"contentRating":"$it"}""" } ?: "",
    )

    private fun pick(source: InstalledSource, name: String, vararg genres: String) =
        Pick(source, SourceEntry(url = "https://x/$name", title = name, genres = genres.toList()))

    @Test
    fun adultTitlesAndSourcesLeaveTheLists() {
        val plain = source("a", "mature")
        val adult = source("h", "adult")
        val page = FeedPage(
            listOf(
                pick(plain, "Romance", "Romance", "Drama"),
                pick(plain, "Tienda", "Adulto", "Drama"),
                pick(plain, "Smut", "SMUT"),
                pick(plain, "Mas", "+19"),
                pick(adult, "Algo", "Comedia"),
                pick(plain, "Accion", "Acción"),
            ),
        )
        assertEquals(listOf("Romance", "Accion"), page.shown(true, emptySet()).picks.map { it.entry.title })
        assertEquals(6, page.shown(false, emptySet()).picks.size)
    }

    @Test
    fun favoritesLeaveOutHiddenAndAdultSourcesAndSinkWithHiddenSuggestions() {
        val strip = listOf(source("a"), source("b"), source("c"), source("d"))
        val held = mapOf("a" to 5, "b" to 4, "c" to 3, "d" to 1)
        assertEquals(listOf("a", "c", "d"), favoritesOf(strip, held, emptySet(), setOf("b"), false, 3).map { it.id })
        // Three suggestions of a hidden leave it under c and d: 5 - 6 = -1.
        val hiddenTitles = (1..6).map { "a|https://x/$it" }.toSet()
        assertEquals(listOf("b", "c", "d"), favoritesOf(strip, held, hiddenTitles, emptySet(), false, 3).map { it.id })
        val withAdult = listOf(source("h", "adult"), source("a"))
        assertEquals(listOf("a"), favoritesOf(withAdult, emptyMap(), emptySet(), emptySet(), true, 3).map { it.id })
    }

    @Test
    fun hiddenSuggestionsLeaveTheLists() {
        val a = source("a")
        val page = FeedPage(listOf(pick(a, "Uno"), pick(a, "Dos")))
        assertEquals(listOf("Dos"), page.shown(false, setOf("a|https://x/Uno")).picks.map { it.entry.title })
    }
}
