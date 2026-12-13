package com.sumizuri.app.feature.settings.controls

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sumizuri.app.feature.settings.PageRow
import com.sumizuri.app.feature.settings.SettingsPageFrame
import com.sumizuri.app.navigation.ShortcutsDialog
import com.sumizuri.app.playback.touchPlayer
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.controls_hint
import com.sumizuri.app.shared.resources.controls_title
import com.sumizuri.app.shared.resources.shortcut_help_title
import com.sumizuri.app.shared.resources.suki_shortcuts_row_hint
import com.sumizuri.app.ui.controls.LocalKeyBinds
import com.sumizuri.app.ui.kit.setting.SettingsSection
import org.jetbrains.compose.resources.stringResource

// The one way into the pages of controls: the keys and the taps of the reader, and the shortcuts and the gestures of the whole app. The home of the settings has one row for all of them.
@Composable
fun ControlsHubRoute(onBack: () -> Unit, onOpen: (ControlsPage) -> Unit) {
    // Suki: on a computer the list of every shortcut opens from here too, so it is not only behind a key nobody knows.
    var shortcuts by remember { mutableStateOf(false) }
    SettingsPageFrame(Res.string.controls_title, onBack, subtitle = Res.string.controls_hint) {
        SettingsSection {
            if (!touchPlayer) {
                row {
                    PageRow(
                        Icons.Outlined.Keyboard,
                        stringResource(Res.string.shortcut_help_title),
                        stringResource(Res.string.suki_shortcuts_row_hint),
                        onClick = { shortcuts = true },
                    )
                }
            }
            for (page in ControlsPage.entries) row { PageRow(page.icon, stringResource(page.title), stringResource(page.hint), onClick = { onOpen(page) }) }
        }
    }
    if (shortcuts) ShortcutsDialog(LocalKeyBinds.current) { shortcuts = false }
}
