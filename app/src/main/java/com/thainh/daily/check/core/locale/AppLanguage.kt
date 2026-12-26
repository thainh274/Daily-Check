package com.thainh.daily.check.core.locale

import androidx.annotation.DrawableRes
import com.thainh.daily.check.R

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    @param:DrawableRes val flagRes: Int
) {
    VIETNAMESE("vi", "Tiếng Việt", "Vietnamese", R.drawable.ic_flag_vi),
    ENGLISH("en", "English", "English", R.drawable.ic_flag_en),
    HINDI("hi", "हिन्दी", "Hindi", R.drawable.ic_flag_hi),
    SPANISH("es", "Español", "Spanish", R.drawable.ic_flag_es),
    FRENCH("fr", "Français", "French", R.drawable.ic_flag_fr),
    ARABIC("ar", "العربية", "Arabic", R.drawable.ic_flag_ar),
    BENGALI("bn", "বাংলা", "Bengali", R.drawable.ic_flag_bn),
    RUSSIAN("ru", "Русский", "Russian", R.drawable.ic_flag_ru),
    PORTUGUESE("pt", "Português", "Portuguese", R.drawable.ic_flag_pt),
    INDONESIAN("in", "Bahasa Indonesia", "Indonesian", R.drawable.ic_flag_in),
    GERMAN("de", "Deutsch", "German", R.drawable.ic_flag_de),
    ITALIAN("it", "Italiano", "Italian", R.drawable.ic_flag_it),
    KOREAN("ko", "한국어", "Korean", R.drawable.ic_flag_ko);

    companion object {
        val DEFAULT = VIETNAMESE

        fun fromCode(code: String?): AppLanguage {
            val base = code?.trim()?.lowercase()?.substringBefore("-")?.substringBefore("_")
            val normalized = when (base) {
                "id" -> "in"
                else -> base
            }
            return entries.firstOrNull { it.code == normalized } ?: DEFAULT
        }
    }
}
