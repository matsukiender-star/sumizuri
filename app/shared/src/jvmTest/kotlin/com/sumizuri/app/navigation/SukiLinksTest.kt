package com.sumizuri.app.navigation

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import io.ktor.http.Url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SukiLinksTest {
    private fun installed(id: String, repo: String?) = InstalledSource(
        id = id,
        repoUrl = repo,
        name = id,
        lang = "es",
        kind = Kind.Manga,
        engineKind = EngineKind.Current,
        version = 1,
        iconUrl = "",
        baseUrl = "",
        code = "",
    )

    private fun read(link: String): EntryLink? {
        SukiLinks.entryTaken()
        SukiLinks.open(Url(link))
        return SukiLinks.openEntry.value
    }

    @Test
    fun aLinkGoesAndComesBackWithTheIdOfItsRepo() {
        val source = installed("olympus@3f2a", "https://repo/")
        val link = SukiLinks.entryLink(source, "/series/solo leveling?x=1&y=2", "Solo Leveling")
        assertTrue(link.startsWith("sumizuri://entry?s=olympus&"))
        assertEquals(
            EntryLink("olympus", "/series/solo leveling?x=1&y=2", "Solo Leveling", "https://repo/"),
            read(link),
        )
    }

    @Test
    fun anOldLinkWithTheCodeOfItsRepoIsReadWithout() {
        assertEquals("olympus", read("sumizuri://entry?s=olympus%403f2a&u=%2Fa")?.source)
    }

    @Test
    fun theSourceOfTheSameRepoComesFirstAndAnotherRepoAfter() {
        val other = installed("olympus", "https://other")
        val same = installed("olympus@3f2a", "https://repo")
        val link = EntryLink("olympus", "/a", "", "https://repo/")
        assertEquals(same, sourceFor(listOf(other, same), link))
        assertEquals(other, sourceFor(listOf(other), link))
        assertNull(sourceFor(listOf(installed("kumanga", "https://repo")), link))
    }

    @Test
    fun aRepoWithItsVersioningFileOrASlashIsTheSameRepo() {
        assertTrue(sameRepo("https://raw/suki-es/versioning.json", "https://raw/suki-es/"))
        assertFalse(sameRepo("https://raw/suki-es", "https://raw/suki"))
        assertFalse(sameRepo(null, "https://raw/suki"))
    }

    @Test
    fun onlyALinkPastedWholeOpens() {
        val link = "sumizuri://entry?s=olympus&u=%2Fa"
        assertTrue(SukiLinks.openPasted("", link))
        assertFalse(SukiLinks.openPasted(link.dropLast(1), link))
        assertFalse(SukiLinks.openPasted("", "sumizuri://add-repo?url=https%3A%2F%2Frepo"))
        SukiLinks.entryTaken()
    }
}
