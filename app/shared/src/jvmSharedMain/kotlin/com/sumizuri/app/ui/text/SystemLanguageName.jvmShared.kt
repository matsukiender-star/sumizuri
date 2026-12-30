package com.sumizuri.app.ui.text

import java.util.Locale

internal actual fun systemLanguageName(code: String): String = Locale.forLanguageTag(code).displayLanguage

internal actual fun systemPlaceName(code: String): String =
    Locale.forLanguageTag(code).let { it.displayCountry.ifEmpty { it.displayScript } }
