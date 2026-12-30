package com.sumizuri.app.feature.reader

import com.sumizuri.app.data.elsewhere.ElsewhereMode
import com.sumizuri.app.data.elsewhere.ElsewhereState
import com.sumizuri.app.data.elsewhere.OtherSources
import com.sumizuri.app.data.elsewhere.OtherTitle
import com.sumizuri.app.data.model.ChapterPlace
import com.sumizuri.app.source.repo.pictureHeaders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

// The part of the reader that reads a chapter from another source when its own gives none.
internal class ReaderElsewhere(
    private val others: OtherSources,
    private val state: MutableStateFlow<ReaderState>,
    private val show: suspend (ChapterPlace, List<ReaderPage>, Map<String, String>) -> Unit,
) {
    // The title on the source it is read from now, or null while its own source is used.
    var reading: OtherTitle? = null
        private set

    // The name of the own source, to say which one did not answer.
    var ownName: String? = null

    fun start() {
        reading = null
        ownName = null
    }

    // The pages of another chapter of the title from the same source.
    suspend fun pagesOf(from: OtherTitle, here: ChapterPlace): ChapterLoad? =
        from.chapter(here.id)?.let { loadChapterPages(from.source, it.url, here.kind, from.installed.id) }

    // Goes on where the title was read a moment ago, when its own source failed then.
    suspend fun goOn(here: ChapterPlace): Boolean = others.leaning(here)?.let { showFrom(here, it) } == true

    // The own source gave no chapter. Unless the person wants to be asked, the other sources are looked through at once. A chapter that is held back stays closed, and a bot check is for the person to pass.
    suspend fun giveUp(here: ChapterPlace, message: ReaderMessage, challengeUrl: String? = null) {
        val way = others.wayFor(here, locked = message is ReaderMessage.Locked)
        if (way == ElsewhereMode.Auto && challengeUrl == null) return look(here, message, null)
        fail(message, challengeUrl, ElsewhereState(canLook = way != ElsewhereMode.Off))
    }

    // Looks through the other sources. With no sure match the reason the own source gave shows, with the matches to pick from under it.
    suspend fun look(here: ChapterPlace, message: ReaderMessage, challengeUrl: String?) {
        showLooking()
        val tried = HashSet<String>()
        while (true) {
            val finds = others.find(here, tried)
            val sure = finds.sure
                ?: return fail(
                    message,
                    challengeUrl,
                    ElsewhereState(offers = finds.offers, foundNothing = finds.offers.isEmpty()),
                )
            if (showFrom(here, sure)) return
            tried += sure.installed.id
        }
    }

    // Reads from a match the person picked, which is kept as the first choice for the title.
    suspend fun pick(here: ChapterPlace, picked: OtherTitle) {
        val before = state.value
        showLooking()
        if (showFrom(here, picked, byHand = true)) return
        state.update {
            it.copy(loading = false, message = before.message, elsewhere = before.elsewhere.without(picked))
        }
    }

    private fun showLooking() = state.update {
        it.copy(loading = true, message = null, challengeUrl = null, elsewhere = ElsewhereState(looking = true))
    }

    private fun fail(message: ReaderMessage, challengeUrl: String?, elsewhere: ElsewhereState) = state.update {
        it.copy(loading = false, message = message, challengeUrl = challengeUrl, elsewhere = elsewhere)
    }

    // Shows the chapter as another source has it. False when that one gives no pages either.
    private suspend fun showFrom(here: ChapterPlace, found: OtherTitle, byHand: Boolean = false): Boolean {
        val shown = (pagesOf(found, here) as? ChapterLoad.Pages)?.pages ?: return false
        reading = found
        others.worked(here.titleId, found, byHand)
        state.update { it.copy(elsewhere = ElsewhereState(from = found.installed.name, instead = ownName)) }
        show(here, shown, pictureHeaders(found.installed, shown.firstNotNullOfOrNull { it.imageUrl }))
        return true
    }
}
