package com.sumizuri.app.ui.kit.image

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.map.Mapper
import coil3.request.Options
import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.core.quietly
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.data.storage.DownloadRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import kotlin.concurrent.Volatile

// Suki: the covers of the library kept as files on the device, so they show without a connection and after the cache of pictures is cleared. Each is named by the sha1 of its address, and the address of the title is never changed, so syncing never sends a path of this device.
// ponytail: covers of titles taken out of the library stay in the folder; clear them when someone asks for the room.
object LibraryCovers {
    const val Key = "suki.keepLibraryCovers"

    @Volatile private var folder: Path? = null

    @Volatile private var kept: Set<String> = emptySet()

    private fun nameOf(url: String) = url.encodeUtf8().sha1().hex()

    // The file of a cover already kept, or null to read it as usual.
    fun local(url: String): String? {
        val at = folder ?: return null
        val name = nameOf(url)
        return if (name in kept) (at / name).toString() else null
    }

    // While the setting is on, keeps a file for each cover of the library, and one more when a title comes in or its cover changes.
    suspend fun keep(container: AppContainer, loader: ImageLoader, context: PlatformContext) {
        combine(container.settings.flag(Key, false), container.database.titles().observeLibrary(), ::Pair)
            .collectLatest { (on, titles) ->
                if (!on) {
                    folder = null
                    kept = emptySet()
                    return@collectLatest
                }
                val at = folderOf(container.databasePath)
                withContext(Dispatchers.IO) {
                    FileSystem.SYSTEM.createDirectories(at)
                    kept = FileSystem.SYSTEM.list(at).mapTo(HashSet()) { it.name }
                }
                folder = at
                var added = 0
                for (title in titles) {
                    val url = title.coverUrl?.takeIf { it.startsWith("http") } ?: continue
                    val name = nameOf(url)
                    if (name in kept) continue
                    val referer = SourceReferers.of(title.sourceId)
                    val extra =
                        SourceReferers.headersOf(title.sourceId) +
                            (referer?.let { mapOf("Referer" to it) } ?: emptyMap())
                    loader.execute(buildImageRequest(context, url, extra))
                    val saved = withContext(Dispatchers.IO) { copyOut(loader, url, at / name) }
                    if (saved) {
                        kept = kept + name
                        added++
                    }
                }
                if (added > 0) AppLog.info("Library covers", "kept $added more covers in $at")
            }
    }

    private fun copyOut(loader: ImageLoader, url: String, to: Path): Boolean {
        val snapshot = loader.diskCache?.openSnapshot(url) ?: return false
        return try {
            val part = "$to.part".toPath()
            FileSystem.SYSTEM.source(snapshot.data).buffer().use { from ->
                FileSystem.SYSTEM
                    .sink(part)
                    .buffer()
                    .use { it.writeAll(from) }
            }
            FileSystem.SYSTEM.atomicMove(part, to)
            true
        } catch (_: Exception) {
            quietly { FileSystem.SYSTEM.delete("$to.part".toPath()) }
            false
        } finally {
            snapshot.close()
        }
    }

    // Beside the downloads, in the place chosen for them, one folder for each profile.
    private fun folderOf(databasePath: String): Path {
        if (databasePath.isBlank()) return FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "sumizuri-library-covers"
        val database = databasePath.toPath()
        val parent = DownloadRoot.base() ?: database.parent ?: FileSystem.SYSTEM_TEMPORARY_DIRECTORY
        return parent / "library-covers" / database.name.substringBeforeLast('.')
    }
}

// Sends a cover the device keeps to its file, before the network is asked.
class LibraryCoverMapper : Mapper<String, String> {
    override fun map(data: String, options: Options): String? =
        if (data.startsWith("http")) LibraryCovers.local(data) else null
}
