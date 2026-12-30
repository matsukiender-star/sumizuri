package com.sumizuri.app.feature.settings.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.data.settings.SettingsRepository
import com.sumizuri.app.data.sync.AsideDaysChoices
import com.sumizuri.app.data.sync.CheckSpeed
import com.sumizuri.app.data.sync.DetailsPace
import com.sumizuri.app.data.sync.EarlyDaysChoices
import com.sumizuri.app.data.sync.NoticeFor
import com.sumizuri.app.data.sync.RestMonthsChoices
import com.sumizuri.app.data.sync.UnreadOverChoices
import com.sumizuri.app.data.sync.UpdatePlatform
import com.sumizuri.app.data.sync.UpdatePrefs
import com.sumizuri.app.data.sync.lastReport
import com.sumizuri.app.data.sync.observeUpdatePrefs
import com.sumizuri.app.data.sync.rememberNoticePermission
import com.sumizuri.app.feature.rules.windowRows
import com.sumizuri.app.feature.settings.SettingsPageFrame
import com.sumizuri.app.feature.settings.SettingsViewModel
import com.sumizuri.app.feature.settings.data.daysLabel
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_delete_never
import com.sumizuri.app.shared.resources.rules_own_page
import com.sumizuri.app.shared.resources.rules_own_page_hint
import com.sumizuri.app.shared.resources.settings_library_updates
import com.sumizuri.app.shared.resources.settings_library_updates_hint
import com.sumizuri.app.shared.resources.update_aside
import com.sumizuri.app.shared.resources.update_background
import com.sumizuri.app.shared.resources.update_background_hint
import com.sumizuri.app.shared.resources.update_charging
import com.sumizuri.app.shared.resources.update_charging_hint
import com.sumizuri.app.shared.resources.update_days_none
import com.sumizuri.app.shared.resources.update_details
import com.sumizuri.app.shared.resources.update_details_hint
import com.sumizuri.app.shared.resources.update_early
import com.sumizuri.app.shared.resources.update_group_exclusions
import com.sumizuri.app.shared.resources.update_group_schedule
import com.sumizuri.app.shared.resources.update_group_smart
import com.sumizuri.app.shared.resources.update_group_what
import com.sumizuri.app.shared.resources.update_interval
import com.sumizuri.app.shared.resources.update_last_none
import com.sumizuri.app.shared.resources.update_last_open
import com.sumizuri.app.shared.resources.update_month_one
import com.sumizuri.app.shared.resources.update_months
import com.sumizuri.app.shared.resources.update_never_skip
import com.sumizuri.app.shared.resources.update_notify
import com.sumizuri.app.shared.resources.update_notify_for
import com.sumizuri.app.shared.resources.update_notify_hint
import com.sumizuri.app.shared.resources.update_rest
import com.sumizuri.app.shared.resources.update_rest_hint
import com.sumizuri.app.shared.resources.update_skip_completed
import com.sumizuri.app.shared.resources.update_skip_completed_hint
import com.sumizuri.app.shared.resources.update_skip_not_started
import com.sumizuri.app.shared.resources.update_skip_not_started_hint
import com.sumizuri.app.shared.resources.update_smart
import com.sumizuri.app.shared.resources.update_smart_hint
import com.sumizuri.app.shared.resources.update_speed
import com.sumizuri.app.shared.resources.update_speed_hint
import com.sumizuri.app.shared.resources.update_unread_any
import com.sumizuri.app.shared.resources.update_unread_more
import com.sumizuri.app.shared.resources.update_unread_over
import com.sumizuri.app.shared.resources.update_wifi_only
import com.sumizuri.app.shared.resources.update_wifi_only_hint
import com.sumizuri.app.shared.resources.update_window_hint
import com.sumizuri.app.ui.kit.card.ListChevron
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsRows
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// How many hours the choices of the interval are.
internal val UpdateIntervals = listOf(0, 1, 2, 3, 6, 12, 24, 48, 72, 168)

