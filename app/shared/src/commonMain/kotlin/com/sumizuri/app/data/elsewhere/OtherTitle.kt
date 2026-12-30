package com.sumizuri.app.data.elsewhere

import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.elsewhere_ask
import com.sumizuri.app.shared.resources.elsewhere_auto
import com.sumizuri.app.shared.resources.elsewhere_off
import com.sumizuri.app.source.Source
import com.sumizuri.app.source.model.SourceChapter
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

// What happens when the source of a title gives no chapter: the other sources are searched by themselves, only when asked, or never.
enum class ElsewhereMode(val label: StringResource) {
    Auto(Res.string.elsewhere_auto),
    Ask(Res.string.elsewhere_ask),
    Off(Res.string.elsewhere_off),
}

// The same title on another source, kept so it needs no search the next time. One the person picked wins over the ones the app found.
@Serializable
data class OtherEntry(val source: String, val url: String, val name: String, val picked: Boolean = false)

// A title as another source has it, open and with its chapters paired to the saved ones.
class OtherTitle(
    val installed: InstalledSource,
    val source: Source,
    val entry: SourceEntry,
    private val chapters: Map<Long, SourceChapter>,
    // Whether it is the same title for certain, so its chapter opens with no question.
    val sure: Boolean,
    // How alike the two are, from 0 to 1.
    val fit: Double,
) {
    // The chapter there that is the same as a saved one, or null when it has none.
    fun chapter(id: Long): SourceChapter? = chapters[id]
}

// What a search came to: the match that is sure, or the ones to pick from.
class OtherFinds(val sure: OtherTitle?, val offers: List<OtherTitle>)

// Where a page stands with the other sources, as the reader and the player show it.
data class ElsewhereState(
    val looking: Boolean = false,
    // The source the chapter is read from in place of its own, and the name of its own.
    val from: String? = null,
    val instead: String? = null,
    // The matches to pick from, and whether a search can be started by hand or was made and found nothing.
    val offers: List<OtherTitle> = emptyList(),
    val canLook: Boolean = false,
    val foundNothing: Boolean = false,
) {
    fun without(other: OtherTitle): ElsewhereState = copy(looking = false, offers = offers - other)
}
