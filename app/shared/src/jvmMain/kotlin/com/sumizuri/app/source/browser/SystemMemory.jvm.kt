package com.sumizuri.app.source.browser

import com.sun.management.OperatingSystemMXBean
import java.lang.management.ManagementFactory

// The Java of the app reads the memory of the computer on Linux, Windows and a Mac alike.
internal actual fun totalSystemRamBytes(): Long? = runCatching {
    (ManagementFactory.getOperatingSystemMXBean() as? OperatingSystemMXBean)?.totalMemorySize?.takeIf { it > 0L }
}.getOrNull()
