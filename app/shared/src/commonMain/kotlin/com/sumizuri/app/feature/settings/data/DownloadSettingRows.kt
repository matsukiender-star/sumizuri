package com.sumizuri.app.feature.settings.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.SwapVert
import com.sumizuri.app.data.download.ChaptersAtOnceChoices
import com.sumizuri.app.data.download.DeleteAfterChoices
import com.sumizuri.app.data.download.DeleteDaysChoices
import com.sumizuri.app.data.download.DownloadPrefs
import com.sumizuri.app.data.download.KeepFreeChoices
import com.sumizuri.app.data.download.MostRoomChoices
import com.sumizuri.app.data.download.NewLimitChoices
import com.sumizuri.app.data.download.PagesAtOnceChoices
import com.sumizuri.app.data.download.PerSourceChoices
import com.sumizuri.app.data.download.QueueOrder
import com.sumizuri.app.data.download.RestChoices
import com.sumizuri.app.data.download.TriesChoices
import com.sumizuri.app.data.model.Kind
import com.sumizuri.app.data.settings.SettingKey
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_chapters_at_once
import com.sumizuri.app.shared.resources.download_delete_after
import com.sumizuri.app.shared.resources.download_delete_days
import com.sumizuri.app.shared.resources.download_delete_never
import com.sumizuri.app.shared.resources.download_delete_on_mark
import com.sumizuri.app.shared.resources.download_delete_on_mark_hint
import com.sumizuri.app.shared.resources.download_keep_bookmarked
import com.sumizuri.app.shared.resources.download_keep_bookmarked_hint
import com.sumizuri.app.shared.resources.download_keep_favorites
import com.sumizuri.app.shared.resources.download_keep_favorites_hint
import com.sumizuri.app.shared.resources.download_keep_free
import com.sumizuri.app.shared.resources.download_make_room
import com.sumizuri.app.shared.resources.download_make_room_hint
import com.sumizuri.app.shared.resources.download_most_room
import com.sumizuri.app.shared.resources.download_new
import com.sumizuri.app.shared.resources.download_new_favorites
import com.sumizuri.app.shared.resources.download_new_hint
import com.sumizuri.app.shared.resources.download_new_kinds
import com.sumizuri.app.shared.resources.download_new_kinds_hint
import com.sumizuri.app.shared.resources.download_new_limit
import com.sumizuri.app.shared.resources.download_new_started
import com.sumizuri.app.shared.resources.download_new_started_hint
import com.sumizuri.app.shared.resources.download_order
import com.sumizuri.app.shared.resources.download_pages_at_once
import com.sumizuri.app.shared.resources.download_per_source
import com.sumizuri.app.shared.resources.download_per_source_hint
import com.sumizuri.app.shared.resources.download_rest
import com.sumizuri.app.shared.resources.download_rest_hint
import com.sumizuri.app.shared.resources.download_rest_none
import com.sumizuri.app.shared.resources.download_seconds
import com.sumizuri.app.shared.resources.download_tries
import com.sumizuri.app.shared.resources.download_tries_hint
import com.sumizuri.app.shared.resources.download_try_again
import com.sumizuri.app.shared.resources.download_used
import com.sumizuri.app.ui.kit.setting.ChipsSetting
import com.sumizuri.app.ui.kit.setting.ChoiceSetting
import com.sumizuri.app.ui.kit.setting.SettingsRows
import com.sumizuri.app.ui.kit.setting.SwitchSetting
import com.sumizuri.app.ui.language.stringResource
import com.sumizuri.app.ui.text.byteSizeText

// The value of a setting that is kept as text under its key.
private typealias Keep = (key: String, value: String) -> Unit

// Which new chapters a check of the library saves by itself.
internal fun SettingsRows.newChapterRows(now: DownloadPrefs, keep: Keep) {
    padded {
        SwitchSetting(
            Res.string.download_new,
            now.newChapters,
            { keep(SettingKey.DownloadNew, it.toString()) },
            Res.string.download_new_hint,
        )
    }
    // The kinds count for saving ahead too, so they stay while new chapters are not saved.
    padded {
        ChipsSetting(
            stringResource(Res.string.download_new_kinds),
            Kind.entries.map { it.name to stringResource(it.label) },
            now.newKinds.mapTo(HashSet()) { it.name },
            { name ->
                val kind = Kind.valueOf(name)
                val next = if (kind in now.newKinds) now.newKinds - kind else now.newKinds + kind
                keep(SettingKey.DownloadNewKinds, next.joinToString(",") { it.name })
            },
            hint = stringResource(Res.string.download_new_kinds_hint),
            icon = Icons.Outlined.Category,
        )
    }
    if (!now.newChapters) return
    padded {
        SwitchSetting(
            Res.string.download_new_started,
            now.newOnlyStarted,
            { keep(SettingKey.DownloadNewStarted, it.toString()) },
            Res.string.download_new_started_hint,
        )
    }
    padded {
        SwitchSetting(
            Res.string.download_new_favorites,
            now.newOnlyFavorites,
            { keep(SettingKey.DownloadNewFavorites, it.toString()) },
            icon = Icons.Outlined.FavoriteBorder,
        )
    }
    padded {
        ChoiceSetting(Res.string.download_new_limit, NewLimitChoices, now.newLimit, {
            limitLabel(it)
        }) { keep(SettingKey.DownloadNewLimit, it.toString()) }
    }
}

