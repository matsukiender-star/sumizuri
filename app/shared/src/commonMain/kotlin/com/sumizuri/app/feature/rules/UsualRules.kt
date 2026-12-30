package com.sumizuri.app.feature.rules

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.download.downloadPrefs
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.data.settings.SettingKey
import kotlinx.coroutines.flow.combine

// What the settings of the app come to as rules, so a shelf or a title can show what it follows. How often a title is checked depends on more than one setting, so that part is left open.
@Composable
internal fun rememberUsualRules(): OwnRules {
    val settings = LocalAppContainer.current.settings
    val usual by remember(settings) {
        combine(settings.downloadPrefs(), settings.flag(SettingKey.UpdateNotify, true)) { saving, notify ->
            OwnRules(
                notify = notify,
                saveNew = saving.newChapters,
                newLimit = saving.newLimit,
                onlyStarted = saving.newOnlyStarted,
                ahead = saving.ahead,
                deleteAfter = saving.deleteAfter,
            )
        }
    }.collectAsStateWithLifecycle(OwnRules.None)
    return usual
}
