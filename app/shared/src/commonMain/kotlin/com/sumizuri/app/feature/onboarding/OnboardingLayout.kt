package com.sumizuri.app.feature.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.widget.HomeWidgets
import com.sumizuri.app.feature.browse.BrowseLook
import com.sumizuri.app.feature.browse.BrowseLookPicker
import com.sumizuri.app.feature.settings.SettingsTarget
import com.sumizuri.app.feature.settings.system.AgeLimitChoice
import com.sumizuri.app.navigation.navTabs
import com.sumizuri.app.navigation.setNavTabs
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.home_widgets_hint
import com.sumizuri.app.shared.resources.home_widgets_title
import com.sumizuri.app.shared.resources.nav_tabs_split
import com.sumizuri.app.shared.resources.nav_tabs_split_hint
import com.sumizuri.app.shared.resources.onboarding_layout_text
import com.sumizuri.app.shared.resources.onboarding_layout_title
import com.sumizuri.app.shared.resources.onboarding_more
import com.sumizuri.app.shared.resources.onboarding_more_trackers
import com.sumizuri.app.shared.resources.settings_glass
import com.sumizuri.app.shared.resources.settings_glass_hint
import com.sumizuri.app.shared.resources.settings_security
import com.sumizuri.app.shared.resources.settings_security_hint
import com.sumizuri.app.shared.resources.storage_group_paths
import com.sumizuri.app.shared.resources.storage_paths_hint
import com.sumizuri.app.shared.resources.trackers_title
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.glass.LocalGlassLook
import com.sumizuri.app.ui.kit.setting.SettingLinkRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch

// How the app is laid out: what Browse opens on, one library or a tab for each kind, and whether titles for adults show.
@Composable
internal fun LayoutStep(kinds: Set<Kind>) {
    val container = LocalAppContainer.current
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val browse by remember(settings) { settings.text(SettingKey.BrowseLook) }.collectAsStateWithLifecycle(null)
    val tabs by remember(settings) { settings.navTabs() }.collectAsStateWithLifecycle(null)
    StepHeader(stringResource(Res.string.onboarding_layout_title), stringResource(Res.string.onboarding_layout_text))
    Box(Modifier.rise(3)) {
        SettingsSection {
            row {
                BrowseLookPicker(BrowseLook.of(browse)) { look ->
                    scope.launch { settings.setText(SettingKey.BrowseLook, look.key) }
                }
            }
            // With one kind there is nothing to split.
            tabs?.takeIf { kinds.size > 1 || it.splitLibrary }?.let { now ->
                padded {
                    SwitchSetting(Res.string.nav_tabs_split, now.splitLibrary, { on ->
                        scope.launch { settings.setNavTabs(now.withSplit(on)) }
                    }, Res.string.nav_tabs_split_hint)
                }
            }
            padded { AgeLimitChoice() }
        }
    }
}

// The switch for glass, shown only where the device can draw it.
@Composable
internal fun GlassSwitch() {
    val settings = LocalAppContainer.current.settings
    val scope = rememberCoroutineScope()
    val on = LocalGlassLook.current.on
    SwitchSetting(
        Res.string.settings_glass,
        on,
        { scope.launch { settings.setFlag(SettingKey.Glass, it) } },
        Res.string.settings_glass_hint,
    )
}

// More the app can do that needs no answer now. Each line ends the first steps and opens its page of the settings.
@Composable
internal fun MoreToSet(onOpen: (SettingsTarget) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        SettingsSection(Res.string.onboarding_more) {
            row {
                val hint = stringResource(Res.string.onboarding_more_trackers)
                SettingLinkRow(Icons.Outlined.Sync, stringResource(Res.string.trackers_title), hint) {
                    onOpen(SettingsTarget.Trackers)
                }
            }
            row {
                val hint = stringResource(Res.string.settings_security_hint)
                SettingLinkRow(Icons.Outlined.Lock, stringResource(Res.string.settings_security), hint) {
                    onOpen(SettingsTarget.Security)
                }
            }
            row {
                val hint = stringResource(Res.string.storage_paths_hint)
                SettingLinkRow(Icons.Outlined.FolderOpen, stringResource(Res.string.storage_group_paths), hint) {
                    onOpen(SettingsTarget.Locations)
                }
            }
            if (HomeWidgets.offered.isNotEmpty()) {
                row {
                    val hint = stringResource(Res.string.home_widgets_hint)
                    SettingLinkRow(Icons.Outlined.Widgets, stringResource(Res.string.home_widgets_title), hint) {
                        onOpen(SettingsTarget.Widgets)
                    }
                }
            }
        }
    }
}
