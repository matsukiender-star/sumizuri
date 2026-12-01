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
        assertEquals(listOf("Romance", "Accion"), page.withoutAdult().picks.map { it.entry.title })
        assertEquals(listOf(false, true), listOf(isAdult(plain), isAdult(adult)))
    }
}
