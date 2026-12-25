package com.sumizuri.app.feature.reader.controls

import androidx.compose.runtime.Composable
import com.sumizuri.app.core.DeviceFeatures
import com.sumizuri.app.data.model.controls.TapLayout
import com.sumizuri.app.data.model.player.PlayerPrefs
import com.sumizuri.app.data.model.reader.ReaderBackground
import com.sumizuri.app.data.model.reader.ReaderControls
import com.sumizuri.app.data.model.reader.ReaderOrientation
import com.sumizuri.app.data.model.reader.ReaderProgressBar
import com.sumizuri.app.data.model.reader.ReaderSettings
import com.sumizuri.app.playback.touchPlayer
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.display_percent
import com.sumizuri.app.shared.resources.manga_group_appearance
import com.sumizuri.app.shared.resources.player_hide_never
import com.sumizuri.app.shared.resources.player_set_hide
import com.sumizuri.app.shared.resources.player_unit_seconds
import com.sumizuri.app.shared.resources.reader_auto_speed
import com.sumizuri.app.shared.resources.reader_background
import com.sumizuri.app.shared.resources.reader_contrast
import com.sumizuri.app.shared.resources.reader_control_shade
import com.sumizuri.app.shared.resources.reader_controls
import com.sumizuri.app.shared.resources.reader_counts_at
import com.sumizuri.app.shared.resources.reader_counts_last
import com.sumizuri.app.shared.resources.reader_grayscale
import com.sumizuri.app.shared.resources.reader_hide_bars
import com.sumizuri.app.shared.resources.reader_incognito_switch
import com.sumizuri.app.shared.resources.reader_inline_next
import com.sumizuri.app.shared.resources.reader_invert_colors
import com.sumizuri.app.shared.resources.reader_invert_taps
import com.sumizuri.app.shared.resources.reader_keep_on
import com.sumizuri.app.shared.resources.reader_menu_button
import com.sumizuri.app.shared.resources.reader_orientation
import com.sumizuri.app.shared.resources.reader_page_number
import com.sumizuri.app.shared.resources.reader_pdf_dark
import com.sumizuri.app.shared.resources.reader_progress_bar
import com.sumizuri.app.shared.resources.reader_sepia
import com.sumizuri.app.shared.resources.reading_group_screen
import com.sumizuri.app.shared.resources.reading_group_scroll
import com.sumizuri.app.shared.resources.tap_zones_enabled
import com.sumizuri.app.shared.resources.tap_zones_enabled_hint
import com.sumizuri.app.shared.resources.wheel_widens
import com.sumizuri.app.shared.resources.wheel_widens_hint
import com.sumizuri.app.ui.controls.LocalReaderControls
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SliderSetting
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.text.percentText
import kotlin.math.roundToInt

// How the reader looks: what is behind the pages, how a page turns, and the color filters, which only pictures take.
@Composable
internal fun LookPart(settings: ReaderSettings, textual: Boolean, onSettings: (ReaderSettings) -> Unit) {
    SettingsSection(Res.string.reading_group_screen) {
        padded {
            ChoiceSetting(Res.string.reader_background, ReaderBackground.entries, settings.background, {
                stringResource(it.label)
            }) {
                onSettings(settings.copy(background = it))
            }
        }
        padded {
            PageTurnSetting(settings, onSettings)
        }
    }
    if (!textual) {
        SettingsSection(Res.string.manga_group_appearance) {
            padded {
                SwitchSetting(
                    Res.string.reader_grayscale,
                    settings.grayscale,
                    { onSettings(settings.copy(grayscale = it)) },
                )
            }
            padded {
                SwitchSetting(
                    Res.string.reader_invert_colors,
                    settings.invertColors,
                    { onSettings(settings.copy(invertColors = it)) },
                )
            }
            padded {
                SwitchSetting(
                    Res.string.reader_pdf_dark,
                    settings.pdfDark,
                    { onSettings(settings.copy(pdfDark = it)) },
                )
            }
            padded {
                SliderSetting(Res.string.reader_sepia, settings.sepia, 0f..1f, {
                    percentText(it)
                }) { onSettings(settings.copy(sepia = it)) }
            }
            padded {
                SliderSetting(Res.string.reader_contrast, settings.contrast, 0.5f..2f, {
                    percentText(it)
                }) { onSettings(settings.copy(contrast = it)) }
            }
        }
    }
}

