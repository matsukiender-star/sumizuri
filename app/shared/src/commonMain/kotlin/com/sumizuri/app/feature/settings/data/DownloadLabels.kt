package com.sumizuri.app.feature.settings.data

import androidx.compose.runtime.Composable
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.chapters_count
import com.sumizuri.app.shared.resources.count_off
import com.sumizuri.app.shared.resources.download_delete_keep
import com.sumizuri.app.shared.resources.download_delete_never
import com.sumizuri.app.shared.resources.download_delete_now
import com.sumizuri.app.shared.resources.download_no_limit
import com.sumizuri.app.shared.resources.update_day_one
import com.sumizuri.app.shared.resources.update_days
import com.sumizuri.app.ui.language.pluralStringResource
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.text.byteSizeText

// The words of the choices of saving chapters, shared by their page and the rules of shelves and titles.
@Composable
internal fun aheadLabel(count: Int): String =
    if (count == 0) stringResource(Res.string.count_off) else chaptersText(count)

@Composable
internal fun limitLabel(count: Int): String =
    if (count == 0) stringResource(Res.string.download_no_limit) else chaptersText(count)

// When read chapters leave the device: never, as soon as they are read, or once that many newer ones are read.
@Composable
internal fun deleteAfterLabel(kept: Int): String = when {
    kept < 0 -> stringResource(Res.string.download_delete_never)
    kept == 0 -> stringResource(Res.string.download_delete_now)
    else -> pluralStringResource(Res.plurals.download_delete_keep, kept, kept)
}

// A number of days, with other words for none.
@Composable
internal fun daysLabel(days: Int, none: String): String = when (days) {
    0 -> none
    1 -> stringResource(Res.string.update_day_one)
    else -> stringResource(Res.string.update_days, days)
}

// Room in megabytes, with 0 for no limit.
@Composable
internal fun roomLabel(mb: Int): String =
    if (mb == 0) stringResource(Res.string.download_no_limit) else byteSizeText(mb * 1024L * 1024)

@Composable
private fun chaptersText(count: Int): String = pluralStringResource(Res.plurals.chapters_count, count, count)
