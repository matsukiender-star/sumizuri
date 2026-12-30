package com.sumizuri.app.feature.onboarding

import com.sumizuri.app.shared.resources.cancel
import com.sumizuri.app.shared.resources.backup_cancelling
import com.sumizuri.app.shared.resources.backup_background
import com.sumizuri.app.feature.browse.extensions.SlowSources
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.feature.backup.BackupCalls
import com.sumizuri.app.feature.backup.BackupDialogs
import com.sumizuri.app.feature.backup.BackupState
import com.sumizuri.app.feature.backup.BackupViewModel
import com.sumizuri.app.feature.backup.restoredText
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.backup_done_matched
import com.sumizuri.app.shared.resources.backup_matching
import com.sumizuri.app.shared.resources.backup_migrate_now
import com.sumizuri.app.shared.resources.backup_progress
import com.sumizuri.app.shared.resources.backup_reading
import com.sumizuri.app.shared.resources.missing_added
import com.sumizuri.app.shared.resources.onboarding_library_another
import com.sumizuri.app.shared.resources.onboarding_library_done
import com.sumizuri.app.shared.resources.onboarding_library_text
import com.sumizuri.app.shared.resources.onboarding_library_title
import com.sumizuri.app.shared.resources.onboarding_library_waiting
import com.sumizuri.app.shared.resources.onboarding_backup
import com.sumizuri.app.shared.resources.onboarding_backup_hint
import com.sumizuri.app.shared.resources.onboarding_sync_on
import com.sumizuri.app.shared.resources.onboarding_sync_row
import com.sumizuri.app.shared.resources.onboarding_sync_row_hint
import com.sumizuri.app.ui.kit.art.InkCircularProgressIndicator
import com.sumizuri.app.ui.kit.art.rise
import com.sumizuri.app.ui.kit.input.rememberFilePicker
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingLinkRow
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.text.progressTimeText

// How the person starts: with a backup of this app or of another, from another device through sync, or with nothing, which is only going on. While a backup comes in, its row counts the titles, and at the end the rows say what came in and what is left. Asking for a password or a yes uses the windows of the backup page.
@Composable
internal fun StartStep(account: String?, onMigrate: (List<Long>) -> Unit, onSync: () -> Unit) {
    val container = LocalAppContainer.current
    val model = viewModel { BackupViewModel(container.restorer, container.matcher, container.backupWriter, container.settings) }
    val state by model.state.collectAsStateWithLifecycle()
    val calls = remember(model) {
        BackupCalls(
            onBack = {}, onPicked = model::onPicked, onPassword = model::onPassword, onConfirm = model::onConfirm, onCancel = model::onCancel, onHide = model::onHide,
            onDismiss = model::onDismiss, onMigrate = onMigrate, onMake = { _, _ -> }, onSaved = {}, onMakeDismiss = {},
        )
    }
    val pick = rememberFilePicker(onPicked = model::onPicked)
    StepHeader(stringResource(Res.string.onboarding_library_title), stringResource(Res.string.onboarding_library_text))
    AnimatedContent(state.phase(), Modifier.fillMaxWidth(), transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(180)) }, label = "library") { phase ->
        when (phase) {
            LibraryPhase.Choose -> Box(Modifier.rise(3)) {
                SettingsSection {
                    row {
                        SettingLinkRow(
                            Icons.Outlined.SettingsBackupRestore,
                            stringResource(Res.string.onboarding_backup),
                            stringResource(Res.string.onboarding_backup_hint),
                            pick,
                        )
                    }
                    row {
                        // Signed in, the row says as whom, and still opens the page of the sync.
                        val line = if (account != null) {
                            stringResource(Res.string.onboarding_sync_on, account)
                        } else {
                            stringResource(Res.string.onboarding_sync_row_hint)
                        }
                        SettingLinkRow(Icons.Outlined.Sync, stringResource(Res.string.onboarding_sync_row), line, onSync)
                    }
                }
            }

            LibraryPhase.Working -> Working(state, calls)

            LibraryPhase.Done -> Finished(state as? BackupState.Done, onAnother = model::onDismiss, onMigrate = onMigrate)
        }
    }
    // A password, a yes before the titles go in, and a file that could not be read are asked in the windows of the backup page.
    if (state is BackupState.Password || state is BackupState.Confirm || state is BackupState.Failed) BackupDialogs(state, calls)
}

