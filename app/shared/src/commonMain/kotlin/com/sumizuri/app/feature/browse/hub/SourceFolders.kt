package com.sumizuri.app.feature.browse.hub

import com.sumizuri.app.source.repo.InstalledSource
import com.sumizuri.app.source.repo.SourceCategory
import com.sumizuri.app.source.repo.categoryOf
import kotlinx.serialization.Serializable

// Suki: the folders of Browse. A source sits in the folder its repo gave it, unless the person moved it, and a folder of their own that was deleted sends its sources back.

// A folder the person made on this device.
@Serializable
data class OwnFolder(val id: String, val name: String)

sealed interface FolderKey {
    data class Factory(val category: SourceCategory) : FolderKey
    data class Own(val id: String) : FolderKey

    // Sources with no category, such as the ones of other repos.
    data object None : FolderKey
}

private const val FactoryMark = "cat:"
private const val OwnMark = "own:"

// How a folder is kept in the settings.
fun FolderKey.text(): String = when (this) {
    is FolderKey.Factory -> FactoryMark + category.key
    is FolderKey.Own -> OwnMark + id
    FolderKey.None -> ""
}

fun folderKeyOf(text: String): FolderKey? = when {
    text.startsWith(FactoryMark) -> SourceCategory.ofKey(text.removePrefix(FactoryMark))?.let { FolderKey.Factory(it) }
    text.startsWith(OwnMark) -> FolderKey.Own(text.removePrefix(OwnMark))
    else -> null
}

// The sources of one folder. Only the folders of the person have a name here, the others are named by their category.
data class SourceFolder(val key: FolderKey, val name: String?, val sources: List<InstalledSource>)

// Where the repo puts the source, before anything the person moved.
fun factoryFolderOf(source: InstalledSource): FolderKey = categoryOf(source)?.let { FolderKey.Factory(it) } ?: FolderKey.None

fun folderOf(source: InstalledSource, own: List<OwnFolder>, moved: Map<String, String>): FolderKey {
    val chosen = moved[source.id]?.let(::folderKeyOf)
    if (chosen is FolderKey.Factory) return chosen
    if (chosen is FolderKey.Own && own.any { it.id == chosen.id }) return chosen
    return factoryFolderOf(source)
}

// The folders in the order of the table of categories, then the person's by name, then the sources with no folder. A folder of the repo with nothing in it is left out, one of the person's is not.
fun foldersOf(shown: List<InstalledSource>, own: List<OwnFolder>, moved: Map<String, String>): List<SourceFolder> {
    val byName = compareBy<InstalledSource> { it.name.lowercase() }
    val inFolder = shown.groupBy { folderOf(it, own, moved) }.mapValues { (_, list) -> list.sortedWith(byName) }
    val factory = SourceCategory.entries.mapNotNull { category ->
        val key = FolderKey.Factory(category)
        inFolder[key]?.let { SourceFolder(key, null, it) }
    }
    val mine = own.sortedBy { it.name.lowercase() }.map { folder ->
        val key = FolderKey.Own(folder.id)
        SourceFolder(key, folder.name, inFolder[key].orEmpty())
    }
    val none = inFolder[FolderKey.None]?.let { listOf(SourceFolder(FolderKey.None, null, it)) }.orEmpty()
    return factory + mine + none
}
