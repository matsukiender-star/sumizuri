package com.sumizuri.app.source.jar

import com.notakari.hashiri.jar.PictureTool

// Whether extensions in JAR files can run on this device. They need Android 8, and on an iPhone the two files that come with the app.
internal expect val jarsRun: Boolean

// What opens and packs pictures for extensions that put scrambled pages back together, or null where the engine has a way of its own.
internal expect val jarPictures: PictureTool?
