package com.sumizuri.app.data.browse

import com.sumizuri.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

// Suki: the color and the icon the person gave a folder, by the index of each in the lists the page offers, what its circle shows, and the address of its own picture. Any folder can have one, the ones a repo or a category made too, so they are kept by the text of the folder and not on OwnFolder.
@Serializable
data class FolderLook(
    val color: Int? = null,
    val icon: Int? = null,
    val face: FolderFaceKind = FolderFaceKind.Sources,
    val picture: String? = null,
)

// What the face of a folder shows: the icons of its sources, the icon chosen for it large, or a picture of the person's own.
@Serializable
enum class FolderFaceKind { Sources, Icon, Picture }

// The number the picture of a folder is kept under among the chosen covers. Titles count up from one, so a folder takes a number below zero and never meets a title.
fun folderPictureId(key: FolderKey): Long = -1L - (key.text().hashCode().toLong() and 0x7fffffffL)

// A look saved by a newer version may carry more than this one knows, and keeps the rest.
private val LooksJson = Json { ignoreUnknownKeys = true }

private const val FolderLooksKey = "browse.folderLooks"
private val Looks = MapSerializer(String.serializer(), FolderLook.serializer())

fun SettingsRepository.folderLooks(): Flow<Map<String, FolderLook>> = text(FolderLooksKey).map { text ->
    text
        ?.let {
            runCatching { LooksJson.decodeFromString(Looks, it) }.getOrNull()
        }.orEmpty()
}

suspend fun SettingsRepository.setFolderLook(key: FolderKey, look: FolderLook) {
    val all = folderLooks().first()
    val next = if (look == FolderLook()) all - key.text() else all + (key.text() to look)
    setText(FolderLooksKey, LooksJson.encodeToString(Looks, next))
}
