package com.sumizuri.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.feature.settings.SettingsTarget
import com.sumizuri.app.source.model.SourceEntry
import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.originId
import com.sumizuri.app.source.repo.originIdOf
import io.ktor.http.Url
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

// Suki: a title someone shared, as the id its repo gave the source, its address there, its name to show while it loads, and the repo the source comes from.
data class EntryLink(val source: String, val url: String, val name: String, val repo: String?)

// Suki: links that share a title with another person, such as sumizuri://entry?s=<source>&u=<address>&n=<name>&r=<repo>. Unlike sumizuri://title?id=, which is a title of this library, they hold what any copy of the app needs to find the title.
object SukiLinks {
    private val entry = MutableStateFlow<EntryLink?>(null)

    // The shared title a link asked to open, until the app has opened it.
    val openEntry: StateFlow<EntryLink?> = entry

    fun entryTaken() {
        entry.value = null
    }

    private val homePairing = MutableStateFlow<String?>(null)

    // A sumizuri://homepair code to link with a home computer, until the person said yes or no. It holds a secret, so it is never logged.
    val homePair: StateFlow<String?> = homePairing

    fun openHomePair(link: String): Boolean {
        homePairing.value = link.trim()
        return true
    }

    fun homePairTaken() {
        homePairing.value = null
    }

    // Reads a sumizuri://entry link. Gives false when it lacks the source or the address. A link made before may name the source with the code of its repo after it, which is dropped.
    fun open(url: Url): Boolean {
        val source = url.parameters["s"]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let(::originIdOf) ?: return false
        val address = url.parameters["u"]?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val repo = url.parameters["r"]?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        entry.value = EntryLink(source, address, url.parameters["n"].orEmpty(), repo)
        return true
    }

    // A shared link pasted whole in a search opens what it shares. Typed by hand it is searched, so a link half written never opens.
    fun openPasted(before: String, after: String): Boolean = after.length - before.length > 1 &&
        after.trim().startsWith("${AppLinks.Scheme}://entry", ignoreCase = true) &&
        AppLinks.open(after)

    // The link that shares a title of a source. It names the source by the id its repo gave it, the same in every copy of the app, and not by the id it is installed under here.
    fun entryLink(source: InstalledSource, url: String, name: String): String = buildString {
        append("${AppLinks.Scheme}://entry?s=").append(source.originId.encodeURLParameter())
        append("&u=").append(url.encodeURLParameter())
        if (name.isNotBlank()) append("&n=").append(name.encodeURLParameter())
        if (!source.repoUrl.isNullOrBlank()) append("&r=").append(source.repoUrl.encodeURLParameter())
    }

    // The link that shares a saved title, or null when its source is not installed, such as a title read from a file.
    suspend fun savedLink(container: AppContainer, titleId: Long): String? {
        val origin = container.library.origin(titleId) ?: return null
        val source = container.sources.installed
            .first()
            .firstOrNull { it.id == origin.sourceId } ?: return null
        return entryLink(source, origin.externalId, container.library.nameOf(titleId))
    }
}

// Suki: the installed source a link asks for, the one from the repo it names, or else one of the same id from another repo.
internal fun sourceFor(installed: List<InstalledSource>, link: EntryLink): InstalledSource? {
    val same = installed.filter { it.originId == link.source }
    return same.firstOrNull { sameRepo(it.repoUrl, link.repo) } ?: same.firstOrNull()
}

// Suki: two addresses are the same repo when they differ only in a slash at the end or in naming its versioning.json, which is read for both.
internal fun sameRepo(a: String?, b: String?): Boolean = a != null && b != null && a.repoKey() == b.repoKey()

private fun String.repoKey(): String = trimEnd('/').removeSuffix("/versioning.json").trimEnd('/')

// Suki: a pairing link of the home computer opens the sync page. A shared title opens in a card first, with where it comes from and one button: open it, or install its source from the repo of the link. The preview it opens shows the saved page in its place when the title is saved.
@Composable
internal fun SukiLinkEffects(place: NavigationState, navigation: NavigationViewModel, container: AppContainer) {
    val linked by SukiLinks.openEntry.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf<EntryLink?>(null) }
    LaunchedEffect(linked, place.restored) {
        val link = linked ?: return@LaunchedEffect
        if (!place.restored) return@LaunchedEffect
        SukiLinks.entryTaken()
        shown = link
    }
    // A pairing link from the home computer opens the sync settings, which read it and ask before joining.
    val linkedPair by SukiLinks.homePair.collectAsStateWithLifecycle()
    LaunchedEffect(linkedPair, place.restored) {
        val syncPage = Page.SettingsPage(SettingsTarget.Sync)
        if (linkedPair != null && place.restored && place.top != syncPage) navigation.push(syncPage)
    }
    shown?.let { link ->
        SukiEntryCard(
            link,
            container,
            onOpen = { source ->
                shown = null
                navigation.push(Page.Preview(source, SourceEntry(link.url, link.name)))
            },
            onClose = { shown = null },
        )
    }
}
