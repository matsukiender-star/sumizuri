package com.sumizuri.app.source.repo

import com.notakari.hashiri.net.HostRules
import com.notakari.hashiri.net.HttpRequest
import com.notakari.hashiri.net.HttpResponse
import com.notakari.hashiri.net.SourceHttp
import com.notakari.hashiri.net.SourceNetworkException
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.source.SourceError
import com.sumizuri.app.source.SourceResult
import com.sumizuri.app.source.host.FreshRules
import com.sumizuri.app.source.host.net.HttpHost
import com.sumizuri.app.source.host.net.SiteLog
import com.sumizuri.app.source.jar.JarException
import com.sumizuri.app.source.jar.JarFetch
import com.sumizuri.app.source.jar.JarFiles
import com.sumizuri.app.source.jar.JarNotes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8

// The folders the source tree of a repo sorts its sources into by kind.
private val RepoFolders = listOf("anime", "donghua", "drama", "western", "comics", "novels", "mixed")

// Fetches a repo's index and the code of its sources, always through the host's address checks.
class RepoClient(
    http: HttpHost,
    private val files: JarFiles,
    // Whether extensions in JARs may be listed and installed.
    private val jarsOn: suspend () -> Boolean,
) {
    private val http = SourceHttp("repos", http, HostRules(null), FreshRules, SiteLog("repos"))

    // The files of extensions in JARs, which are fetched once for all sources inside.
    val jars = JarFetch(this.http, files)

    private suspend fun read(address: String): HttpResponse = http.send(HttpRequest(address))

    // Each place the index of a repo may be is tried in turn.
    suspend fun fetchIndex(url: String): SourceResult<RepoIndex> = guarded {
        var first: Exception? = null
        for (address in indexPlaces(url)) {
            try {
                val page = http.load(HttpRequest(address))
                if (page.status !in 200..299) failure("The repo answered with status ${page.status}.")
                return@guarded withContext(Dispatchers.Default) {
                    jarIndex(page.body, address)?.also { if (!jarsOn()) throw Failure(SourceError.JarsOff(it.name)) }
                        ?: decodeRepoIndex(page.body.decodeToString(), address)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // The list was found, so no other place is tried.
                if ((error as? Failure)?.error is SourceError.JarsOff) throw error
                if (first == null) first = error
            }
        }
        throw first ?: Failure(SourceError.Network("The repo could not be read."))
    }

    // Gives the source with its code, ready to install. A file with a hash in the index must match it. The one installed before, if there is one, must be signed by the same key when it is an extension in a JAR.
    suspend fun fetchSource(
        source: RepoSource,
        repoUrl: String?,
        before: InstalledSource? = null,
    ): SourceResult<InstalledSource> = guarded {
        if (source.engineKind == EngineKind.Jar) return@guarded installed(source, repoUrl, fetchJar(source, before))
        val page = fetchFile(source)
        if (page.data.isBlank()) failure("${source.name}: the file is empty.")
        source.sha256?.let { expected ->
            if (!expected.equals(sha256(page.data), ignoreCase = true)) {
                failure("${source.name}: the file does not match the hash its repo gave, so it was not installed.")
            }
        }
        installed(source, repoUrl, page.data)
    }

    // Fetches the file of an extension unless it is here already, and gives what stands for it.
    private suspend fun fetchJar(source: RepoSource, before: InstalledSource?): String {
        if (!jarsOn()) throw Failure(SourceError.JarsOff())
        val notes = JarNotes.of(source.extra) ?: failure("${source.name}: its list does not say where its file is.")
        val known = before?.takeIf { it.engineKind == EngineKind.Jar }?.let { JarNotes.of(it.extra) }
        if (known != null && known.signer != notes.signer) {
            failure(
                "${source.name}: this version is signed by another key than the one you have. Remove it first if you trust the new one.",
            )
        }
        val code = files.codeOf(notes, source.version)
        jars.get(source.name, code, notes)
        return code
    }

    private fun installed(source: RepoSource, repoUrl: String?, code: String) = InstalledSource(
        id = source.id,
        repoUrl = repoUrl,
        name = source.name,
        lang = source.lang,
        kind = source.kind,
        engineKind = source.engineKind,
        version = source.version,
        iconUrl = source.iconUrl,
        baseUrl = source.baseUrl,
        code = code,
        extra = source.extra,
    )

    // The file of a source where the repo keeps it. A published repo has each source in a folder named for it, and the source tree of a repo, such as on GitHub, has it one folder deeper by its kind, so those folders are tried when the first place has nothing.
    private suspend fun fetchFile(source: RepoSource): HttpResponse {
        val first = read(source.fileUrl)
        if (first.status in 200..299) return first
        // The folder is named for the file, which the two halves of a source that serves both share.
        val folder = source.fileUrl.removeSuffix("/index.js").substringAfterLast('/')
        val root = source.fileUrl.removeSuffix("/$folder/index.js")
        val folders = when (source.kind) {
            Kind.Anime -> listOf("anime", "donghua", "drama", "western")
            Kind.Novel -> listOf("novels", "mixed")
            else -> listOf("comics", "mixed")
        } + RepoFolders
        for (kindFolder in folders.distinct()) {
            val page = try {
                read("$root/$kindFolder/$folder/index.js")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                continue
            }
            if (page.status in 200..299) return page
        }
        failure("${source.name}: the file answered with status ${first.status}.")
    }

    private fun sha256(text: String): String = text.encodeUtf8().sha256().hex()

    private class Failure(val error: SourceError) : Exception(error.message)

    private fun failure(message: String): Nothing = throw Failure(SourceError.Network(message))

    private suspend fun <T> guarded(block: suspend () -> T): SourceResult<T> = try {
        SourceResult.Ok(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Failure) {
        SourceResult.Err(error.error)
    } catch (error: JarException) {
        SourceResult.Err(SourceError.Network(error.message ?: "The extension could not be fetched"))
    } catch (error: RepoFormatException) {
        SourceResult.Err(SourceError.Parse(error.message ?: "Not a valid repo index"))
    } catch (error: SourceNetworkException) {
        SourceResult.Err(SourceError.Network(error.message ?: "Could not fetch it"))
    }
}