// How far a chapter must be read to count as read, in percent, or to its last page.
@Composable
internal fun CountsAtSetting(countsAt: Int, onChange: (Int) -> Unit) {
    ChoiceSetting(Res.string.reader_counts_at, ReaderSettings.CountsAt, countsAt, {
        if (it == 100) stringResource(Res.string.reader_counts_last) else stringResource(Res.string.display_percent, it)
    }, onSelect = onChange)
}

// How the reader is worked: the page slider and number, the auto scroll, the taps, the screen and whether progress is kept.
@Composable
internal fun ControlsPart(
    settings: ReaderSettings,
    tapLayout: TapLayout,
    onSettings: (ReaderSettings) -> Unit,
    onTapZones: (TapLayout, Boolean) -> Unit,
) {
    val tapZonesOn = LocalReaderControls.current.tapZonesOn(tapLayout)
    SettingsSection(Res.string.reading_group_scroll) {
        padded {
            ChoiceSetting(Res.string.reader_controls, ReaderControls.entries, settings.controls, {
                stringResource(it.label)
            }) {
                onSettings(settings.copy(controls = it))
            }
        }
        padded {
            ChoiceSetting(Res.string.reader_progress_bar, ReaderProgressBar.entries, settings.progressBar, {
                stringResource(it.label)
            }) {
                onSettings(settings.copy(progressBar = it))
            }
        }
        padded {
            SwitchSetting(
                Res.string.reader_page_number,
                settings.pageNumber,
                { onSettings(settings.copy(pageNumber = it)) },
            )
        }
        padded {
            SwitchSetting(
                Res.string.reader_menu_button,
                settings.menuButton,
                { onSettings(settings.copy(menuButton = it)) },
            )
        }
        // Suki: the controls go on their own a few seconds after the mouse rests, as in the player.
        padded {
            ChoiceSetting(Res.string.player_set_hide, PlayerPrefs.HideSteps, settings.hideBarSeconds, {
                if (it ==
                    0
                ) {
                    stringResource(Res.string.player_hide_never)
                } else {
                    stringResource(Res.string.player_unit_seconds, it)
                }
            }) { onSettings(settings.copy(hideBarSeconds = it)) }
        }
        // Suki: what the mouse does on the pages, only where there is one.
        if (!touchPlayer) {
            padded {
                SwitchSetting(Res.string.wheel_widens, settings.wheelWidens, {
                    onSettings(settings.copy(wheelWidens = it))
                }, Res.string.wheel_widens_hint)
            }
        }
        padded {
            SliderSetting(Res.string.reader_control_shade, settings.controlShade, 0f..1f, { percentText(it) }) {
                onSettings(settings.copy(controlShade = it))
            }
        }
        padded {
            SliderSetting(
                Res.string.reader_auto_speed,
                settings.autoSpeed.toFloat(),
                20f..600f,
                { it.roundToInt().toString() },
            ) {
                onSettings(settings.copy(autoSpeed = it.roundToInt()))
            }
        }
        padded {
            SwitchSetting(
                Res.string.tap_zones_enabled,
                tapZonesOn,
                { onTapZones(tapLayout, it) },
                Res.string.tap_zones_enabled_hint,
            )
        }
        padded {
            SwitchSetting(
                Res.string.reader_invert_taps,
                settings.invertTaps,
                { onSettings(settings.copy(invertTaps = it)) },
            )
        }
        padded {
            SwitchSetting(
                Res.string.reader_inline_next,
                settings.inlineNext,
                { onSettings(settings.copy(inlineNext = it)) },
            )
        }
        padded { CountsAtSetting(settings.countsAt) { onSettings(settings.copy(countsAt = it)) } }
    }
    // The settings a device cannot do are left out on it.
    SettingsSection(Res.string.reading_group_screen) {
        if (DeviceFeatures.keepAwake) {
            padded {
                SwitchSetting(
                    Res.string.reader_keep_on,
                    settings.keepScreenOn,
                    { onSettings(settings.copy(keepScreenOn = it)) },
                )
            }
        }
        if (DeviceFeatures.systemBars) {
            padded {
                SwitchSetting(
                    Res.string.reader_hide_bars,
                    settings.hideSystemBars,
                    { onSettings(settings.copy(hideSystemBars = it)) },
                )
            }
        }
        if (DeviceFeatures.screenTurn) {
            padded {
                ChoiceSetting(Res.string.reader_orientation, ReaderOrientation.entries, settings.orientation, {
                    stringResource(it.label)
                }) {
                    onSettings(settings.copy(orientation = it))
                }
            }
        }
        padded {
            SwitchSetting(
                Res.string.reader_incognito_switch,
                settings.incognito,
                { onSettings(settings.copy(incognito = it)) },
            )
        }
    }
}
