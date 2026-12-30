package com.sumizuri.app.data.profile

import com.sumizuri.app.core.Lock
import com.sumizuri.app.core.quietly
import com.sumizuri.app.data.storage.DownloadRoot
import com.sumizuri.app.data.storage.places.PlaceFiles
import com.sumizuri.app.data.storage.places.Places
import com.sumizuri.app.data.text.nowMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

private const val RegistryName = "profiles.json"
internal const val ProfilesFolder = "profiles"
internal const val AvatarsFolder = "avatars"
private const val FirstName = "Profile 1"

// Suki: the folders beside the profiles that keep one folder for each, called after its file.
private val FoldersByName = listOf("backups", "downloads", "covers", "library-covers", "pages", LiveFolder)

@Serializable
private class Saved(val profiles: List<SavedProfile>, val active: Long)

@Serializable
private class SavedProfile(
    val id: Long,
    val name: String,
    val avatar: String? = null,
    val createdAt: Long,
    val file: String? = null,
    // In the same list as the others, so a version that does not know it shows the profile again and loses nothing.
    val deletedAt: Long? = null,
)

// The list of profiles and which one is open, kept in one small file beside the files of the profiles. The first profile keeps the file the app had before profiles, so nothing is moved or copied for people who already have a library.
class ProfileRegistry(
    private val folder: Path,
    private val legacyFile: Path,
    private val system: FileSystem = PlaceFiles,
) {
    private val registryFile = folder / RegistryName
    private val json = Json { ignoreUnknownKeys = true }

    val profilesFolder: Path = folder / ProfilesFolder
    val avatarsFolder: Path = folder / AvatarsFolder

    // The sync account belongs to the app, not to one profile, so it sits beside the profiles.
    val syncFile: Path = folder / "sync.json"

    // The proxy the whole app goes through, which belongs to this device like the sync account.
    val networkFile: Path = folder / "network.json"

    // The languages fetched for the app and the lines a person translated, which every profile shares.
    val languagesFolder: Path = folder / "languages"

    // The devices this one paired with for nearby sync, which belong to the device and not to one profile.
    val nearbyFile: Path = folder / "nearby.json"

    // Suki: where this device keeps downloads, backups and updates, for every profile.
    val downloadsFile: Path = folder / "downloads.json"

    // The PINs of the profiles, kept out of their libraries so no backup and no sync ever holds one.
    val pinsFile: Path = folder / "profile-pins.json"

    // Where files are kept comes first, as settling the names of the profiles looks for them.
    init {
        Places.load(folder / "places.json", legacyFile, profilesFolder)
    }

    private val mutable = MutableStateFlow(load())
    val state: StateFlow<RegistryState> = mutable

    private fun load(): RegistryState {
        system.createDirectories(folder)
        system.createDirectories(profilesFolder)
        val saved = if (system.exists(registryFile)) {
            runCatching {
                json.decodeFromString(
                    Saved.serializer(),
                    system.read(registryFile) { readUtf8() },
                )
            }.getOrNull()
        } else {
            null
        }
        val all = saved
            ?.profiles
            ?.map {
                Profile(
                    it.id,
                    it.name,
                    it.avatar?.let(::avatarHere),
                    it.createdAt,
                    it.file,
                    it.deletedAt,
                )
            }.orEmpty()
        val alive = all.filter { it.deletedAt == null }
        // With none left outside the trash those in it come back, and no new one is made over their files.
        val profiles = alive.ifEmpty { all.map { it.copy(deletedAt = null) } }
        val trash = if (alive.isEmpty()) emptyList() else all.filter { it.deletedAt != null }
        if (profiles.isEmpty()) {
            val since = system.metadataOrNull(legacyFile)?.createdAtMillis ?: nowMillis()
            return RegistryState(listOf(Profile(1, FirstName, null, since, null)), 1).also(::save)
        }
        val open = saved?.active?.takeIf { id -> profiles.any { it.id == id } } ?: profiles.first().id
        return RegistryState(profiles, open, trash).also(::save)
    }

    // The path of a picture, also after the folder of the app was moved to another place.
    private fun avatarHere(path: String): String {
        val here = avatarsFolder / path.replace('\\', '/').substringAfterLast('/')
        return if (!system.exists(path.toPath()) && system.exists(here)) here.toString() else path
    }

    private fun save(state: RegistryState) {
        val saved =
            Saved(
                (state.profiles + state.trash).map {
                    SavedProfile(it.id, it.name, it.avatar, it.createdAt, it.file, it.deletedAt)
                },
                state.activeId,
            )
        val temporary = folder / "$RegistryName.tmp"
        system.write(temporary) { writeUtf8(json.encodeToString(Saved.serializer(), saved)) }
        system.atomicMove(temporary, registryFile)
    }

    // The file a profile keeps its library in.
    fun fileOf(profile: Profile): Path = profile.file?.let { profilesFolder / it } ?: legacyFile

    // Suki: the file names a new profile may not take: those in use, and those of deleted profiles that left something behind, which the new one would otherwise open as its own.
    fun takenFiles(): List<String> {
        val inFolders = FoldersByName
            .flatMap { system.listOrNull(profilesFolder / it).orEmpty() }
            .map { it.name + ProfileExtension }
        val beside = system
            .listOrNull(profilesFolder)
            .orEmpty()
            .map { it.name }
            .filter { ProfileExtension in it }
            .map { it.substringBeforeLast(ProfileExtension) + ProfileExtension }
        // In a chosen place the first profile shares the folders with the others, so its name is kept free too.
        val chosen = DownloadRoot
            .base()
            ?.let { base ->
                listOf("downloads", "backups").flatMap { system.listOrNull(base / it).orEmpty() }.map {
                    it.name +
                        ProfileExtension
                } +
                    legacyFile.name
            }.orEmpty()
        return (mutable.value.profiles + mutable.value.trash).mapNotNull { it.file } + inFolders + beside + chosen
    }

    // A file name for a profile that no other profile uses and under which nothing of a deleted one is left.
    fun fileNameFor(name: String, others: List<Profile>, own: String? = null): String =
        profileFileName(name, others.mapNotNull { it.file } + leftoverFileNames(profilesFolder, own, system))

    // One change at a time, so two at once neither write over each other nor share the file on its way.
    private val changing = Lock()

    private fun change(edit: (RegistryState) -> RegistryState) = changing.withLock {
        val next = edit(mutable.value)
        save(next)
        mutable.value = next
    }

    // Puts a profile at the end of the list, with a file that already exists.
    fun add(name: String, avatar: String?, file: String): Profile = changing.withLock {
        val profile =
            Profile((mutable.value.profiles + mutable.value.trash).maxOf { it.id } + 1, name, avatar, nowMillis(), file)
        change { it.copy(profiles = it.profiles + profile) }
        profile
    }

    // Suki: only the name changes. The file keeps the one it was made with, as downloads, backups, covers, the journal and the sync base are all found by it, and covers are saved as whole paths.
    fun rename(id: Long, name: String) = change { now ->
        now.copy(profiles = now.profiles.map { if (it.id == id) it.copy(name = name) else it })
    }

    fun setAvatar(id: Long, avatar: String?) = change { now ->
        now.copy(
            profiles = now.profiles.map {
                if (it.id ==
                    id
                ) {
                    it.copy(avatar = avatar)
                } else {
                    it
                }
            },
        )
    }

    fun setActive(id: Long) = change { it.copy(activeId = id) }

    // Moves a profile to the trash without touching its files, and gives it back, or null for the one that is open or the only one.
    fun trash(id: Long, now: Long): Profile? = changing.withLock {
        val state = mutable.value
        val leaving = state.profiles.firstOrNull { it.id == id } ?: return@withLock null
        if (id == state.activeId || state.profiles.size <= 1) return@withLock null
        val trashed = leaving.copy(deletedAt = now)
        change { it.copy(profiles = it.profiles - leaving, trash = it.trash + trashed) }
        trashed
    }

    // Puts a profile back at the end of the list, unless its days are over.
    fun restore(id: Long, now: Long): Boolean = changing.withLock {
        val back = mutable.value.trash.firstOrNull { it.id == id } ?: return@withLock false
        if (back.trashEnded(now)) return@withLock false
        change { it.copy(profiles = it.profiles + back.copy(deletedAt = null), trash = it.trash - back) }
        true
    }

    fun expired(now: Long): List<Profile> = mutable.value.trash.filter { it.trashEnded(now) }

    // Ends the wait of a profile in the trash. It is saved before anything is deleted, so one half deleted can never be brought back.
    fun doom(id: Long): Boolean = changing.withLock {
        if (mutable.value.trash.none { it.id == id }) return@withLock false
        change { state -> state.copy(trash = state.trash.map { if (it.id == id) it.copy(deletedAt = 0) else it }) }
        true
    }

    // Deletes the files of a doomed profile, and takes it off the list only once all of them are gone.
    fun purge(id: Long): Boolean = changing.withLock {
        val state = mutable.value
        val doomed = state.trash.firstOrNull { it.id == id && it.deletedAt == 0L } ?: return@withLock false
        val others = state.profiles + state.trash.filter { it.id != id }
        if (!purgeProfileFiles(doomed, others, ::fileOf, avatarsFolder, system)) return@withLock false
        change { now -> now.copy(trash = now.trash.filter { it.id != id }) }
        true
    }

    // A path in the avatars folder for a new picture.
    fun newAvatarPath(): Path {
        system.createDirectories(avatarsFolder)
        return avatarsFolder / "${nowMillis()}.png"
    }

    // Removes a picture, but only one this folder made.
    fun deleteAvatar(path: String?) {
        if (path == null) return
        val target = path.toPath()
        if (target.parent == avatarsFolder) quietly { system.delete(target) }
    }
}
