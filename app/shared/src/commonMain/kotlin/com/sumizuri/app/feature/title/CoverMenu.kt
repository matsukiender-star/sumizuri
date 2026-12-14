package com.sumizuri.app.feature.title

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import com.sumizuri.app.core.quietly
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.reader_page_copy_link
import com.sumizuri.app.shared.resources.reader_page_save
import com.sumizuri.app.shared.resources.suki_cover_change
import com.sumizuri.app.shared.resources.suki_cover_restore
import com.sumizuri.app.ui.kit.input.rememberCopyText
import com.sumizuri.app.ui.kit.input.rememberFileSaver
import com.sumizuri.app.ui.kit.input.rememberImagePicker
import com.sumizuri.app.ui.kit.menu.AppMenu
import com.sumizuri.app.ui.kit.menu.AppMenuItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import org.jetbrains.compose.resources.stringResource

// Suki: the menu of a cover, from a right click or a long press on it: save the picture, copy its address, put another picture in its place, or bring back the one of the source.
@Composable
internal fun CoverMenu(title: Title, open: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val edits = container.library.edits
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val copy = rememberCopyText()
    val custom by remember(title.id) { edits.observeCustomCover(title.id) }.collectAsStateWithLifecycle(false)
    val saveFile = rememberFileSaver { _ -> onDismiss() }
    val pick = rememberImagePicker { bytes ->
        scope.launch { edits.setCustomCover(title.id, container.coverFiles.save(title.id, bytes)) }
    }
    val url = title.coverUrl?.takeIf { it.isNotBlank() }
    AppMenu(open, onDismiss, modifier) {
        if (url != null) {
            AppMenuItem(
                text = { Text(stringResource(Res.string.reader_page_save)) },
                leadingIcon = { Icon(Icons.Outlined.Download, null, Modifier.size(20.dp)) },
                onClick = {
                    scope.launch {
                        val name = "cover-${title.id}.${extensionOf(url)}"
                        val file = withContext(Dispatchers.IO) { coverFile(context, url, name) }
                        if (file == null) onDismiss() else saveFile(name, file)
                    }
                },
            )
            if (!custom) {
                AppMenuItem(
                    text = { Text(stringResource(Res.string.reader_page_copy_link)) },
                    leadingIcon = { Icon(Icons.Outlined.Link, null, Modifier.size(20.dp)) },
                    onClick = {
                        copy(url)
                        onDismiss()
                    },
                )
            }
        }
        if (title.inLibrary) {
            AppMenuItem(
                text = { Text(stringResource(Res.string.suki_cover_change)) },
                leadingIcon = { Icon(Icons.Outlined.Image, null, Modifier.size(20.dp)) },
                onClick = {
                    onDismiss()
                    pick()
                },
            )
        }
        if (custom) {
            AppMenuItem(
                text = { Text(stringResource(Res.string.suki_cover_restore)) },
                leadingIcon = { Icon(Icons.Outlined.Restore, null, Modifier.size(20.dp)) },
                onClick = {
                    onDismiss()
                    scope.launch {
                        edits.clearCustomCover(title.id)
                        container.coverFiles.forget(title.id)
                    }
                },
            )
        }
    }
}

private fun extensionOf(address: String): String {
    val extension = address
        .substringBefore('?')
        .substringAfterLast('/')
        .substringAfterLast('.', "")
        .lowercase()
    return if (extension in setOf("jpg", "jpeg", "png", "webp", "gif", "avif")) extension else "jpg"
}

// The cover as a file of its own in the temporary folder: from the kept pictures, or the picture of the person when it is a file already.
private fun coverFile(context: coil3.PlatformContext, url: String, name: String): Path? {
    val target = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "sumizuri_save"
    FileSystem.SYSTEM.createDirectories(target)
    val out = target / name
    val local = url.removePrefix("file://").toPath()
    if (!url.startsWith("http") && FileSystem.SYSTEM.exists(local)) {
        FileSystem.SYSTEM.copy(local, out)
        return out
    }
    val snapshot = SingletonImageLoader.get(context).diskCache?.openSnapshot(url) ?: return null
    return try {
        FileSystem.SYSTEM.source(snapshot.data).buffer().use { from ->
            FileSystem.SYSTEM
                .sink(out)
                .buffer()
                .use { to -> to.writeAll(from) }
        }
        out
    } catch (_: Exception) {
        quietly { FileSystem.SYSTEM.delete(out) }
        null
    } finally {
        snapshot.close()
    }
}
