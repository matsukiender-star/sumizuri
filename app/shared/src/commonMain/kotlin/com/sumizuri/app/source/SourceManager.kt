package com.sumizuri.app.source

import com.notakari.hashiri.jar.JarBody
import com.notakari.hashiri.jar.JarOptions
import com.notakari.hashiri.runtime.SourceRuntime
import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.data.local.LocalSources
import com.sumizuri.app.source.browser.BrowserBroker
import com.sumizuri.app.source.browser.ChallengeSolver
import com.sumizuri.app.source.browser.isLowRamDevice
import com.sumizuri.app.source.browser.page.RenderPageFactory
import com.sumizuri.app.source.engine.ExtensionSource
import com.sumizuri.app.source.engine.open
import com.sumizuri.app.source.host.SourceHost
import com.sumizuri.app.source.host.net.HttpHost
import com.sumizuri.app.source.host.net.ImageHost
import com.sumizuri.app.source.host.net.siteEngine
import com.sumizuri.app.source.host.store.CookieStore
import com.sumizuri.app.source.host.store.HomeNetwork
import com.sumizuri.app.source.host.store.StorageHost
import com.sumizuri.app.source.host.store.StoredBrowserFirstFlag
import com.sumizuri.app.source.host.store.ValueStore
import com.sumizuri.app.source.jar.JarFiles
import com.sumizuri.app.source.jar.JarNotes
import com.sumizuri.app.source.jar.LazyPage
import com.sumizuri.app.source.jar.jarFolder
import com.sumizuri.app.source.jar.jarPictures
import com.sumizuri.app.source.jar.jarsRun
import com.sumizuri.app.source.repo.EngineKind
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.RepoClient
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// How long a call of a draft in the editor may take, shorter than for a real source, so a stuck test gives its answer soon.
private const val TestTimeoutMs = 30_000L

// The longest a source may take to start.
private val StartLimit = 45.seconds

