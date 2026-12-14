package com.sumizuri.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import coil3.ImageLoader
import coil3.PlatformContext
import com.sumizuri.app.data.AppContainer
import com.sumizuri.app.feature.settings.SettingsTarget
import com.sumizuri.app.navigation.Page
import com.sumizuri.app.source.browser.adblock.AdBlockSettings
import com.sumizuri.app.ui.kit.image.LibraryCovers
import okio.Path.Companion.toPath

// Suki: what the app starts beside its own work, kept here so App.kt stays close to Akari's.
@Composable
internal fun SukiAppEffects(container: AppContainer, loader: ImageLoader, context: PlatformContext) {
    // The covers of the library kept as files, when the setting is on.
    LaunchedEffect(container, loader) { LibraryCovers.keep(container, loader, context) }
    // The ad blocker keeps its lists beside the database and follows its switch.
    LaunchedEffect(container) {
        AdBlockSettings.folder = container.databasePath
            .takeIf { it.isNotBlank() }
            ?.toPath()
            ?.parent
            ?.toString()
        container.settings.flag(AdBlockSettings.Key, true).collect { AdBlockSettings.on = it }
    }
}

// Suki: the offer to go on reading stays off the pages of syncing, where it only repeats what the person just did.
internal fun <T> T.unlessOnSyncPage(top: Page?): T? = takeUnless {
    (top as? Page.SettingsPage)?.target.let {
        it == SettingsTarget.Nearby ||
            it?.name?.startsWith("Sync") == true
    }
}
