package com.sumizuri.app.feature.settings.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.sync.SkipWhy
import com.sumizuri.app.data.sync.UpdateReport
import com.sumizuri.app.data.sync.lastReport
import com.sumizuri.app.feature.settings.SettingsPageFrame
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.titles_count
import com.sumizuri.app.shared.resources.update_group_last
import com.sumizuri.app.shared.resources.update_last_failed
import com.sumizuri.app.shared.resources.update_last_found
import com.sumizuri.app.shared.resources.update_last_line
import com.sumizuri.app.shared.resources.update_last_new
import com.sumizuri.app.shared.resources.update_last_none
import com.sumizuri.app.shared.resources.update_last_skipped
import com.sumizuri.app.shared.resources.update_last_unchecked
import com.sumizuri.app.ui.kit.card.ListChevron
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.text.NoteText
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.text.agoText

// How many titles a group lists at most, as a big library can leave out thousands.
private const val MostListed = 200

// When a check ran and how it went, in one line.
@Composable
internal fun reportLine(report: UpdateReport): String =
    stringResource(Res.string.update_last_line, agoText(report.at), report.checked, report.found.size)

// What the last check of the library did: the titles with new chapters, the ones that could not be reached, and the ones left out, grouped by why. A tap on a group opens it, and a tap on a title goes to it.
@Composable
fun LastCheckRoute(onBack: () -> Unit, onOpenTitle: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val report by remember(container) { container.settings.lastReport() }.collectAsStateWithLifecycle(null)
    val library by container.library.library.collectAsStateWithLifecycle(emptyList())
    val names = remember(library) { library.associate { it.id to it.name } }
    var open by remember { mutableStateOf<SkipWhy?>(null) }
    val last = report
    SettingsPageFrame(
        stringResource(Res.string.update_group_last),
        onBack,
        last?.let { reportLine(it) },
    ) {
        if (last == null) {
            NoteText(stringResource(Res.string.update_last_none))
            return@SettingsPageFrame
        }
        if (last.unchecked > 0) {
            NoteText(
                stringResource(Res.string.update_last_unchecked) + ": " +
                    pluralStringResource(Res.plurals.titles_count, last.unchecked, last.unchecked),
                error = true,
            )
        }
        val found = last.found.entries
            .filter { it.key in names }
            .sortedByDescending { it.value }
        if (found.isNotEmpty()) {
            SettingsSection(Res.string.update_last_found) {
                for ((id, count) in found.take(MostListed)) {
                    row {
                        SettingRow(
                            names.getValue(id),
                            subtitle = stringResource(Res.string.update_last_new, count),
                            onClick = { onOpenTitle(id) },
                        )
                    }
                }
            }
        }
        val failed = last.failed.entries.filter { it.key in names }
        if (failed.isNotEmpty()) {
            SettingsSection(Res.string.update_last_failed) {
                for ((id, problem) in failed.take(MostListed)) {
                    row { SettingRow(names.getValue(id), subtitle = problem, onClick = { onOpenTitle(id) }) }
                }
            }
        }
        val skipped = last.skipped.mapValues { (_, ids) -> ids.filter { it in names } }.filterValues { it.isNotEmpty() }
        if (skipped.isNotEmpty()) {
            SettingsSection(Res.string.update_last_skipped) {
                for ((why, ids) in skipped.entries.sortedByDescending { it.value.size }) {
                    row {
                        SettingRow(
                            stringResource(why.label),
                            subtitle = pluralStringResource(Res.plurals.titles_count, ids.size, ids.size),
                            trailing = { ListChevron() },
                            onClick = { open = why.takeIf { it != open } },
                        )
                    }
                    if (why == open) {
                        for (id in ids.take(MostListed)) {
                            row { SettingRow(names.getValue(id), onClick = { onOpenTitle(id) }) }
                        }
                    }
                }
            }
        }
    }
}
