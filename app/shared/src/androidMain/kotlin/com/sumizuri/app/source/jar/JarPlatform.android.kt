package com.sumizuri.app.source.jar

import android.os.Build
import com.notakari.hashiri.jar.PictureTool

internal actual val jarsRun: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

internal actual val jarPictures: PictureTool? = null
