package com.sumizuri.app.feature.player

import com.sumizuri.app.core.log.AppLog
import com.sumizuri.app.core.quietly
import com.sumizuri.app.data.anilist.SkipTimes
import com.sumizuri.app.data.download.Downloader
import com.sumizuri.app.data.elsewhere.ElsewhereMode
import com.sumizuri.app.data.elsewhere.ElsewhereState
import com.sumizuri.app.data.elsewhere.OtherSources
import com.sumizuri.app.data.elsewhere.OtherTitle
import com.sumizuri.app.data.library.LibraryRepository
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.data.model.player.PlayerPrefs
import com.sumizuri.app.data.settings.PlayerPrefsRepository
import com.sumizuri.app.data.settings.ReaderSettingsRepository
import com.sumizuri.app.data.sources.SourceRepository
import com.sumizuri.app.data.text.nowMillis
import com.sumizuri.app.playback.PlayerEngine
import com.sumizuri.app.playback.PlayerProblem
import com.sumizuri.app.playback.PlayerTrack
import com.sumizuri.app.playback.hls.withStreamKeys
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.reader_chapter_gone
import com.sumizuri.app.source.SourceManager
import com.sumizuri.app.source.browser.ChallengeSolver
import com.sumizuri.app.source.model.SourceVideo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

