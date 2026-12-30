package com.sumizuri.app.source.jar

import com.notakari.hashiri.jar.PictureTool
import platform.Foundation.NSBundle

internal actual val jarsRun: Boolean = NSBundle.mainBundle.pathForResource("java-parts", "zip") != null

internal actual val jarPictures: PictureTool? = SkiaPictures
