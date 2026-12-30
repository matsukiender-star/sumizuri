package com.sumizuri.app.feature.rules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.feature.settings.SettingsPageFrame
import com.sumizuri.app.feature.settings.data.aheadLabel
import com.sumizuri.app.feature.settings.data.deleteAfterLabel
import com.sumizuri.app.feature.settings.data.limitLabel
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_ahead
import com.sumizuri.app.shared.resources.download_delete_after
import com.sumizuri.app.shared.resources.download_new
import com.sumizuri.app.shared.resources.download_new_limit
import com.sumizuri.app.shared.resources.download_new_started
import com.sumizuri.app.shared.resources.rules_group_shelves
import com.sumizuri.app.shared.resources.rules_group_titles
import com.sumizuri.app.shared.resources.rules_no
import com.sumizuri.app.shared.resources.rules_none
import com.sumizuri.app.shared.resources.rules_notify
import com.sumizuri.app.shared.resources.rules_own_page
import com.sumizuri.app.shared.resources.rules_own_page_hint
import com.sumizuri.app.shared.resources.rules_pace
import com.sumizuri.app.shared.resources.rules_reset
import com.sumizuri.app.shared.resources.rules_yes
import com.sumizuri.app.ui.kit.card.ListChevron
import com.sumizuri.app.ui.kit.setting.SettingIcon
import com.sumizuri.app.ui.kit.setting.SettingRow
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.text.NoteText
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch

// Every shelf and title that is checked or saved in its own way, with what it does, so none is forgotten. A tap changes the rules, and the cross of a title gives it the usual ones back.
@Composable
fun OwnRulesRoute(onBack: () -> Unit, onOpenShelf: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val shelves by container.categories.categories.collectAsStateWithLifecycle(null)
    val ruled by container.rules.titles.collectAsStateWithLifecycle(null)
    val library by container.library.library.collectAsStateWithLifecycle(emptyList())
    var changing by remember { mutableStateOf<Title?>(null) }
    val ownShelves = shelves.orEmpty().filter { !it.rules.isEmpty }
    val ownTitles = remember(ruled, library) {
        library.filter { it.id in ruled.orEmpty() }.sortedBy { it.name.lowercase() }
    }
    SettingsPageFrame(Res.string.rules_own_page, onBack, subtitle = Res.string.rules_own_page_hint) {
        if (shelves != null && ruled != null && ownShelves.isEmpty() && ownTitles.isEmpty()) {
            NoteText(stringResource(Res.string.rules_none))
        }
        if (ownShelves.isNotEmpty()) {
            SettingsSection(Res.string.rules_group_shelves) {
                for (shelf in ownShelves) {
                    row {
                        SettingRow(
                            shelf.name,
                            subtitle = rulesText(shelf.rules),
                            subtitleLines = 3,
                            leading = {
                                SettingIcon(shelf.icon?.outlined ?: Icons.AutoMirrored.Outlined.Label)
                            },
                            trailing = { ListChevron() },
                            onClick = { onOpenShelf(shelf.id) },
                        )
                    }
                }
            }
        }
        if (ownTitles.isNotEmpty()) {
            SettingsSection(Res.string.rules_group_titles) {
                for (title in ownTitles) {
                    row {
                        SettingRow(
                            title.name,
                            subtitle = rulesText(ruled?.get(title.id) ?: OwnRules.None),
                            subtitleLines = 3,
                            trailing = {
                                IconButton({ scope.launch { container.rules.set(title.id, OwnRules.None) } }) {
                                    Icon(Icons.Outlined.Close, stringResource(Res.string.rules_reset))
                                }
                            },
                            onClick = { changing = title },
                        )
                    }
                }
            }
        }
    }
    changing?.let { TitleRulesSheet(it) { changing = null } }
}

// The rules in a few words, only the parts that are set.
@Composable
private fun rulesText(rules: OwnRules): String = listOfNotNull(
    rules.pace?.let { stringResource(Res.string.rules_pace) + ": " + stringResource(it.label) },
    rules.notify?.let { stringResource(Res.string.rules_notify) + ": " + yesNo(it) },
    rules.saveNew?.let { stringResource(Res.string.download_new) + ": " + yesNo(it) },
    rules.newLimit?.let { stringResource(Res.string.download_new_limit) + ": " + limitLabel(it) },
    rules.onlyStarted?.let { stringResource(Res.string.download_new_started) + ": " + yesNo(it) },
    rules.ahead?.let { stringResource(Res.string.download_ahead) + ": " + aheadLabel(it) },
    rules.deleteAfter?.let { stringResource(Res.string.download_delete_after) + ": " + deleteAfterLabel(it) },
).joinToString(" · ")

@Composable
private fun yesNo(on: Boolean): String = stringResource(if (on) Res.string.rules_yes else Res.string.rules_no)
