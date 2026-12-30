package com.sumizuri.app.feature.rules

import com.sumizuri.app.shared.resources.rules_pace
import com.sumizuri.app.shared.resources.rules_notify
import com.sumizuri.app.shared.resources.download_new
import com.sumizuri.app.shared.resources.download_new_limit
import com.sumizuri.app.shared.resources.download_new_started
import com.sumizuri.app.shared.resources.download_ahead
import com.sumizuri.app.shared.resources.download_delete_after
import com.sumizuri.app.shared.resources.rules_yes
import com.sumizuri.app.shared.resources.rules_no
import com.sumizuri.app.shared.resources.rules_usual_is
import com.sumizuri.app.shared.resources.rules_usual
import com.sumizuri.app.shared.resources.Res
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Update
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.sumizuri.app.data.download.AheadChoices
import com.sumizuri.app.data.download.DeleteAfterChoices
import com.sumizuri.app.data.download.NewLimitChoices
import com.sumizuri.app.data.model.rules.CheckPace
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.feature.settings.data.aheadLabel
import com.sumizuri.app.feature.settings.data.deleteAfterLabel
import com.sumizuri.app.feature.settings.data.limitLabel
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingsRows
import com.sumizuri.app.ui.language.stringResource
import org.jetbrains.compose.resources.StringResource

// The rules a shelf or a title can have of its own, each with a first choice that follows the next one up. What that comes to is shown beside it where it is known.
internal fun SettingsRows.ruleRows(rules: OwnRules, usual: OwnRules, onChange: (OwnRules) -> Unit) {
    rule(Res.string.rules_pace, Icons.Outlined.Update, CheckPace.entries, rules.pace, usual.pace, {
        stringResource(it.label)
    }) { onChange(rules.copy(pace = it)) }
    yesOrNo(Res.string.rules_notify, Icons.Outlined.Notifications, rules.notify, usual.notify) {
        onChange(rules.copy(notify = it))
    }
    yesOrNo(Res.string.download_new, Icons.Outlined.Download, rules.saveNew, usual.saveNew) {
        onChange(rules.copy(saveNew = it))
    }
    // How new chapters are saved says nothing while none are.
    if (rules.saveNew ?: usual.saveNew != false) {
        rule(Res.string.download_new_limit, Icons.Outlined.FilterList, NewLimitChoices, rules.newLimit, usual.newLimit, {
            limitLabel(it)
        }) { onChange(rules.copy(newLimit = it)) }
        yesOrNo(
            Res.string.download_new_started,
            Icons.Outlined.PlayCircle,
            rules.onlyStarted,
            usual.onlyStarted,
        ) { onChange(rules.copy(onlyStarted = it)) }
    }
    rule(Res.string.download_ahead, Icons.Outlined.FastForward, AheadChoices, rules.ahead, usual.ahead, {
        aheadLabel(it)
    }) { onChange(rules.copy(ahead = it)) }
    rule(
        Res.string.download_delete_after,
        Icons.Outlined.AutoDelete,
        DeleteAfterChoices,
        rules.deleteAfter,
        usual.deleteAfter,
        { deleteAfterLabel(it) },
    ) { onChange(rules.copy(deleteAfter = it)) }
}

private fun SettingsRows.yesOrNo(
    title: StringResource,
    icon: ImageVector,
    now: Boolean?,
    usual: Boolean?,
    onSelect: (Boolean?) -> Unit,
) = rule(title, icon, listOf(true, false), now, usual, {
    stringResource(if (it) Res.string.rules_yes else Res.string.rules_no)
}, onSelect)

private fun <T : Any> SettingsRows.rule(
    title: StringResource,
    icon: ImageVector,
    options: List<T>,
    now: T?,
    usual: T?,
    label: @Composable (T) -> String,
    onSelect: (T?) -> Unit,
) = padded {
    // A value from another version that is not among the choices still shows as what it is.
    val all = listOf<T?>(null) + options + listOfNotNull(now?.takeIf { it !in options })
    ChoiceSetting(title, all, now, { choice ->
        when {
            choice != null -> label(choice)
            usual != null -> stringResource(Res.string.rules_usual_is, label(usual))
            else -> stringResource(Res.string.rules_usual)
        }
    }, icon = icon, onSelect = onSelect)
}
