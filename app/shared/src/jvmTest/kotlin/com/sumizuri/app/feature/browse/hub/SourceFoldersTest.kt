package com.sumizuri.app.feature.browse.hub

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.SourceCategory
import kotlin.test.Test
import kotlin.test.assertEquals

class SourceFoldersTest {
    private fun source(id: String, category: String? = null, name: String = id) = InstalledSource(
        id = id,
        repoUrl = "https://repo",
        name = name,
        lang = "es",
        kind = Kind.Manga,
        engineKind = EngineKind.Current,
        version = 1,
        iconUrl = "",
        baseUrl = "",
        code = "",
        extra = category?.let { """{"category":"$it"}""" } ?: "",
    )

    private val favoritas = OwnFolder("x", "Favoritas")

    @Test
    fun factoryByDefault() {
        assertEquals(FolderKey.Factory(SourceCategory.Manhwa), folderOf(source("a", "manhwa"), emptyList(), emptyMap()))
    }

    @Test
    fun movedWins() {
        assertEquals(FolderKey.Own("x"), folderOf(source("a", "manhwa"), listOf(favoritas), mapOf("a" to "own:x")))
        assertEquals(
            FolderKey.Factory(SourceCategory.Scans),
            folderOf(source("a", "manhwa"), emptyList(), mapOf("a" to "cat:scans")),
        )
    }

    @Test
    fun deletedOwnFolderGoesBack() {
        assertEquals(
            FolderKey.Factory(SourceCategory.Manhwa),
            folderOf(source("a", "manhwa"), emptyList(), mapOf("a" to "own:x")),
        )
    }

    @Test
    fun noCategoryIsNone() {
        assertEquals(FolderKey.None, folderOf(source("a"), emptyList(), emptyMap()))
        assertEquals(FolderKey.None, folderOf(source("a", "manhua"), emptyList(), mapOf("a" to "cat:manhua")))
    }

    @Test
    fun emptyFactoryHiddenOwnShown() {
        val folders = foldersOf(listOf(source("a", "manga")), listOf(favoritas), emptyMap())
        assertEquals(listOf(FolderKey.Factory(SourceCategory.Manga), FolderKey.Own("x")), folders.map { it.key })
        assertEquals(emptyList(), folders.last().sources)
        assertEquals("Favoritas", folders.last().name)
    }

    @Test
    fun uninstalledMovedIgnored() {
        val folders = foldersOf(
            listOf(source("a", "manga")),
            emptyList(),
            mapOf(
                "gone" to "own:x",
                "gone2" to "cat:anime",
            ),
        )
        assertEquals(listOf(FolderKey.Factory(SourceCategory.Manga)), folders.map { it.key })
        assertEquals(1, folders.sumOf { it.sources.size })
    }

    @Test
    fun orderIsTableThenOwnThenNone() {
        val shown = listOf(source("n"), source("h", "hentai"), source("m", "manga"), source("o", "manga"))
        val own = listOf(OwnFolder("z", "Zeta"), OwnFolder("b", "Beta"))
        val folders = foldersOf(shown, own, mapOf("o" to "own:z"))
        assertEquals(
            listOf(
                FolderKey.Factory(SourceCategory.Manga),
                FolderKey.Factory(SourceCategory.Hentai),
                FolderKey.Own("b"),
                FolderKey.Own("z"),
                FolderKey.None,
            ),
            folders.map { it.key },
        )
    }

    @Test
    fun everySourceLandsInOneFolderByName() {
        val shown = listOf(source("b", "manga", "Beta"), source("a", "manga", "alfa"), source("c"))
        val folders = foldersOf(shown, emptyList(), emptyMap())
        assertEquals(3, folders.sumOf { it.sources.size })
        assertEquals(listOf("alfa", "Beta"), folders.first().sources.map { it.name })
    }

    @Test
    fun keysRoundTrip() {
        for (key in listOf(FolderKey.Factory(SourceCategory.Dramas), FolderKey.Own("abc"))) {
            assertEquals(key, folderKeyOf(key.text()))
        }
    }

    @Test
    fun movingBackToFactoryClearsEntry() {
        val factory = FolderKey.Factory(SourceCategory.Manhwa)
        val away = moved(emptyMap(), "a", FolderKey.Own("x"), factory)
        assertEquals(mapOf("a" to "own:x"), away)
        assertEquals(emptyMap(), moved(away, "a", factory, factory))
        assertEquals(mapOf("a" to "cat:scans"), moved(away, "a", FolderKey.Factory(SourceCategory.Scans), factory))
    }

    @Test
    fun deletingAFolderForgetsWhatWasMovedThere() {
        val after = withoutFolder(mapOf("a" to "own:x", "b" to "own:y", "c" to "cat:anime"), "x")
        assertEquals(mapOf("b" to "own:y", "c" to "cat:anime"), after)
    }

    @Test
    fun noFolderIsAChoiceOnlyWhenTheRepoGivesNone() {
        val plain = moveChoices(source("a"), listOf(favoritas)).map { it.first }
        assertEquals(FolderKey.None, plain.last())
        assertEquals(FolderKey.Own("x"), plain[plain.size - 2])
        val given = moveChoices(source("b", "manhwa"), listOf(favoritas)).map { it.first }
        assertEquals(false, FolderKey.None in given)
        assertEquals(SourceCategory.entries.count { it.kind == Kind.Manga } + 1, given.size)
    }
}
