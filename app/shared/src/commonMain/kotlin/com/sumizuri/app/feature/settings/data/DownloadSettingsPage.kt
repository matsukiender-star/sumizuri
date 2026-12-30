package com.sumizuri.app.feature.settings.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.download.AheadChoices
import com.sumizuri.app.data.download.ChaptersAtOnceChoices
import com.sumizuri.app.data.download.DeleteAfterChoices
import com.sumizuri.app.data.download.DownloadPrefs
import com.sumizuri.app.data.download.NewLimitChoices
import com.sumizuri.app.data.download.PagesAtOnceChoices
import com.sumizuri.app.data.download.canTellCharging
import com.sumizuri.app.data.download.canTellNetwork
import com.sumizuri.app.data.download.downloadPrefs
import com.sumizuri.app.data.security.DeviceUnlock
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.storage.places.PlaceKind
import com.sumizuri.app.data.storage.places.Places
import com.sumizuri.app.data.storage.places.isSharedPlace
import com.sumizuri.app.data.storage.places.placeText
import com.sumizuri.app.feature.rules.windowRows
import com.sumizuri.app.feature.settings.SettingsPageFrame
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_ahead
import com.sumizuri.app.shared.resources.download_ahead_saved
import com.sumizuri.app.shared.resources.download_ahead_saved_hint
import com.sumizuri.app.shared.resources.download_charging_hint
import com.sumizuri.app.shared.resources.download_group_ahead
import com.sumizuri.app.shared.resources.download_group_ahead_hint
import com.sumizuri.app.shared.resources.download_group_delete
import com.sumizuri.app.shared.resources.download_group_new
import com.sumizuri.app.shared.resources.download_group_queue
import com.sumizuri.app.shared.resources.download_group_room
import com.sumizuri.app.shared.resources.download_group_speed
import com.sumizuri.app.shared.resources.download_group_when
import com.sumizuri.app.shared.resources.download_pause
import com.sumizuri.app.shared.resources.download_paused
import com.sumizuri.app.shared.resources.download_place_card
import com.sumizuri.app.shared.resources.download_place_computer
import com.sumizuri.app.shared.resources.download_place_phone
import com.sumizuri.app.shared.resources.download_queue_open
import com.sumizuri.app.shared.resources.download_queue_state
import com.sumizuri.app.shared.resources.download_settings_hint
import com.sumizuri.app.shared.resources.download_title
import com.sumizuri.app.shared.resources.download_wifi_only
import com.sumizuri.app.shared.resources.download_wifi_only_hint
import com.sumizuri.app.shared.resources.download_window_hint
import com.sumizuri.app.shared.resources.place_downloads_missing
import com.sumizuri.app.shared.resources.place_shared_now
import com.sumizuri.app.shared.resources.place_usual
import com.sumizuri.app.shared.resources.rules_own_page
import com.sumizuri.app.shared.resources.rules_own_page_hint
import com.sumizuri.app.shared.resources.update_charging
import com.sumizuri.app.ui.kit.card.ListChevron
import com.sumizuri.app.ui.kit.chips.SoftChip
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch

// The choices of saving chapters to the device, from where and when they are saved to what is saved and taken off by itself. The queue is a page of its own.
@Composable
fun DownloadSettingsRoute(
    onBack: () -> Unit,
    onOpenPlaces: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val container = LocalAppContainer.current
    val prefs = container.settings
    val downloads = container.downloads
    val scope = rememberCoroutineScope()
    val now by remember(prefs) { prefs.downloadPrefs() }.collectAsStateWithLifecycle(DownloadPrefs())
    val active by downloads.active.collectAsStateWithLifecycle(0)
    val paused by downloads.paused.collectAsStateWithLifecycle(false)
    val used by downloads.savedBytes.collectAsStateWithLifecycle(0L)

    // Each change is kept at once, and the queue looks again in case it was waiting for what changed.
    fun keep(key: String, value: String) {
        scope.launch {
            prefs.setText(key, value)
            downloads.nudge()
        }
    }
    fun flag(key: String): (Boolean) -> Unit = { on -> keep(key, on.toString()) }
    fun number(key: String): (Int) -> Unit = { value -> keep(key, value.toString()) }
    SettingsPageFrame(Res.string.download_title, onBack, subtitle = Res.string.download_settings_hint, onReset = {
        prefs.reset("downloads.", except = SettingKey.DownloadsPaused)
    }) {
        SettingsSection(Res.string.download_group_queue) {
            row {
                val state =
                    stringResource(Res.string.download_queue_state, active) +
                        if (paused) " · " + stringResource(Res.string.download_paused) else ""
                SettingRow(stringResource(Res.string.download_queue_open), subtitle = state, leading = {
                    SettingIcon(Icons.Outlined.Downloading)
                }, trailing = { ListChevron() }, onClick = onOpenQueue)
            }
            padded {
                SwitchSetting(Res.string.download_pause, paused, { on ->
                    scope.launch { if (on) downloads.pause() else downloads.resume() }
                })
            }
        }
        SettingsSection(Res.string.download_group_when) {
            if (canTellNetwork) {
                padded {
                    SwitchSetting(
                        Res.string.download_wifi_only,
                        now.wifiOnly,
                        flag(SettingKey.DownloadWifiOnly),
                        Res.string.download_wifi_only_hint,
                    )
                }
            }
            if (canTellCharging) {
                padded {
                    SwitchSetting(
                        Res.string.update_charging,
                        now.charging,
                        flag(SettingKey.DownloadCharging),
                        Res.string.download_charging_hint,
                    )
                }
            }
            windowRows(now.window, Res.string.download_window_hint) { keep(SettingKey.DownloadWindow, it.write()) }
        }
        SettingsSection(Res.string.download_group_new) { newChapterRows(now, ::keep) }
        SettingsSection(Res.string.download_group_ahead, hint = Res.string.download_group_ahead_hint) {
            padded {
                ChoiceSetting(Res.string.download_ahead, AheadChoices, now.ahead, {
                    aheadLabel(it)
                }, onSelect = number(SettingKey.DownloadAhead))
            }
            if (now.ahead > 0) {
                padded {
                    SwitchSetting(
                        Res.string.download_ahead_saved,
                        now.aheadOnlySaved,
                        flag(SettingKey.DownloadAheadSaved),
                        Res.string.download_ahead_saved_hint,
                    )
                }
            }
        }
        SettingsSection(Res.string.download_group_delete) { deleteRows(now, ::keep) }
        SettingsSection {
            row {
                SettingRow(
                    stringResource(Res.string.rules_own_page),
                    subtitle = stringResource(Res.string.rules_own_page_hint),
                    leading = { SettingIcon(Icons.AutoMirrored.Outlined.Rule) },
                    trailing = { ListChevron() },
                    onClick = onOpenRules,
                )
            }
        }
        SettingsSection(Res.string.download_group_speed) { speedRows(now, ::keep) }
        SettingsSection(Res.string.download_group_room, hint = null) {
            row {
                val places by Places.setting.collectAsStateWithLifecycle()
                val chosen = places[PlaceKind.Downloads]?.now
                val missing = rememberPlaceFacts(PlaceKind.Downloads)?.there == false
                // The app of a computer keeps them in a folder its user can open, and so may a place chosen on a phone.
                val line = when {
                    missing -> Res.string.place_downloads_missing
                    !DeviceUnlock.usesSystem -> Res.string.download_place_computer
                    chosen == null -> Res.string.download_place_phone
                    isSharedPlace(chosen) -> Res.string.place_shared_now
                    else -> Res.string.download_place_card
                }
                SettingRow(
                    chosen?.let(::placeText) ?: stringResource(Res.string.place_usual),
                    subtitle = stringResource(line),
                    subtitleLines = 5,
                    leading = { SettingIcon(Icons.Outlined.Folder) },
                    trailing = { ListChevron() },
                    onClick = onOpenPlaces,
                )
            }
            roomRows(now, used, ::keep)
        }
    }
}