// Starts each installed source once and keeps it running, so a page does not pay for it twice.
class SourceManager(
    pages: RenderPageFactory,
    private val values: ValueStore,
    private val cookies: CookieStore,
    // Opens a site in a window a person can see.
    private val opener: ChallengeSolver = ChallengeSolver {},
    // The files of the extensions in JARs.
    private val jars: JarFiles = JarFiles(jarFolder("")),
    // Finds an installed source by its id, for a page that names its source.
    private val find: suspend (String) -> InstalledSource? = { null },
    // Whether extensions in JARs may run.
    private val jarsOn: suspend () -> Boolean,
) {
    private class Running(val installed: InstalledSource, val source: ExtensionSource) {
        // Whether this is the source as it is installed now. The same version can come with other code, such as from another repo.
        fun runs(now: InstalledSource): Boolean = installed.version == now.version && installed.code == now.code &&
            installed.extra == now.extra && installed.baseUrl == now.baseUrl
    }

    // Suki: a device with little memory keeps one hidden page and one session.
    private val broker = if (isLowRamDevice()) {
        BrowserBroker(pages, maxPages = 1, maxSessions = 1)
    } else {
        BrowserBroker(pages)
    }
    private val lock = Mutex()
    private val windowLock = Mutex()

    // A bot check a person passes in a window they can see, one window at a time. The hidden browser then starts its pages again, so they carry what was passed.
    val solver = ChallengeSolver { url ->
        windowLock.withLock {
            opener.solve(url)
            broker.resetSessions()
        }
    }
    private val running = mutableMapOf<String, Running>()
    private val starts = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // The ids of the sources that are running, copied after every change so the performance overlay can read it from any thread.
    @Volatile
    var runningIds: List<String> = emptyList()
        private set

    // The running sources, copied after every change too, so a page of one never waits while another starts.
    @Volatile
    private var live: Map<String, ExtensionSource> = emptyMap()

    private fun tellRunning() {
        runningIds = running.keys.toList()
        live = running.mapValues { it.value.source }
    }

    // One network engine for every source, made the first time a source starts. Each source still has its own client with its own cookies, but they share the connections and the threads of this one, where each used to start a pool of its own. Made once even when pictures and sources ask for it at the same moment.
    private val sharedEngine = lazy { siteEngine() }

    private fun engine(): HttpClientEngine = sharedEngine.value

    // The repo reads go through their own client, which never needs the hidden browser.
    val repos = RepoClient(HttpHost(engine = engine()), jars, jarsOn)

    // Pictures of sites that put a bot check in front of them are loaded through the hidden browser.
    val images = ImageHost(broker, values, cookies, engine = ::engine, pages = ::pageOf)

    // Whether the person let a source reach the home network, where a media server may be.
    suspend fun mayReachHome(sourceId: String): Boolean = HomeNetwork.allowed(sourceId, values)

    // One page of a chapter from the source that has it, which is started first when it does not run.
    private suspend fun pageOf(page: LazyPage): ByteArray {
        val source = live[page.sourceId] ?: run {
            val installed =
                find(page.sourceId) ?: throw IllegalStateException("The source of this page is not installed")
            when (val opened = open(installed)) {
                is SourceResult.Ok -> opened.value as? ExtensionSource
                is SourceResult.Err -> throw IllegalStateException(opened.error.message)
            }
        }
        return checkNotNull(source) { "This source has no pages of its own" }.picture(page)
    }

    // The file of an extension, ready to start. It is fetched again when it is not on this device, such as after a restore.
    private suspend fun jarOf(installed: InstalledSource): JarBody? {
        if (installed.engineKind != EngineKind.Jar) return null
        check(jarsRun) { "This device is too old for extensions in JARs. They need Android 8 or newer." }
        val notes = checkNotNull(JarNotes.of(installed.extra)) { "It is not known where the file of this extension is" }
        val file = repos.jars.get(installed.name, installed.code, notes)
        return JarBody(file, setOf(notes.signer), JarOptions(jarPictures, jars))
    }

    // Gets the engine ready before the first source is opened, so that one does not wait for it. No site is asked for anything.
    suspend fun prepare() {
        val began = TimeSource.Monotonic.markNow()
        try {
            SourceRuntime.prepare()
            AppLog.info("sources", "the engine was ready in ${began.elapsedNow().inWholeMilliseconds} ms")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            AppLog.error("sources", "could not get the engine ready", error)
        }
    }

    suspend fun open(installed: InstalledSource): SourceResult<Source> = lock.withLock {
        // The sources of files on the device are built in, keep nothing between calls and need no engine.
        if (LocalSources.isLocal(
                installed.id,
            )
        ) {
            return@withLock SourceResult.Ok(LocalSources.open(installed.id))
        }
        if (installed.engineKind == EngineKind.Jar && !jarsOn()) {
            return@withLock SourceResult.Err(SourceError.JarsOff())
        }
        val current = running[installed.id]
        if (current != null && current.runs(installed)) return@withLock SourceResult.Ok(current.source)
        current?.source?.close()
        running.remove(installed.id)
        tellRunning()
        val began = TimeSource.Monotonic.markNow()
        try {
            val host = hostOf(installed, installed.id)
            host.storage.sealOld()
            val source =
                inTime {
                    ExtensionSource
                        .open(
                            runnable(installed),
                            host,
                            jar = jarOf(installed),
                        ).also { it.fillHeaders() }
                }
            running[installed.id] = Running(installed, source)
            tellRunning()
            AppLog.info(
                "sources",
                "started ${installed.id} version ${installed.version} in ${began.elapsedNow().inWholeMilliseconds} ms",
            )
            SourceResult.Ok(source)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            AppLog.error("sources", "could not start ${installed.id}", error)
            SourceResult.Err(SourceError.Script(error.message ?: "The source could not be started"))
        }
    }

    // Starts a source apart from the one who asked, as a script that never ends while it loads cannot be called off and would keep every other source from starting. One that starts after all, with nobody waiting for it any more, is closed again.
    private suspend fun inTime(start: suspend () -> ExtensionSource): ExtensionSource {
        val starting = starts.async { start() }
        var taken = false
        try {
            val source = withTimeoutOrNull(StartLimit) { starting.await() }
                ?: throw IllegalStateException("It did not start within ${StartLimit.inWholeSeconds} seconds")
            taken = true
            return source
        } finally {
            if (!taken) starts.launch { runCatching { starting.await() }.getOrNull()?.close() }
        }
    }

    // Starts a draft of a source for the editor to try, apart from the sources the app uses, so a test never replaces one of them. The script knows it is tested and tells what it finds, which the log keeps under the label. It shares the cookies and the saved values of the source it is a draft of. The caller closes it.
    suspend fun openTest(draft: InstalledSource, label: String): SourceResult<Source> = try {
        val source = ExtensionSource.open(runnable(draft), hostOf(draft, label), callTimeoutMs = TestTimeoutMs)
        SourceResult.Ok(source)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        AppLog.warn(label, "the draft could not be started, ${error.message}")
        SourceResult.Err(SourceError.Script(error.message ?: "The source could not be started"))
    }

    // What the engine gets for one source, with its own cookies, saved values and hosts.
    private fun hostOf(installed: InstalledSource, label: String) = SourceHost(
        http = HttpHost(
            engine = engine(),
            cookieStore = cookies,
            cookieScope = installed.id,
            allowedHosts = installed.allowedHosts(),
            kind = installed.kind,
            sourceId = installed.id,
            homeNetwork = { HomeNetwork.allowed(installed.id, values) },
        ),
        storage = StorageHost(installed.id, values, installed.secureSettingKeys()),
        broker = broker,
        label = label,
        solver = solver,
        browserFirst = StoredBrowserFirstFlag(installed.id, values),
    )

    // A source written for the old engine no longer runs. It has to be installed again from a repo of the current format.
    private fun runnable(installed: InstalledSource): InstalledSource {
        if (installed.engineKind ==
            EngineKind.Old
        ) {
            throw IllegalStateException(
                "${installed.name} was made for the old engine, which is gone. Install it again from a repo.",
            )
        }
        return installed
    }

    suspend fun close(id: String) = lock.withLock {
        running.remove(id)?.source?.close()
        tellRunning()
    }

    // Closes every extension in a JAR, for when they may not run any more.
    suspend fun closeJars() = lock.withLock {
        val jars = running.filterValues { it.installed.engineKind == EngineKind.Jar }
        if (jars.isEmpty()) return@withLock
        jars.forEach { (id, now) ->
            now.source.close()
            running.remove(id)
        }
        tellRunning()
    }

    // How many hidden browser pages are open now.
    suspend fun browserPages(): Int = broker.openPages()

    // Lets go of everything, for when the profile this manager belongs to is left.
    suspend fun shutdown() {
        lock.withLock {
            running.values.forEach { it.source.close() }
            running.clear()
            tellRunning()
        }
        broker.close()
        if (sharedEngine.isInitialized()) sharedEngine.value.close()
    }
}
