package com.thainh.daily.check.core.locale

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import java.util.Locale

object LanguageManager {

    private const val PREF_NAME = "daily_check_locale_prefs"
    private const val KEY_LANG_CODE = "key_lang_code"
    private const val KEY_LANGUAGE_SELECTED = "key_language_selected"
    private const val KEY_THEME_MODE = "key_theme_mode"
    private const val KEY_BG_THEME = "key_bg_theme"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getLanguageCode(context: Context): String {
        return prefs(context).getString(KEY_LANG_CODE, AppLanguage.DEFAULT.code)
            ?: AppLanguage.DEFAULT.code
    }

    fun getLanguage(context: Context): AppLanguage {
        return AppLanguage.fromCode(getLanguageCode(context))
    }

    fun isLanguageSelected(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_LANGUAGE_SELECTED, false)
    }

    fun saveAndApplyLanguage(context: Context, code: String, markSelected: Boolean = true) {
        val lang = AppLanguage.fromCode(code)
        prefs(context).edit {
            putString(KEY_LANG_CODE, lang.code)
            if (markSelected) {
                putBoolean(KEY_LANGUAGE_SELECTED, true)
            }
        }
        applyAppLocale(lang.code)
    }

    fun applySavedLocaleOnStart(context: Context) {
        val code = getLanguageCode(context)
        applyAppLocale(code)
    }

    fun applyAppLocale(code: String) {
        val bcp47 = if (code == "in") "id" else code
        val localeList = LocaleListCompat.forLanguageTags(bcp47)
        if (AppCompatDelegate.getApplicationLocales() != localeList) {
            AppCompatDelegate.setApplicationLocales(localeList)
        }
    }

    fun wrapContext(base: Context): Context {
        val code = getLanguageCode(base)
        val locale = if (code == "in") Locale.forLanguageTag("id") else Locale.forLanguageTag(code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun getSavedThemeMode(context: Context): Int {
        return prefs(context).getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }

    fun saveAndApplyThemeMode(context: Context, nightMode: Int) {
        prefs(context).edit { putInt(KEY_THEME_MODE, nightMode) }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    fun getSavedBackgroundKey(context: Context): String {
        return prefs(context).getString(KEY_BG_THEME, "AURORA") ?: "AURORA"
    }

    fun saveBackgroundKey(context: Context, key: String) {
        prefs(context).edit { putString(KEY_BG_THEME, key) }
    }
}
