package com.sumizuri.app.data.download

import com.sumizuri.app.data.local.LocalSources
import com.sumizuri.app.data.model.Kind

// Why a chapter could not be saved, in words for the page of downloads. One that lasts, such as a source that is not installed, is not tried again by itself.
class DownloadProblem(message: String, val challengeUrl: String? = null, val lasting: Boolean = false) :
    Exception(message)

// Whether the chapters of a title can be saved to the device. Files that are on the device already need no saving.
fun canBeSaved(kind: Kind, sourceId: String?): Boolean = !LocalSources.isLocal(sourceId)
