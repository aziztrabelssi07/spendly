package com.spendly.app.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LocaleManager {


    fun apply(languageCode: String) {
        if (languageCode.isBlank()) return
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (current.equals(languageCode, ignoreCase = true) ||
            current.substringBefore('-').equals(languageCode.substringBefore('-'), ignoreCase = true)
        ) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageCode))
    }
}
