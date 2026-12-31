package com.sumizuri.app.ui.kit.input

// Whether the platform can read a screenshot straight from the system clipboard.
expect val canPasteImage: Boolean

// Reads an image from the system clipboard, or returns null when there is none.
expect suspend fun readClipboardImage(): ByteArray?
