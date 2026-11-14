package com.hesham.pos.core.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

enum class AppLanguage(val tag: String) {
    ARABIC("ar"),
    ENGLISH("en");

    companion object {
        val DEFAULT = ARABIC

        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { tag?.startsWith(it.tag) == true } ?: DEFAULT
    }
}

/**
 * Per-app language, backed by AppCompatDelegate so the choice persists and
 * the layout direction (RTL for Arabic, LTR for English) follows automatically.
 */
object LocaleManager {

    fun current(): AppLanguage =
        AppLanguage.fromTag(AppCompatDelegate.getApplicationLocales().toLanguageTags())

    fun set(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }

    /** First launch: no explicit choice yet -> force Arabic regardless of the system language. */
    fun ensureDefault() {
        if (AppCompatDelegate.getApplicationLocales().isEmpty) set(AppLanguage.DEFAULT)
    }
}
