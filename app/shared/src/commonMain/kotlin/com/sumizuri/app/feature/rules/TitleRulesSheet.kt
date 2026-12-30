package com.sumizuri.app.feature.rules

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.model.Title
import com.sumizuri.app.data.model.rules.OwnRules
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.rules_reset
import com.sumizuri.app.shared.resources.rules_title
import com.sumizuri.app.shared.resources.rules_title_hint
import com.sumizuri.app.ui.kit.art.InkTextButton
import com.sumizuri.app.ui.kit.page.AppSheet
import com.sumizuri.app.ui.kit.setting.SettingsSection
import com.sumizuri.app.ui.kit.text.NoteText
import com.sumizuri.app.ui.language.stringResource
import kotlinx.coroutines.launch

// How one title is checked and saved when it does it in its own way. Every change is kept at once.
@Composable
fun TitleRulesSheet(title: Title, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val rules by remember(title.id) { container.rules.observeOf(title.id) }
        .collectAsStateWithLifecycle(OwnRules.None)
    val app = rememberUsualRules()
    val shelves by produceState(OwnRules.None, title.id) { value = container.rules.fromShelves(title) }
    fun keep(next: OwnRules) {
        scope.launch { container.rules.set(title.id, next) }
    }
    AppSheet(onDismiss, title = stringResource(Res.string.rules_title)) {
        NoteText(stringResource(Res.string.rules_title_hint), Modifier.padding(bottom = 4.dp))
        SettingsSection { ruleRows(rules, shelves.over(app), ::keep) }
        if (!rules.isEmpty) InkTextButton({ keep(OwnRules.None) }) { Text(stringResource(Res.string.rules_reset)) }
    }
}
