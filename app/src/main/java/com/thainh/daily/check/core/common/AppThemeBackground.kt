package com.thainh.daily.check.core.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.thainh.daily.check.R

enum class AppThemeBackground(
    val key: String,
    @param:StringRes val titleRes: Int,
    @param:DrawableRes val drawableRes: Int,
    val previewColorHex: String
) {
    AURORA("AURORA", R.string.bg_aurora, R.drawable.bg_theme_aurora, "#6366F1"),
    TET_BLOSSOM("TET_BLOSSOM", R.string.bg_tet, R.drawable.bg_theme_tet, "#F97316"),
    OCEAN("OCEAN", R.string.bg_ocean, R.drawable.bg_theme_ocean, "#06B6D4"),
    FOREST("FOREST", R.string.bg_forest, R.drawable.bg_theme_forest, "#10B981"),
    MINIMAL("MINIMAL", R.string.bg_minimal, R.drawable.bg_theme_minimal, "#64748B");

    companion object {
        fun fromKey(key: String?): AppThemeBackground =
            entries.firstOrNull { it.key == key } ?: AURORA
    }
}
