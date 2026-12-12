package com.sumizuri.app.feature.settings.system

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explicit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sumizuri.app.data.LocalAppContainer
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.hide_age_rated
import com.sumizuri.app.shared.resources.hide_age_rated_hint
import com.sumizuri.app.ui.kit.page.TopBarButton
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

// Hides the titles and sources for adults everywhere they show. It is one setting, offered in Security, in the display of the library and in the bars of Browse.
@Composable
fun AgeLimitChoice() {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val chosen by remember(container) {
        container.settings.number(SettingKey.HideFromAge, 0)
    }.collectAsStateWithLifecycle(0)
    SwitchSetting(Res.string.hide_age_rated, chosen > 0, { on ->
        scope.launch { container.settings.setNumber(SettingKey.HideFromAge, if (on) AdultAge else 0) }
    }, Res.string.hide_age_rated_hint)
}

// The age titles for adults are rated for.
private const val AdultAge = 18

// The same setting as a button in the bar of Browse: the sign of adult content, lit while titles for adults are hidden, with its name shown when the pointer rests on it and "+18" beside it on a wide window, so the sign alone is never the only word.
@Composable
fun AgeLimitButton() {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val chosen by remember(container) {
        container.settings.number(SettingKey.HideFromAge, 0)
    }.collectAsStateWithLifecycle(0)
    val hiding = chosen > 0
    TopBarButton(
        { scope.launch { container.settings.setNumber(SettingKey.HideFromAge, if (hiding) 0 else AdultAge) } },
        Icons.Outlined.Explicit,
        stringResource(Res.string.hide_age_rated),
        shortLabel = "+18",
        selected = hiding,
        toggle = true,
    )
}
