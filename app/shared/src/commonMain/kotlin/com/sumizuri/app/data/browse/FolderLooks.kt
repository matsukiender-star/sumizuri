package com.sumizuri.app.data.browse

import com.sumizuri.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

// Suki: the color and the icon the person gave a folder, by the index of each in the lists the page offers. Any folder can have one, the ones a repo or a category made too, so they are kept by the text of the folder and not on OwnFolder.
@Serializable
data class FolderLook(val color: Int? = null, val icon: Int? = null)

private const val FolderLooksKey = "browse.folderLooks"
private val Looks = MapSerializer(String.serializer(), FolderLook.serializer())

fun SettingsRepository.folderLooks(): Flow<Map<String, FolderLook>> =
    text(FolderLooksKey).map { text -> text?.let { runCatching { Json.decodeFromString(Looks, it) }.getOrNull() }.orEmpty() }

suspend fun SettingsRepository.setFolderLook(key: FolderKey, look: FolderLook) {
    val all = folderLooks().first()
    val next = if (look == FolderLook()) all - key.text() else all + (key.text() to look)
    setText(FolderLooksKey, Json.encodeToString(Looks, next))
}