// The page for when the library looks for new chapters on its own, what a check does and which titles it leaves out. Shelves and titles with rules of their own are on a page of theirs.
@Composable
fun LibraryUpdatesRoute(onBack: () -> Unit, onOpenLast: () -> Unit, onOpenRules: () -> Unit) {
    val container = LocalAppContainer.current
    val settings = viewModel { SettingsViewModel(container.settings) }
    val hours by settings.updateHours.collectAsStateWithLifecycle()
    val prefs = container.settings
    val scope = rememberCoroutineScope()
    val askNotices = rememberNoticePermission()
    val now by remember(prefs) { prefs.observeUpdatePrefs() }.collectAsStateWithLifecycle(UpdatePrefs())
    val last by remember(prefs) { prefs.lastReport() }.collectAsStateWithLifecycle(null)
    val background by remember(
        prefs,
    ) { prefs.flag(SettingKey.UpdateInBackground, true) }.collectAsStateWithLifecycle(true)
    val wifiOnly by remember(prefs) { prefs.flag(SettingKey.UpdateWifiOnly, false) }.collectAsStateWithLifecycle(false)
    val charging by remember(prefs) { prefs.flag(SettingKey.UpdateCharging, false) }.collectAsStateWithLifecycle(false)
    val notify by remember(prefs) { prefs.flag(SettingKey.UpdateNotify, true) }.collectAsStateWithLifecycle(true)

    fun keep(key: String, value: String) {
        scope.launch { prefs.setText(key, value) }
    }
    SettingsPageFrame(
        Res.string.settings_library_updates,
        onBack,
        subtitle = Res.string.settings_library_updates_hint,
        // Whether the person was asked about notices stays, so they are not asked again.
        onReset = { prefs.reset("library.update.", except = SettingKey.NoticeAsked) },
    ) {
        SettingsSection {
            row {
                SettingRow(
                    stringResource(Res.string.update_last_open),
                    subtitle = last?.let { reportLine(it) } ?: stringResource(Res.string.update_last_none),
                    leading = { SettingIcon(Icons.Outlined.History) },
                    trailing = { ListChevron() },
                    onClick = onOpenLast,
                )
            }
        }
        SettingsSection(Res.string.update_group_schedule) {
            updateScheduleRows(settings, prefs, scope, hours, background)
            // The conditions of the check while the app is closed, greyed out while it is off.
            if (UpdatePlatform.runsInBackground && hours > 0) {
                padded {
                    SwitchSetting(Res.string.update_wifi_only, wifiOnly, {
                        keep(SettingKey.UpdateWifiOnly, it.toString())
                    }, Res.string.update_wifi_only_hint, enabled = background)
                }
                padded {
                    SwitchSetting(Res.string.update_charging, charging, {
                        keep(SettingKey.UpdateCharging, it.toString())
                    }, Res.string.update_charging_hint, enabled = background)
                }
            }
            if (hours > 0) {
                windowRows(now.window, Res.string.update_window_hint) { keep(SettingKey.UpdateWindow, it.write()) }
            }
        }
        SettingsSection(Res.string.update_group_what) {
            padded {
                SwitchSetting(Res.string.update_notify, notify, { on ->
                    keep(SettingKey.UpdateNotify, on.toString())
                    if (on) askNotices()
                }, Res.string.update_notify_hint)
            }
            if (notify) {
                padded {
                    ChoiceSetting(Res.string.update_notify_for, NoticeFor.entries, now.noticeFor, {
                        stringResource(it.label)
                    }, icon = Icons.Outlined.NotificationsActive) { keep(SettingKey.UpdateNotifyFor, it.name) }
                }
            }
            padded {
                ChoiceSetting(Res.string.update_details, DetailsPace.entries, now.details, {
                    stringResource(it.label)
                }, hint = Res.string.update_details_hint, icon = Icons.Outlined.Image) {
                    keep(SettingKey.UpdateDetails, it.name)
                }
            }
            padded {
                ChoiceSetting(Res.string.update_speed, CheckSpeed.entries, now.speed, {
                    stringResource(it.label)
                }, hint = Res.string.update_speed_hint, icon = Icons.Outlined.Speed) {
                    keep(SettingKey.UpdateSpeed, it.name)
                }
            }
        }
        SettingsSection(Res.string.update_group_exclusions) { skipRows(now, ::keep) }
        SettingsSection(Res.string.update_group_smart) { smartRows(now, ::keep) }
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
    }
}

