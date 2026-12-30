package com.sumizuri.app.ui.text

import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.localizedStringForCountryCode
import platform.Foundation.localizedStringForLanguageCode
import platform.Foundation.localizedStringForScriptCode

internal actual fun systemLanguageName(code: String): String =
    NSLocale.currentLocale.localizedStringForLanguageCode(code.substringBefore('-')).orEmpty()

internal actual fun systemPlaceName(code: String): String {
    val place = code.substringAfter('-', "").ifEmpty { return "" }
    val locale = NSLocale.currentLocale
    val name = if (place.length == ScriptLength) {
        locale.localizedStringForScriptCode(place)
    } else {
        locale.localizedStringForCountryCode(place.uppercase())
    }
    return name.orEmpty()
}

// A script has four letters, such as Hant, and a country two letters or three numbers.
private const val ScriptLength = 4
