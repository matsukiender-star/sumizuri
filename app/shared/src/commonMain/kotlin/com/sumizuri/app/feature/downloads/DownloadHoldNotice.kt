package com.sumizuri.app.feature.downloads

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SdCardAlert
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sumizuri.app.data.download.DownloadHold
import com.sumizuri.app.shared.resources.Res
import com.sumizuri.app.shared.resources.download_hold_charging
import com.sumizuri.app.shared.resources.download_hold_hours
import com.sumizuri.app.shared.resources.download_hold_limit
import com.sumizuri.app.shared.resources.download_hold_offline
import com.sumizuri.app.shared.resources.download_hold_space
import com.sumizuri.app.shared.resources.download_paused_notice
import com.sumizuri.app.shared.resources.download_wifi_waiting
import com.sumizuri.app.shared.resources.place_downloads_missing
import com.sumizuri.app.ui.kit.art.Notice
import com.sumizuri.app.ui.language.stringResource

// Why nothing is being saved while chapters wait. A tap goes on when it was paused, opens the places when the one for downloads is not there or full, and opens the options when one of them makes it wait.
@Composable
internal fun HoldNotice(
    hold: DownloadHold?,
    // The hour the queue may run again from, for a queue that waits for it.
    from: Int,
    onResume: () -> Unit,
    onOpenPlaces: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val text = when (hold) {
        null -> stringResource(Res.string.download_paused_notice)
        DownloadHold.Offline -> stringResource(Res.string.download_hold_offline)
        DownloadHold.Wifi -> stringResource(Res.string.download_wifi_waiting)
        DownloadHold.Place -> stringResource(Res.string.place_downloads_missing)
        DownloadHold.Space -> stringResource(Res.string.download_hold_space)
        DownloadHold.Charging -> stringResource(Res.string.download_hold_charging)
        DownloadHold.Hours -> stringResource(Res.string.download_hold_hours, from)
        DownloadHold.Limit -> stringResource(Res.string.download_hold_limit)
    }
    val icon = when (hold) {
        null -> Icons.Outlined.PlayArrow
        DownloadHold.Offline -> Icons.Outlined.CloudOff
        DownloadHold.Wifi -> Icons.Outlined.WifiOff
        DownloadHold.Place -> Icons.Outlined.FolderOff
        DownloadHold.Space -> Icons.Outlined.SdCardAlert
        DownloadHold.Charging -> Icons.Outlined.BatteryChargingFull
        DownloadHold.Hours -> Icons.Outlined.Schedule
        DownloadHold.Limit -> Icons.Outlined.DataUsage
    }
    val tapped = when (hold) {
        null -> Modifier.clickable(onClick = onResume)
        DownloadHold.Place, DownloadHold.Space -> Modifier.clickable(onClick = onOpenPlaces)
        DownloadHold.Offline -> Modifier
        else -> Modifier.clickable(onClick = onOptions)
    }
    if (hold == DownloadHold.Place || hold == DownloadHold.Space) {
        Notice(text, modifier.then(tapped), icon, colors.error, colors.error.copy(alpha = 0.12f))
    } else {
        Notice(text, modifier.then(tapped), icon)
    }
}