// Which titles a check leaves out.
private fun SettingsRows.skipRows(now: UpdatePrefs, keep: (String, String) -> Unit) {
    padded {
        SwitchSetting(
            Res.string.update_skip_completed,
            now.skipCompleted,
            { keep(SettingKey.UpdateSkipCompleted, it.toString()) },
            Res.string.update_skip_completed_hint,
        )
    }
    padded {
        SwitchSetting(
            Res.string.update_skip_not_started,
            now.skipNotStarted,
            { keep(SettingKey.UpdateSkipNotStarted, it.toString()) },
            Res.string.update_skip_not_started_hint,
        )
    }
    padded {
        ChoiceSetting(Res.string.update_unread_over, UnreadOverChoices, now.unreadOver, { over ->
            when (over) {
                -1 -> stringResource(Res.string.update_never_skip)
                0 -> stringResource(Res.string.update_unread_any)
                else -> stringResource(Res.string.update_unread_more, over)
            }
        }, icon = Icons.Outlined.MarkChatUnread) { keep(SettingKey.UpdateUnreadOver, it.toString()) }
    }
    padded {
        ChoiceSetting(Res.string.update_aside, AsideDaysChoices, now.asideDays, {
            daysLabel(it, stringResource(Res.string.update_never_skip))
        }, icon = Icons.Outlined.HourglassEmpty) { keep(SettingKey.UpdateAsideDays, it.toString()) }
    }
}

// How smart update guesses when the next chapter is due.
private fun SettingsRows.smartRows(now: UpdatePrefs, keep: (String, String) -> Unit) {
    padded {
        SwitchSetting(
            Res.string.update_smart,
            now.smart,
            { keep(SettingKey.UpdateSmart, it.toString()) },
            Res.string.update_smart_hint,
        )
    }
    if (!now.smart) return
    padded {
        ChoiceSetting(Res.string.update_early, EarlyDaysChoices, now.earlyDays, {
            daysLabel(it, stringResource(Res.string.update_days_none))
        }, icon = Icons.Outlined.EventAvailable) { keep(SettingKey.UpdateEarlyDays, it.toString()) }
    }
    padded {
        ChoiceSetting(Res.string.update_rest, RestMonthsChoices, now.restMonths, { months ->
            when (months) {
                0 -> stringResource(Res.string.download_delete_never)
                1 -> stringResource(Res.string.update_month_one)
                else -> stringResource(Res.string.update_months, months)
            }
        }, hint = Res.string.update_rest_hint, icon = Icons.Outlined.Bedtime) {
            keep(SettingKey.UpdateRestMonths, it.toString())
        }
    }
}

// The interval of the update check, and where the system can run one while the app is closed and an interval is set, the switch for that check.
internal fun SettingsRows.updateScheduleRows(
    settings: SettingsViewModel,
    prefs: SettingsRepository,
    scope: CoroutineScope,
    hours: Int,
    background: Boolean,
) {
    padded {
        ChoiceSetting(Res.string.update_interval, UpdateIntervals, hours, {
            updateIntervalLabel(it)
        }) { settings.onUpdateHours(it) }
    }
    if (UpdatePlatform.runsInBackground && hours > 0) {
        padded {
            SwitchSetting(Res.string.update_background, background, { on ->
                scope.launch { prefs.setFlag(SettingKey.UpdateInBackground, on) }
            }, Res.string.update_background_hint)
        }
    }
}
