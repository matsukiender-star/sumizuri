package com.sumizuri.app.feature.rules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Schedule
import com.sumizuri.app.data.model.rules.DayWindow
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.window_from
import com.sumizuri.app.shared.resources.window_title
import com.sumizuri.app.shared.resources.window_to
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingsRows
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import org.jetbrains.compose.resources.StringResource

// The hours a switch starts with: the night, when a device is seldom in use.
private val Night = DayWindow(22, 7)

private fun hourText(hour: Int) = "${hour.toString().padStart(2, '0')}:00"

// The hours of the day something may run in: a switch, and once it is on the hour it begins and the hour it ends.
internal fun SettingsRows.windowRows(window: DayWindow, hint: StringResource, onChange: (DayWindow) -> Unit) {
    padded {
        SwitchSetting(
            Res.string.window_title,
            !window.allDay,
            { on -> onChange(if (on) Night else DayWindow()) },
            hint,
            icon = Icons.Outlined.Bedtime,
        )
    }
    if (window.allDay) return
    val hours = (0..23).toList()
    padded {
        ChoiceSetting(Res.string.window_from, hours.filter { it != window.to }, window.from, {
            hourText(it)
        }, icon = Icons.Outlined.Schedule) { onChange(window.copy(from = it)) }
    }
    padded {
        ChoiceSetting(Res.string.window_to, hours.filter { it != window.from }, window.to, {
            hourText(it)
        }, icon = Icons.Outlined.Schedule) { onChange(window.copy(to = it)) }
    }
}
