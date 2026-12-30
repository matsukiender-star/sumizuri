package com.sumizuri.app.data.model.rules

import com.sumizuri.app.data.text.enumNamed
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.pace_always
import com.sumizuri.app.shared.resources.pace_daily
import com.sumizuri.app.shared.resources.pace_monthly
import com.sumizuri.app.shared.resources.pace_never
import com.sumizuri.app.shared.resources.pace_weekly
import org.jetbrains.compose.resources.StringResource

// How often a title is asked for new chapters when it does not follow the usual choices: at every check, after that many days, or never.
enum class CheckPace(val label: StringResource, val days: Int) {
    Always(Res.string.pace_always, 0),
    Daily(Res.string.pace_daily, 1),
    Weekly(Res.string.pace_weekly, 7),
    Monthly(Res.string.pace_monthly, 30),
    Never(Res.string.pace_never, -1),
}

// What a shelf or a title does in its own way. A part that is null follows the next one up: a title follows its shelves, and a shelf follows the settings of the app.
data class OwnRules(
    val pace: CheckPace? = null,
    // Whether new chapters are told about in a notice.
    val notify: Boolean? = null,
    // Whether new chapters are saved to the device, the most of them at one check with 0 for all, and whether only once a chapter is read.
    val saveNew: Boolean? = null,
    val newLimit: Int? = null,
    val onlyStarted: Boolean? = null,
    // How many chapters after the open one are saved while reading.
    val ahead: Int? = null,
    // How many read chapters stay on the device, or -1 for every one.
    val deleteAfter: Int? = null,
) {
    val isEmpty: Boolean get() = this == None

    // These rules, with the parts left open taken from the ones after them.
    fun over(next: OwnRules) = OwnRules(
        pace ?: next.pace,
        notify ?: next.notify,
        saveNew ?: next.saveNew,
        newLimit ?: next.newLimit,
        onlyStarted ?: next.onlyStarted,
        ahead ?: next.ahead,
        deleteAfter ?: next.deleteAfter,
    )

    // The rules as text, one part to a line, with the parts left open left out.
    fun write(): String = listOfNotNull(
        pace?.let { "pace=${it.name}" },
        notify?.let { "notify=$it" },
        saveNew?.let { "saveNew=$it" },
        newLimit?.let { "newLimit=$it" },
        onlyStarted?.let { "onlyStarted=$it" },
        ahead?.let { "ahead=$it" },
        deleteAfter?.let { "deleteAfter=$it" },
    ).joinToString("\n")

    companion object {
        val None = OwnRules()

        fun read(text: String?): OwnRules {
            if (text.isNullOrBlank()) return None
            val parts = text.lines().associate { it.substringBefore('=') to it.substringAfter('=', "") }
            fun flag(name: String) = parts[name]?.toBooleanStrictOrNull()
            fun number(name: String) = parts[name]?.toIntOrNull()
            return OwnRules(
                pace = parts["pace"]?.let { enumNamed<CheckPace>(it) },
                notify = flag("notify"),
                saveNew = flag("saveNew"),
                newLimit = number("newLimit")?.coerceAtLeast(0),
                onlyStarted = flag("onlyStarted"),
                ahead = number("ahead")?.coerceAtLeast(0),
                deleteAfter = number("deleteAfter")?.coerceAtLeast(-1),
            )
        }
    }
}