// When read chapters are taken off the device, and which stay.
internal fun SettingsRows.deleteRows(now: DownloadPrefs, keep: Keep) {
    padded {
        ChoiceSetting(Res.string.download_delete_after, DeleteAfterChoices, now.deleteAfter, {
            deleteAfterLabel(it)
        }) { keep(SettingKey.DownloadDeleteAfter, it.toString()) }
    }
    padded {
        ChoiceSetting(Res.string.download_delete_days, DeleteDaysChoices, now.deleteDays, {
            daysLabel(it, stringResource(Res.string.download_delete_never))
        }, icon = Icons.Outlined.AutoDelete) { keep(SettingKey.DownloadDeleteDays, it.toString()) }
    }
    padded {
        SwitchSetting(
            Res.string.download_delete_on_mark,
            now.deleteOnMark,
            { keep(SettingKey.DownloadDeleteOnMark, it.toString()) },
            Res.string.download_delete_on_mark_hint,
        )
    }
    if (now.deleteAfter < 0 && now.deleteDays == 0 && !now.deleteOnMark && !now.makeRoom) return
    padded {
        SwitchSetting(
            Res.string.download_keep_bookmarked,
            now.keepBookmarked,
            { keep(SettingKey.DownloadKeepBookmarked, it.toString()) },
            Res.string.download_keep_bookmarked_hint,
        )
    }
    padded {
        SwitchSetting(
            Res.string.download_keep_favorites,
            now.keepFavorites,
            { keep(SettingKey.DownloadKeepFavorites, it.toString()) },
            Res.string.download_keep_favorites_hint,
            icon = Icons.Outlined.FavoriteBorder,
        )
    }
}

// How the queue runs: its order, how much at once, the rest between chapters and the tries after a failure.
internal fun SettingsRows.speedRows(now: DownloadPrefs, keep: Keep) {
    padded {
        ChoiceSetting(Res.string.download_order, QueueOrder.entries, now.order, {
            stringResource(it.label)
        }, icon = Icons.Outlined.SwapVert) { keep(SettingKey.DownloadOrder, it.name) }
    }
    padded {
        ChoiceSetting(Res.string.download_chapters_at_once, ChaptersAtOnceChoices, now.chaptersAtOnce, {
            it.toString()
        }) { keep(SettingKey.DownloadChaptersAtOnce, it.toString()) }
    }
    if (now.chaptersAtOnce > 1) {
        padded {
            ChoiceSetting(Res.string.download_per_source, PerSourceChoices, now.perSource, {
                it.toString()
            }, hint = Res.string.download_per_source_hint, icon = Icons.Outlined.Dns) {
                keep(SettingKey.DownloadPerSource, it.toString())
            }
        }
    }
    padded {
        ChoiceSetting(Res.string.download_pages_at_once, PagesAtOnceChoices, now.pagesAtOnce, {
            it.toString()
        }) { keep(SettingKey.DownloadPagesAtOnce, it.toString()) }
    }
    padded {
        ChoiceSetting(Res.string.download_rest, RestChoices, now.restSeconds, {
            if (it == 0) {
                stringResource(Res.string.download_rest_none)
            } else {
                stringResource(Res.string.download_seconds, it)
            }
        }, hint = Res.string.download_rest_hint, icon = Icons.Outlined.HourglassEmpty) {
            keep(SettingKey.DownloadRest, it.toString())
        }
    }
    padded {
        SwitchSetting(
            Res.string.download_try_again,
            now.tryAgain,
            { keep(SettingKey.DownloadTryAgain, it.toString()) },
        )
    }
    if (!now.tryAgain) return
    padded {
        ChoiceSetting(Res.string.download_tries, TriesChoices, now.tries, {
            it.toString()
        }, hint = Res.string.download_tries_hint, icon = Icons.Outlined.Repeat) {
            keep(SettingKey.DownloadTries, it.toString())
        }
    }
}

// How much room saved chapters may take, and what happens once it is used up.
internal fun SettingsRows.roomRows(now: DownloadPrefs, used: Long, keep: Keep) {
    padded {
        ChoiceSetting(
            stringResource(Res.string.download_most_room),
            MostRoomChoices,
            now.mostRoomMb,
            { roomLabel(it) },
            hint = stringResource(Res.string.download_used, byteSizeText(used)),
            icon = Icons.Outlined.DataUsage,
        ) { keep(SettingKey.DownloadMostRoom, it.toString()) }
    }
    if (now.mostRoomMb > 0) {
        padded {
            SwitchSetting(
                Res.string.download_make_room,
                now.makeRoom,
                { keep(SettingKey.DownloadMakeRoom, it.toString()) },
                Res.string.download_make_room_hint,
                icon = Icons.Outlined.CleaningServices,
            )
        }
    }
    padded {
        ChoiceSetting(Res.string.download_keep_free, KeepFreeChoices, now.keepFreeMb, {
            roomLabel(it)
        }, icon = Icons.Outlined.SdStorage) { keep(SettingKey.DownloadKeepFree, it.toString()) }
    }
}
