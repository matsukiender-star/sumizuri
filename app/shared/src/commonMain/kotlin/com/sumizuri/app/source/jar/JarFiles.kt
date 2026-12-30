package com.sumizuri.app.source.jar

import com.notakari.hashiri.jar.Shelf
import com.sumizuri.app.data.text.nowMillis
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

// What the code of a source starts with when it is a file of its own instead of text.
private const val JarMark = "jar:"

// A file this new may belong to a source that is being installed right now, so it is not cleaned up yet.
private val Settling = 10.minutes

// The JAR files of the installed extensions, one for all sources of an extension, and their translated code, which makes the next start quick. Both run as code, so they stay in a folder only the app writes to.
class JarFiles(private val folder: Path, private val system: FileSystem = FileSystem.SYSTEM) : Shelf {
    private val ready = folder / "ready"

    // What a source keeps as its code. It stands for one version of the file at one address, signed by one key.
    fun codeOf(notes: JarNotes, version: Int): String =
        JarMark + "$version ${notes.signer} ${notes.address}".encodeUtf8().sha256().hex()

    suspend fun jar(code: String): ByteArray? = load(fileOf(code))

    suspend fun keep(code: String, bytes: ByteArray) = save(fileOf(code), bytes)

    override suspend fun read(name: String): ByteArray? = load(ready / fileName(name))

    override suspend fun write(name: String, bytes: ByteArray) = save(ready / fileName(name), bytes)

    // Removes what no installed source runs from any more.
    suspend fun clean(installed: List<InstalledSource>) = withContext(Dispatchers.IO) {
        val jars = installed.filter { it.engineKind == EngineKind.Jar }
        val wanted =
            jars.mapTo(HashSet()) { fileOf(it.code) } +
                jars.mapNotNull { JarNotes.of(it.extra)?.packageName }.map { ready / fileName(it) }
        val now = nowMillis()
        for (file in system.listOrNull(folder).orEmpty() + system.listOrNull(ready).orEmpty()) {
            val about = system.metadataOrNull(file) ?: continue
            if (!about.isRegularFile || file in wanted) continue
            if (now - (about.lastModifiedAtMillis ?: 0) > Settling.inWholeMilliseconds) {
                try {
                    system.delete(file)
                } catch (_: IOException) {
                    continue
                }
            }
        }
    }

    private suspend fun load(file: Path): ByteArray? = withContext(Dispatchers.IO) {
        try {
            system.read(file) { readByteArray() }
        } catch (_: IOException) {
            null
        }
    }

    // Written beside its place first, so a file that is cut short never takes it.
    private suspend fun save(file: Path, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val parent = checkNotNull(file.parent)
        system.createDirectories(parent)
        val fresh = parent / "${file.name}.${Random.nextInt(Int.MAX_VALUE)}.new"
        try {
            system.write(fresh) { write(bytes) }
            system.atomicMove(fresh, file)
        } finally {
            system.delete(fresh, mustExist = false)
        }
    }

    private fun fileOf(code: String): Path = folder / (fileName(code.removePrefix(JarMark)) + ".jar")

    private fun fileName(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.').ifEmpty {
        "extension"
    }
}

// The folder of the extensions of a profile, beside its database.
fun jarFolder(databasePath: String): Path {
    if (databasePath.isBlank()) return FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "sumizuri-extensions"
    val database = databasePath.toPath()
    val parent = database.parent ?: FileSystem.SYSTEM_TEMPORARY_DIRECTORY
    return parent / "extensions" / database.name.substringBeforeLast('.')
}
