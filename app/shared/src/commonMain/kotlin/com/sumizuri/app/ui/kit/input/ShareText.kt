package com.sumizuri.app.ui.kit.input

import androidx.compose.runtime.Composable

// Suki: sends a text with the share sheet of the system, such as a link to a chat. Null where there is none, and then the text is copied.
@Composable
expect fun rememberTextSharer(): ((String) -> Unit)?
