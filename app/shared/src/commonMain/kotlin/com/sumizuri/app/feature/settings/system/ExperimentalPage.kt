package com.sumizuri.app.feature.settings.system

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.settings.Experiment
import com.sumizuri.app.data.settings.experimentChoice
import com.sumizuri.app.data.settings.experimentsOn
import com.sumizuri.app.data.settings.setExperimentsOn
import com.sumizuri.app.data.translate.models.CanRunModels
import com.sumizuri.app.data.translate.models.ModelState
import com.sumizuri.app.data.translate.models.ModelStore
import com.sumizuri.app.feature.settings.SettingsPageFrame
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.experimental_jars
import com.sumizuri.app.shared.resources.experimental_jars_hint
import com.sumizuri.app.shared.resources.experimental_jars_note
import com.sumizuri.app.shared.resources.experimental_models
import com.sumizuri.app.shared.resources.experimental_models_failed
import com.sumizuri.app.shared.resources.experimental_models_fetching
import com.sumizuri.app.shared.resources.experimental_models_get
import com.sumizuri.app.shared.resources.experimental_models_missing
import com.sumizuri.app.shared.resources.experimental_models_ready
import com.sumizuri.app.shared.resources.experimental_models_stop
import com.sumizuri.app.shared.resources.experimental_pages
import com.sumizuri.app.shared.resources.experimental_pages_hint
import com.sumizuri.app.shared.resources.experimental_pages_note
import com.sumizuri.app.shared.resources.remove
import com.sumizuri.app.shared.resources.settings_experimental_hint
import com.sumizuri.app.shared.resources.suki_experimental
import com.sumizuri.app.shared.resources.suki_experimental_all
import com.sumizuri.app.shared.resources.suki_experimental_all_hint
import com.sumizuri.app.shared.resources.suki_experimental_live
import com.sumizuri.app.shared.resources.suki_experimental_live_hint
import com.sumizuri.app.shared.resources.suki_experimental_subtitles
import com.sumizuri.app.shared.resources.suki_experimental_subtitles_hint
import com.sumizuri.app.source.jar.jarsRun
import com.sumizuri.app.ui.kit.art.InkLinearProgressIndicator
import com.sumizuri.app.ui.kit.art.InkTextButton
import com.sumizuri.app.ui.kit.card.ExperimentalTag
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

private const val Megabyte = 1_000_000L

// The page of features still being tried out: one switch over all of them, and a card for each with its mark and a switch of its own.
@Composable
fun ExperimentalRoute(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val on by remember(container) { container.settings.experimentsOn() }.collectAsStateWithLifecycle(true)
    SettingsPageFrame(Res.string.suki_experimental, onBack, subtitle = Res.string.settings_experimental_hint) {
        SettingsSection {
            padded {
                SwitchSetting(
                    Res.string.suki_experimental_all,
                    on,
                    { scope.launch { container.settings.setExperimentsOn(it) } },
                    Res.string.suki_experimental_all_hint,
                    icon = Icons.Outlined.Science,
                )
            }
        }
        // Extensions made for Mihon, which run translated.
        if (jarsRun) {
            ExperimentCard(
                Experiment.MihonExtensions,
                on,
                Icons.Outlined.Extension,
                Res.string.experimental_jars,
                Res.string.experimental_jars_hint,
                Res.string.experimental_jars_note,
            )
        }
        // Manga pages put in the language of the app, with the models that read them.
        if (CanRunModels) {
            ExperimentCard(
                Experiment.PageTranslation,
                on,
                Icons.Outlined.Translate,
                Res.string.experimental_pages,
                Res.string.experimental_pages_hint,
                Res.string.experimental_pages_note,
            ) { ModelsRow(container.pageModels) }
        }
        ExperimentCard(
            Experiment.Live,
            on,
            Icons.Outlined.LiveTv,
            Res.string.suki_experimental_live,
            Res.string.suki_experimental_live_hint,
        )
        ExperimentCard(
            Experiment.SubtitleTranslation,
            on,
            Icons.Outlined.Subtitles,
            Res.string.suki_experimental_subtitles,
            Res.string.suki_experimental_subtitles_hint,
        )
    }
}

// One feature: its mark, its switch, which rests while the switch over all is off, and what it needs once it runs.
@Composable
private fun ExperimentCard(
    which: Experiment,
    allOn: Boolean,
    icon: ImageVector,
    title: StringResource,
    hint: StringResource,
    note: StringResource? = null,
    more: (@Composable () -> Unit)? = null,
) {
    val settings = LocalAppContainer.current.settings
    val scope = rememberCoroutineScope()
    val chosen by remember(settings, which) { settings.experimentChoice(which) }
        .collectAsStateWithLifecycle(which.first)
    SettingsSection(null, note) {
        row { ExperimentalTag(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp)) }
        padded {
            SwitchSetting(
                title,
                chosen && allOn,
                { scope.launch { settings.setFlag(which.key, it) } },
                hint,
                icon = icon,
                enabled = allOn,
            )
        }
        if (more != null && chosen && allOn) row { more() }
    }
}

// Whether the models are on this device, with the button that gets them, stops that or takes them away.
@Composable
private fun ModelsRow(store: ModelStore) {
    val state by store.state.collectAsStateWithLifecycle()
    val size = (store.pack.size / Megabyte).toInt()
    val now = state
    SettingRow(
        stringResource(Res.string.experimental_models),
        subtitle = when (now) {
            ModelState.Missing -> stringResource(Res.string.experimental_models_missing, size)

            is ModelState.Fetching -> stringResource(
                Res.string.experimental_models_fetching,
                (now.done / Megabyte).toInt(),
                size,
            )

            ModelState.Ready -> stringResource(Res.string.experimental_models_ready, size)

            ModelState.Failed -> stringResource(Res.string.experimental_models_failed)
        },
        leading = { SettingIcon(Icons.Outlined.Memory) },
        trailing = {
            val (label, action) = when (now) {
                is ModelState.Fetching -> Res.string.experimental_models_stop to store::stop
                ModelState.Ready -> Res.string.remove to store::remove
                else -> Res.string.experimental_models_get to store::fetch
            }
            InkTextButton({ action() }) { Text(stringResource(label)) }
        },
    )
    if (now is ModelState.Fetching) {
        InkLinearProgressIndicator(
            { now.done.toFloat() / store.pack.size },
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
        )
    }
}