// What the step shows for where the backup is: the ways to choose from, the work going on, or what came in.
private enum class LibraryPhase { Choose, Working, Done }

private fun BackupState.phase(): LibraryPhase = when (this) {
    BackupState.Reading, is BackupState.Running -> LibraryPhase.Working
    is BackupState.Done -> LibraryPhase.Done
    else -> LibraryPhase.Choose
}

// The backup coming in: how far it is and how long it has left, the sources that are slow, and the ways to hide or stop it.
@Composable
private fun Working(state: BackupState, calls: BackupCalls) {
    val running = state as? BackupState.Running
    val line = when {
        running == null -> stringResource(Res.string.backup_reading)
        running.matching -> stringResource(Res.string.backup_matching, running.done, running.total)
        else -> stringResource(Res.string.backup_progress, running.done, running.total)
    }
    val time = running?.let { progressTimeText(it.done, it.total) }
    SettingsSection {
        row {
            SettingRow(line, subtitle = time, leading = {
                val ring = Modifier.size(24.dp)
                if (running == null || running.total == 0) {
                    InkCircularProgressIndicator(ring, strokeWidth = 3.dp)
                } else {
                    InkCircularProgressIndicator({ running.done.toFloat() / running.total }, ring, strokeWidth = 3.dp)
                }
            })
        }
        if (running == null) return@SettingsSection
        if (running.slow.isNotEmpty()) padded { SlowSources(running.slow, Modifier.padding(vertical = 8.dp)) }
        if (running.matching && !running.cancelling) {
            row {
                SettingRow(
                    stringResource(Res.string.backup_background),
                    leading = { SettingIcon(Icons.Outlined.VisibilityOff) },
                    onClick = calls.onHide,
                )
            }
        }
        row {
            SettingRow(
                stringResource(if (running.cancelling) Res.string.backup_cancelling else Res.string.cancel),
                leading = { SettingIcon(Icons.Outlined.Close) },
                onClick = calls.onCancel.takeUnless { running.cancelling },
            )
        }
    }
}

// What came in, the titles that still wait for a source, and the way to bring another backup.
@Composable
private fun Finished(state: BackupState.Done?, onAnother: () -> Unit, onMigrate: (List<Long>) -> Unit) {
    val about = state?.let {
        listOfNotNull(
            restoredText(it.result.added, it.result.skipped),
            it.matched?.let { linked -> stringResource(Res.string.backup_done_matched, linked) },
            it.added.takeIf { names -> names.isNotEmpty() }?.let { names ->
                stringResource(Res.string.missing_added, names.joinToString(", "))
            },
        ).joinToString("\n")
    }
    SettingsSection {
        row {
            SettingRow(
                stringResource(Res.string.onboarding_library_done),
                subtitle = about,
                subtitleLines = Int.MAX_VALUE,
                leading = {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        null,
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                strong = true,
            )
        }
        val waiting = state?.waiting.orEmpty()
        if (waiting.isNotEmpty()) {
            row {
                SettingLinkRow(
                    Icons.Outlined.SwapHoriz,
                    stringResource(Res.string.backup_migrate_now),
                    stringResource(Res.string.onboarding_library_waiting, waiting.size),
                ) { onMigrate(waiting) }
            }
        }
        row {
            SettingRow(
                stringResource(Res.string.onboarding_library_another),
                leading = { SettingIcon(Icons.Rounded.Add) },
                onClick = onAnother,
            )
        }
    }
}
