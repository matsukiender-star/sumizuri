package com.sumizuri.app.data.download

import com.sumizuri.app.data.text.nowMillis

// How many bytes a megabyte is, as the choices of room are kept in megabytes.
internal const val MbBytes = 1024L * 1024

// Why chapters wait in the queue while it is not paused: there is no connection, only Wi-Fi may be used and there is none, the device must charge first, it is not the time of day for it, the place they are saved to is not there, it is full, or the saved chapters take all the room they may.
enum class DownloadHold { Offline, Wifi, Charging, Hours, Place, Space, Limit }

// What holds the queue now, or null when nothing does.
internal fun downloadHold(files: DownloadFiles, prefs: DownloadPrefs, savedBytes: Long): DownloadHold? = when {
    !files.ready -> DownloadHold.Place
    !hasConnection() -> DownloadHold.Offline
    prefs.wifiOnly && !onUnmeteredNetwork() -> DownloadHold.Wifi
    prefs.charging && !isCharging() -> DownloadHold.Charging
    !prefs.window.isOpen(nowMillis()) -> DownloadHold.Hours
    (files.free() ?: Long.MAX_VALUE) < prefs.keepFreeMb * MbBytes -> DownloadHold.Space
    prefs.mostRoomMb > 0 && savedBytes >= prefs.mostRoomMb * MbBytes -> DownloadHold.Limit
    else -> null
}
