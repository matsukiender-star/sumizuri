package com.sumizuri.app.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.local.LocalSources
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.profile.LocalProfiles
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.feature.settings.SettingsTarget
import com.sumizuri.app.feature.settings.SettingsViewModel
import com.sumizuri.app.feature.settings.library.updateIntervalLabel
import com.sumizuri.app.feature.settings.library.updateScheduleRows
import com.sumizuri.app.feature.theme.rememberThemeModel
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.onboarding_done_empty
import com.sumizuri.app.shared.resources.onboarding_done_no_sources
import com.sumizuri.app.shared.resources.onboarding_done_text
import com.sumizuri.app.shared.resources.onboarding_done_title
import com.sumizuri.app.shared.resources.onboarding_sync_on
import com.sumizuri.app.shared.resources.onboarding_updates_text
import com.sumizuri.app.shared.resources.onboarding_updates_text_video
import com.sumizuri.app.shared.resources.onboarding_updates_title
import com.sumizuri.app.shared.resources.onboarding_updates_title_video
import com.sumizuri.app.shared.resources.sources_count
import com.sumizuri.app.shared.resources.titles_count
import com.sumizuri.app.shared.resources.update_notify
import com.sumizuri.app.shared.resources.update_notify_hint
import com.sumizuri.app.ui.kit.art.DrawnCheck
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.setting.SettingLinkRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch

// How often the library is looked through for something new, and whether a notice says so. The yes the system wants for notices is asked as the step is left.
@Composable
internal fun UpdatesStep(onlyVideo: Boolean) {
    val container = LocalAppContainer.current
    val settings = viewModel { SettingsViewModel(container.settings) }
    val prefs = container.settings
    val scope = rememberCoroutineScope()
    val hours by settings.updateHours.collectAsStateWithLifecycle()
    val background by remember(prefs) { prefs.flag(SettingKey.UpdateInBackground, true) }
        .collectAsStateWithLifecycle(true)
    val notify by remember(prefs) { prefs.flag(SettingKey.UpdateNotify, true) }.collectAsStateWithLifecycle(true)
    StepHeader(
        stringResource(
            if (onlyVideo) Res.string.onboarding_updates_title_video else Res.string.onboarding_updates_title,
        ),
        stringResource(if (onlyVideo) Res.string.onboarding_updates_text_video else Res.string.onboarding_updates_text),
    )
    Box(Modifier.rise(3)) {
        SettingsSection {
            updateScheduleRows(settings, prefs, scope, hours, background)
            padded {
                SwitchSetting(Res.string.update_notify, notify, { on ->
                    scope.launch { prefs.setFlag(SettingKey.UpdateNotify, on) }
                }, Res.string.update_notify_hint)
            }
        }
    }
}

// The end: a tick that draws itself over what was set up and what is still left, each line leading back to its step.
@Composable
internal fun DoneStep(
    state: OnboardingState,
    titles: Int,
    account: String?,
    onStep: (OnboardingStep) -> Unit,
    onOpen: (SettingsTarget) -> Unit,
) {
    val container = LocalAppContainer.current
    val settings = viewModel { SettingsViewModel(container.settings) }
    val hours by settings.updateHours.collectAsStateWithLifecycle()
    val theme by rememberThemeModel().active.collectAsStateWithLifecycle()
    val profile by LocalProfiles.current.state.collectAsStateWithLifecycle()
    val installed by remember(container) { container.sources.shown }.collectAsStateWithLifecycle(emptyList())
    val sources = installed.count { !LocalSources.isLocal(it.id) }
    Box(Modifier.offset(x = (-12).dp).size(84.dp)) { DrawnCheck(Modifier.fillMaxSize()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.onboarding_done_title),
            Modifier.rise(1),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            stringResource(Res.string.onboarding_done_text),
            Modifier.rise(2),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val kinds = Kind.entries
        .filter { it in state.kinds }
        .map { stringResource(it.label) }
        .joinToString(", ")
    val library = when {
        titles > 0 -> pluralStringResource(Res.plurals.titles_count, titles, titles)
        account != null -> stringResource(Res.string.onboarding_sync_on, account)
        else -> stringResource(Res.string.onboarding_done_empty)
    }
    val from = if (sources > 0) {
        pluralStringResource(Res.plurals.sources_count, sources, sources)
    } else {
        stringResource(Res.string.onboarding_done_no_sources)
    }
    val lines = listOf(
        Line(OnboardingStep.Kinds, Icons.Outlined.Interests, kinds),
        Line(OnboardingStep.Start, Icons.Outlined.CollectionsBookmark, library),
        Line(OnboardingStep.Sources, Icons.Outlined.Extension, from),
        Line(OnboardingStep.Look, Icons.Outlined.Palette, "${profile.active.name}, ${theme.name}"),
        Line(OnboardingStep.Updates, Icons.Outlined.NotificationsActive, updateIntervalLabel(hours)),
    )
    Box(Modifier.rise(3)) {
        SettingsSection {
            for (line in lines) {
                row {
                    SettingLinkRow(line.icon, stringResource(state.nameOf(line.step)), line.value) { onStep(line.step) }
                }
            }
        }
    }
    MoreToSet(onOpen, Modifier.rise(4))
}

// One line of the summary: the step it leads back to and what was chosen there.
private class Line(val step: OnboardingStep, val icon: ImageVector, val value: String)
