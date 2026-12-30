package com.sumizuri.app.data.sync

import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.update_why_aside
import com.sumizuri.app.shared.resources.update_why_completed
import com.sumizuri.app.shared.resources.update_why_not_due
import com.sumizuri.app.shared.resources.update_why_not_started
import com.sumizuri.app.shared.resources.update_why_not_yet
import com.sumizuri.app.shared.resources.update_why_rule
import com.sumizuri.app.shared.resources.update_why_source
import com.sumizuri.app.shared.resources.update_why_unread
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

// Why a check left a title out.
enum class SkipWhy(val label: StringResource) {
    Source(Res.string.update_why_source),
    Rule(Res.string.update_why_rule),
    NotYet(Res.string.update_why_not_yet),
    Completed(Res.string.update_why_completed),
    NotStarted(Res.string.update_why_not_started),
    Unread(Res.string.update_why_unread),
    Aside(Res.string.update_why_aside),
    NotDue(Res.string.update_why_not_due),
}

// What a check of the whole library did: when it ended, how many titles were asked, the new chapters by title, the titles that could not be reached with why, how many were left when the connection was lost, and the titles left out with why.
@Serializable
data class UpdateReport(
    val at: Long,
    val checked: Int,
    val found: Map<Long, Int> = emptyMap(),
    val failed: Map<Long, String> = emptyMap(),
    val unchecked: Int = 0,
    val skipped: Map<SkipWhy, List<Long>> = emptyMap(),
)
