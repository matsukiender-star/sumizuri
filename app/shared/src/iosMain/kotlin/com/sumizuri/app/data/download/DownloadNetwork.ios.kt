package com.sumizuri.app.data.download

import platform.UIKit.UIDevice
import platform.UIKit.UIDeviceBatteryState

// The system does not tell an app whether the connection is metered without a monitor of the network, which is not written yet. Until then every connection counts as one that is not.
actual fun onUnmeteredNetwork(): Boolean = true

actual val canTellNetwork: Boolean = false

actual fun isCharging(): Boolean {
    val device = UIDevice.currentDevice
    device.batteryMonitoringEnabled = true
    return device.batteryState != UIDeviceBatteryState.UIDeviceBatteryStateUnplugged
}

actual val canTellCharging: Boolean = true

actual fun hasConnection(): Boolean = true

actual fun hasInternet(): Boolean = hasConnection()
