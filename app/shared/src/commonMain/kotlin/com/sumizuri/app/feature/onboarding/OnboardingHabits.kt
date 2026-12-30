package com.sumizuri.app.feature.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.model.player.PlayerPrefs
import com.sumizuri.app.data.model.reader.ReaderMode
import com.sumizuri.app.feature.reader.controls.icon
import com.sumizuri.app.feature.settings.GlobalReaderViewModel
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.kind_anime
import com.sumizuri.app.shared.resources.kind_manga
import com.sumizuri.app.shared.resources.kind_novel
import com.sumizuri.app.shared.resources.onboarding_both_title
import com.sumizuri.app.shared.resources.onboarding_mode_continuous_hint
import com.sumizuri.app.shared.resources.onboarding_mode_ltr_hint
import com.sumizuri.app.shared.resources.onboarding_mode_rtl_hint
import com.sumizuri.app.shared.resources.onboarding_mode_vertical_hint
import com.sumizuri.app.shared.resources.onboarding_reading_sample
import com.sumizuri.app.shared.resources.onboarding_reading_text
import com.sumizuri.app.shared.resources.onboarding_reading_title
import com.sumizuri.app.shared.resources.onboarding_watching_title
import com.sumizuri.app.shared.resources.player_set_auto_next
import com.sumizuri.app.shared.resources.player_set_auto_next_hint
import com.sumizuri.app.shared.resources.player_set_show_subtitles
import com.sumizuri.app.shared.resources.reader_text_size
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SliderSetting
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

// How the person reads and watches, asked only for the kinds they like.
@Composable
internal fun HabitsStep(kinds: Set<Kind>) {
    val title = when {
        Kind.Anime !in kinds -> Res.string.onboarding_reading_title
        kinds.size == 1 -> Res.string.onboarding_watching_title
        else -> Res.string.onboarding_both_title
    }
    StepHeader(stringResource(title), stringResource(Res.string.onboarding_reading_text))
    // With one kind there is nothing to tell apart, so its group needs no heading.
    val named = kinds.size > 1
    if (Kind.Manga in kinds) Box(Modifier.rise(3)) { PageModes(named) }
    if (Kind.Novel in kinds) Box(Modifier.rise(4)) { NovelText(named) }
    if (Kind.Anime in kinds) Box(Modifier.rise(5)) { Watching(named) }
}

// How manga pages turn, each way marked the way the panel of modes in the reader marks the one in use.
@Composable
private fun PageModes(named: Boolean) {
    val container = LocalAppContainer.current
    val model = viewModel { GlobalReaderViewModel(container.reading) }
    val settings by model.settings.collectAsStateWithLifecycle()
    SettingsSection(if (named) Res.string.kind_manga else null) {
        for (mode in ReaderMode.entries) {
            row {
                PickRow(
                    mode.icon(),
                    stringResource(mode.label),
                    stringResource(mode.hint()),
                    on = mode == settings.mode,
                    many = false,
                ) { model.update { it.copy(mode = mode) } }
            }
        }
    }
}

// The size of the text of novels, with a line of a story that follows the slider as it moves.
@Composable
private fun NovelText(named: Boolean) {
    val container = LocalAppContainer.current
    val model = viewModel { GlobalReaderViewModel(container.reading) }
    val settings by model.settings.collectAsStateWithLifecycle()
    var live by remember(settings.fontSize) { mutableFloatStateOf(settings.fontSize.toFloat()) }
    val shown by animateFloatAsState(live, tween(160), label = "text size")
    SettingsSection(if (named) Res.string.kind_novel else null) {
        padded {
            SliderSetting(Res.string.reader_text_size, settings.fontSize.toFloat(), 12f..40f, {
                it.roundToInt().toString()
            }, onMove = { live = it }) { value -> model.update { it.copy(fontSize = value.roundToInt()) } }
        }
        padded {
            Text(
                stringResource(Res.string.onboarding_reading_sample),
                Modifier.padding(vertical = 10.dp),
                fontSize = shown.sp,
                lineHeight = (shown * 1.6f).sp,
            )
        }
    }
}

// What the player does by itself.
@Composable
private fun Watching(named: Boolean) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val prefs by container.playerPrefs.prefs.collectAsStateWithLifecycle(PlayerPrefs())
    val change = { edit: (PlayerPrefs) -> PlayerPrefs ->
        scope.launch { container.playerPrefs.update(edit) }
        Unit
    }
    SettingsSection(if (named) Res.string.kind_anime else null) {
        padded {
            SwitchSetting(
                Res.string.player_set_auto_next,
                prefs.autoNext,
                { on -> change { it.copy(autoNext = on) } },
                Res.string.player_set_auto_next_hint,
            )
        }
        padded {
            SwitchSetting(
                Res.string.player_set_show_subtitles,
                prefs.showSubtitles,
                { on -> change { it.copy(showSubtitles = on) } },
            )
        }
    }
}

private fun ReaderMode.hint(): StringResource = when (this) {
    ReaderMode.Continuous -> Res.string.onboarding_mode_continuous_hint
    ReaderMode.RightToLeft -> Res.string.onboarding_mode_rtl_hint
    ReaderMode.LeftToRight -> Res.string.onboarding_mode_ltr_hint
    ReaderMode.Vertical -> Res.string.onboarding_mode_vertical_hint
}
