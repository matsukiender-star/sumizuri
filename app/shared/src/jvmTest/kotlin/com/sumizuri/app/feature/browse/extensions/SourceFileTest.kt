package com.sumizuri.app.feature.browse.extensions

import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SourceFileTest {
    private val code = "// my source\nclass Source {}\n"
    private val own = InstalledSource(
        id = "local:mi-fuente", repoUrl = null, name = "Mi \"fuente\"\u2028ñ\nx", lang = "es", kind = Kind.Anime,
        engineKind = EngineKind.Current, version = 3, iconUrl = "https://a.example/i.png", baseUrl = "https://a.example",
        code = code, extra = """{"hosts":["a.example"]}""",
    )

    @Test
    fun comesBackTheSame() {
        val text = sourceFileText(own)
        assertFalse('\u2028' in text)
        val back = readSourceFile(text, "otro.js")
        assertEquals(
            ImportSourceState(own.name, own.lang, own.baseUrl, own.iconUrl, own.kind, own.code, own.extra),
            back,
        )
    }

    @Test
    fun aPlainFileIsAllCode() {
        assertEquals(ImportSourceState(name = "mia", code = code), readSourceFile(code, "mia.js"))
        assertEquals("", readSourceFile(code, "index.js").name)
        val broken = "// sumizuri-source {no\n$code"
        assertEquals(ImportSourceState(name = "mia", code = broken), readSourceFile(broken, "mia.js"))
    }

    @Test
    fun onlyOwnSourcesGoOut() {
        assertTrue(own.isOwn)
        assertFalse(own.copy(repoUrl = "https://repo.example").isOwn)
        assertFalse(own.copy(engineKind = EngineKind.Jar).isOwn)
    }

    @Test
    fun fileNamesAreSafe() {
        assertEquals("a-b.js", sourceFileName("../a/b"))
        assertEquals("source.js", sourceFileName(" ... "))
    }
}
