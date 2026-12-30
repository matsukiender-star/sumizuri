package com.sumizuri.app.feature.player

import com.sumizuri.app.data.elsewhere.ElsewhereMode
import com.sumizuri.app.data.elsewhere.ElsewhereState
import com.sumizuri.app.data.elsewhere.OtherSources
import com.sumizuri.app.data.elsewhere.OtherTitle
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.source.model.SourceVideo
import com.sumizuri.app.source.valueOrNull

// The videos of an episode as another source gives them.
internal class OtherVideos(val from: OtherTitle, val videos: List<SourceVideo>)

// The part of the player that finds an episode on another source when its own gives no video that starts. It remembers which sources were tried for the episode, so none is asked twice.
internal class PlayerElsewhere(private val others: OtherSources, private val log: PlaybackLog) {
    private val tried = HashSet<String>()
    private var byHand = false

    // The source the episode comes from now, or null while its own is used, and whether its own was asked already.
    var from: OtherTitle? = null
        private set
    var ownAsked = false

    fun start() {
        tried.clear()
        from = null
        byHand = false
        ownAsked = false
    }

    // Asking again by hand means the own source first.
    fun forget(here: ChapterPlace) = others.forgetLeaning(here.titleId)

    // Goes on where the title was watched a moment ago, when its own source failed then.
    suspend fun goOn(here: ChapterPlace): OtherVideos? = others.leaning(here)?.let { videosOf(here, it) }

    // Looks through the other sources until one that is sure has videos. The matches that are not sure come back to be picked from.
    suspend fun look(here: ChapterPlace): Pair<OtherVideos?, List<OtherTitle>> {
        log.add("Looking on the other sources...")
        while (true) {
            val finds = others.find(here, tried)
            val sure = finds.sure ?: return null to finds.offers
            videosOf(here, sure)?.let { return it to emptyList() }
        }
    }

    suspend fun pick(here: ChapterPlace, picked: OtherTitle): OtherVideos? {
        val found = videosOf(here, picked) ?: return null
        byHand = true
        return found
    }

    // The episode plays, so its source is asked first for the next ones too.
    suspend fun onPlaying(here: ChapterPlace) {
        from?.let { others.worked(here.titleId, it, byHand) }
    }

    // What to do about an episode that does not play. The search starts by itself only for one that never started, so a video that breaks off in the middle does not change under the person.
    suspend fun wayFor(here: ChapterPlace, started: Boolean): ElsewhereMode {
        val way = others.wayFor(here)
        return if (started && way == ElsewhereMode.Auto) ElsewhereMode.Ask else way
    }

    // The state the screen shows while an episode comes from another source.
    fun shown(own: String?): ElsewhereState = ElsewhereState(from = from?.installed?.name, instead = own)

    private suspend fun videosOf(here: ChapterPlace, found: OtherTitle): OtherVideos? {
        tried += found.installed.id
        val episode = found.chapter(here.id) ?: return null
        val videos = found.source
            .videos(episode)
            .valueOrNull()
            ?.takeIf { it.isNotEmpty() }
        log.add("${found.installed.name} has \"${found.entry.title}\" with ${videos?.size ?: 0} video(s)")
        if (videos == null) return null
        from = found
        byHand = false
        return OtherVideos(found, videos)
    }
}