// The episode list, the videos and the one that plays, behind the screen of the player. It opens episodes in place, picks the video the person likes, plays it from where it was left, keeps the place, starts again quietly when the connection drops, and goes on to the next episode when one ends.
internal class PlayerSession(
    private val engine: PlayerEngine,
    private val scope: CoroutineScope,
    private val library: LibraryRepository,
    private val sources: SourceRepository,
    private val manager: SourceManager,
    private val solver: ChallengeSolver,
    private val prefsRepository: PlayerPrefsRepository,
    private val reading: ReaderSettingsRepository,
    private val downloads: Downloader,
    others: OtherSources,
    times: SkipTimes,
) {
    private val mutable = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = mutable
    val log = PlaybackLog()

    private val elsewhere = PlayerElsewhere(others, log)
    private val markers = EpisodeMarkers(engine, scope, mutable, times, log, ::nextEpisode)
    private val progress = EpisodeProgress(engine, library)
    private var ownName: String? = null
    private var place: ChapterPlace? = null
    private var currentId = 0L
    private var generation = 0
    private var recovering = false
    private var disposed = false
    private val retries = RetryBudget()
    private val servers = ServerFallback()
    private var extraSubtitles = emptyList<PlayerTrack>()

    // Reads the choices, starts watching the engine and opens the episode.
    fun start(chapterId: Long) {
        scope.launch {
            mutable.update { it.copy(prefs = prefsRepository.prefs.first()) }
            launch { prefsRepository.prefs.collect { saved -> mutable.update { it.copy(prefs = saved) } } }
            watch()
            open(chapterId)
        }
    }

    // Changes the choices of the person, which are kept.
    fun updatePrefs(change: (PlayerPrefs) -> PlayerPrefs) {
        scope.launch { prefsRepository.update(change) }
    }

    fun nextEpisode() {
        val now = mutable.value
        now.episodes.getOrNull(now.index + 1)?.let { openEpisode(it.id) }
    }

    fun previousEpisode() {
        val now = mutable.value
        now.episodes.getOrNull(now.index - 1)?.let { openEpisode(it.id) }
    }

    fun openEpisode(id: Long) {
        if (id != currentId) scope.launch { open(id) }
    }

    fun retry() {
        place?.let(elsewhere::forget)
        scope.launch { open(currentId) }
    }

    // Looks for the episode on the other sources because the person asked for it, or plays it from a match they picked.
    fun lookElsewhere() {
        val failure = mutable.value.failure ?: return
        val here = place ?: return
        scope.launch { look(here, ++generation, failure) }
    }

    fun pickElsewhere(picked: OtherTitle) {
        val before = mutable.value
        val here = place ?: return
        val mine = ++generation
        scope.launch {
            showLooking()
            val found = elsewhere.pick(here, picked)
            if (mine != generation) return@launch
            if (found != null) return@launch playFrom(found, mine)
            fail(before.failure ?: PlayerFailure(FailureKind.NoVideos), before.elsewhere.without(picked))
        }
    }

    // Opens the site for a person to pass the bot check, then asks for the videos again.
    fun solve() {
        val url = mutable.value.failure?.challengeUrl ?: return
        scope.launch {
            solver.solve(url)
            open(currentId)
        }
    }

    // Plays another of the videos of the episode from where this one is, and remembers its quality for the next episode.
    fun selectVideo(choice: SourceVideo) {
        if (choice == mutable.value.current) return
        val quality = choice.quality?.takeIf { it.isNotEmpty() }
        if (quality != null) scope.launch { prefsRepository.update { it.copy(preferredQuality = quality) } }
        val at = engine.state.value.positionMs
        val mine = ++generation
        recovering = false
        log.add("Switching to ${choice.quality ?: "another video"}")
        setPhase(PlayerPhase.Loading)
        scope.launch { play(choice, mine, startAt = at) }
    }

    // Plays the next video, and when asked, goes on to the next server by itself from now on when one does not start.
    fun tryAnotherVideo(always: Boolean = false) {
        if (always) updatePrefs { it.copy(autoNextServer = true) }
        val now = mutable.value
        val next = now.videos.indexOf(now.current) + 1
        now.videos.getOrNull(next)?.let(::selectVideo)
    }

    // Adds a subtitle file from the device to the video, which starts again at the same place with it, and turns it on.
    fun loadSubtitle(path: String, name: String) {
        val current = mutable.value.current ?: return
        val track = subtitleFileTrack(extraSubtitles.size, path, name)
        extraSubtitles = extraSubtitles + track
        val before = engine.state.value
        log.add("Subtitle file: $name")
        engine.open(mediaOf(current, extraSubtitles, mutable.value.playingName), before.positionMs, before.playing)
        scope.launch { engine.selectAddedSubtitle(before, name) }
    }

    // Keeps the place and lets go of what is watched. The engine is released by whoever made it.
    fun dispose() {
        generation++
        disposed = true
        val keep = snapshot()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { quietly { save(keep) } }
    }

    private suspend fun open(id: Long) {
        save(snapshot())
        val mine = ++generation
        recovering = false
        currentId = id
        retries.reset()
        servers.clear()
        elsewhere.start()
        extraSubtitles = emptyList()
        progress.start()
        markers.start()
        mutable.update { it.emptied() }
        // Another episode can be opened while this one waits, and then nothing of this one may show or play.
        val here = library.chapterPlace(id)
        val hidden = here?.let { reading.observe(it.titleId).first().incognito }
        if (mine != generation) return
        if (here == null) return fail(PlayerFailure(FailureKind.Source, note = Res.string.reader_chapter_gone))
        place = here
        progress.incognito = hidden == true
        refreshEpisodes(here.titleId)
        if (mine != generation) return
        val now = mutable.value
        log.add("Episode ${now.index + 1} of ${now.episodes.size}: ${here.name ?: here.number}\n    ${here.url}")
        // A saved episode plays from the device, with no source and no connection.
        val saved = downloads.savedVideo(here.titleId, id)
        if (mine != generation) return
        if (saved != null) {
            log.add("Playing the saved copy")
            mutable.update { it.copy(videos = listOf(saved)) }
            return play(saved, mine)
        }
        ownName = sources.find(here.sourceId)?.name
        // A title whose own source failed a moment ago goes on where it was watched since.
        val other = elsewhere.goOn(here)
        if (mine != generation) return
        if (other != null) return playFrom(other, mine)
        askOwn(here, mine)
    }

    // Asks the own source of the title for the videos of the episode.
    private suspend fun askOwn(here: ChapterPlace, mine: Int) {
        elsewhere.ownAsked = true
        val listed = askSource(here, sources, manager, log)
        if (mine != generation) return
        when (listed) {
            is Listed.Failed -> giveUp(listed.failure, mine)
            is Listed.Videos -> playBest(listed.videos, here.sourceId, mine)
        }
    }

    private suspend fun playFrom(other: OtherVideos, mine: Int) {
        servers.clear()
        mutable.update { it.copy(failure = null, elsewhere = elsewhere.shown(ownName)) }
        playBest(other.videos, other.from.installed.id, mine)
    }

    // Picks the video the person likes out of those a source listed, and plays it.
    private suspend fun playBest(listed: List<SourceVideo>, sourceId: String, mine: Int) {
        markAnime(listed, sourceId)
        val videos = withShiftedSubtitles(withStreamKeys(withQualities(listed, log)))
        if (mine != generation) return
        mutable.update { it.copy(videos = videos) }
        val choice = pickVideo(videos, mutable.value.prefs, log)
        if (choice != null) play(choice, mine) else giveUp(PlayerFailure(FailureKind.NoVideos), mine)
    }

    fun reloadEpisodes() {
        place?.let { scope.launch { refreshEpisodes(it.titleId) } }
    }

    // The chapters of the title in order, with the place of the open one in them.
    private suspend fun refreshEpisodes(titleId: Long) {
        val list = episodesOf(library, titleId, currentId)
        if (place?.titleId != titleId) return
        val index = list.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        mutable.update { it.copy(titleName = place?.titleName.orEmpty(), episodes = list, index = index) }
    }

    // Opens the video paused, waits for its length, goes to the place it was left, and plays. The place is the one given, or the one that was kept.
    private suspend fun play(choice: SourceVideo, mine: Int, startAt: Long? = null) {
        mutable.update { it.copy(current = choice) }
        log.add("Opening ${choice.quality ?: "video"}${startAt?.let { " at ${formatTime(it)}" } ?: ""}")
        val opened = nowMillis()
        engine.open(mediaOf(choice, extraSubtitles, mutable.value.playingName), 0, play = false)
        val ready = withTimeoutOrNull(StartTimeout) { engine.state.first { it.durationMs > 0 || it.problem != null } }
        if (mine != generation) return
        if (ready == null || ready.problem != null) {
            return failOrNextServer(choice, mine, startAt, notStarted(ready, log))
        }
        log.add("Video opened in ${nowMillis() - opened} ms, ${formatTime(ready.durationMs)} long")
        val kept = place?.position?.takeIf { mutable.value.prefs.resume }
        val at = startAt ?: kept?.let { PlaybackProgress.resume(it, ready.durationMs) }
        if (at != null && at > 0) {
            log.add("Resuming at ${formatTime(at)}")
            engine.seekTo(at)
        }
        choice.pairedAudio?.let { log.add("Sound: ${it.label}") }
        engine.play()
        log.add("Playing")
        setPhase(PlayerPhase.Ready)
        place?.let {
            elsewhere.onPlaying(it)
            markers.onPlaying(it)
        }
        if (startAt == null) engine.applyStart(mutable.value.prefs, log) { mine == generation }
    }

    // A video that did not start. When the person chose so, the next server opens in its place, and the failure shows only when none is left.
    private suspend fun failOrNextServer(failed: SourceVideo, mine: Int, startAt: Long?, failure: PlayerFailure) {
        val next = servers.next(failed, mutable.value.videos)?.takeIf { mutable.value.prefs.autoNextServer }
        if (failure.kind == FailureKind.EngineMissing) return fail(failure)
        if (next == null) return giveUp(failure, mine, started = startAt != null)
        log.add("Trying ${next.quality ?: "the next video"} instead", problem = true)
        play(next, mine, startAt)
    }

    // Watches the engine for what the session reacts to: the place to keep, the end of an episode, and errors.
    private fun watch() {
        scope.watchPlayer(
            engine,
            log,
            ready = { mutable.value.phase == PlayerPhase.Ready },
            lastSave = { progress.lastSave },
            onSave = { save(snapshot()) },
            onEnded = ::onCompleted,
            onProblem = { problem, message -> if (!recovering) onError(problem, message) },
        )
    }

    private suspend fun onError(problem: PlayerProblem, message: String) {
        log.add("Engine error: $message", problem = true)
        val position = engine.state.value.positionMs
        val network = PlayerErrors.isNetwork(message)
        if ((network || PlayerErrors.isGlitch(message)) && retries.take(position)) {
            val why = if (network) "Connection dropped" else "Playback stopped after a damaged piece"
            log.add("$why at ${formatTime(position)}: starting again from there", problem = true)
            scope.launch { recover(position) }
        } else {
            fail(failureOf(problem, message))
        }
    }

    // Opens the video again at the place it stopped, after a second.
    private suspend fun recover(at: Long) {
        val video = mutable.value.current ?: return
        recovering = true
        val mine = ++generation
        setPhase(PlayerPhase.Loading)
        try {
            delay(1.seconds)
            if (mine == generation) play(video, mine, startAt = at)
        } finally {
            // Another video that was opened meanwhile has a recovery of its own.
            if (mine == generation) recovering = false
        }
    }

    private suspend fun onCompleted() {
        val now = engine.state.value
        AppLog.info("player", "the video ended at ${now.positionMs} ms of ${now.durationMs} ms")
        if (brokeOff(now, log)) {
            // A stream no player can read is not tried again, since another start breaks the same way.
            val unreadable = now.message?.takeIf(PlayerErrors::isUnreadable)
            if (unreadable == null && retries.take(now.positionMs)) {
                scope.launch { recover(now.positionMs) }
            } else {
                fail(failureOf(PlayerProblem.Failed, unreadable ?: StoppedEarly))
            }
            return
        }
        log.add("Reached the end")
        save(Snapshot(now.durationMs, now.durationMs))
        val state = mutable.value
        if (state.prefs.autoNext && state.hasNext) {
            log.add("Starting the next episode")
            nextEpisode()
        }
    }

    private fun snapshot() = progress.snapshot()

    private suspend fun save(at: Snapshot) = progress.save(place, mutable.value, at)

    // The source gave no video that plays. One that was only used in the meantime makes room for the own one again. After that the other sources are looked through, unless the person wants to be asked or a bot check waits for them.
    private suspend fun giveUp(failure: PlayerFailure, mine: Int, started: Boolean = false) {
        val here = place ?: return fail(failure)
        if (!elsewhere.ownAsked && !started && elsewhere.from != null) {
            elsewhere.forget(here)
            showLooking()
            return askOwn(here, mine)
        }
        val way = elsewhere.wayFor(here, started)
        if (mine != generation) return
        if (way == ElsewhereMode.Auto && failure.challengeUrl == null) return look(here, mine, failure)
        fail(failure, ElsewhereState(canLook = way != ElsewhereMode.Off))
    }

    private suspend fun look(here: ChapterPlace, mine: Int, failure: PlayerFailure) {
        showLooking()
        val (found, offers) = elsewhere.look(here)
        if (mine != generation) return
        if (found != null) return playFrom(found, mine)
        fail(failure, ElsewhereState(offers = offers, foundNothing = offers.isEmpty()))
    }

    private fun showLooking() = mutable.update { it.emptied(ElsewhereState(looking = true)) }

    private fun fail(failure: PlayerFailure, elsewhere: ElsewhereState = ElsewhereState()) {
        if (disposed) return
        mutable.update { it.copy(phase = PlayerPhase.Failed, failure = failure, elsewhere = elsewhere) }
    }

    private fun setPhase(phase: PlayerPhase) {
        if (!disposed) mutable.update { it.copy(phase = phase) }
    }
}
