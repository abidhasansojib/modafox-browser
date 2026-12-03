package org.modafox.browser.browser.reader

import android.content.SharedPreferences
import androidx.core.content.edit
import org.modafox.browser.ui.theme.ThemeMode

data class ReaderSettings(
    val fontSize: Int = DEFAULT_FONT_SIZE,
    val font: String = FONT_SERIF,
    val theme: String = THEME_AUTO,
    val lineSpacing: String = SPACING_NORMAL,
    val width: String = WIDTH_MEDIUM
) {
    fun resolved(appTheme: String): ReaderSettings =
        if (theme == THEME_AUTO) copy(theme = if (ThemeMode.isLight(appTheme)) THEME_LIGHT else THEME_DARK) else this

    fun fragment(appTheme: String): String {
        val s = resolved(appTheme)
        return "fs=${s.fontSize}&font=${s.font}&theme=${s.theme}&lh=${s.lineSpacing}&width=${s.width}"
    }

    fun save(prefs: SharedPreferences) = prefs.edit {
        putInt(KEY_FONT_SIZE, fontSize)
        putString(KEY_FONT, font)
        putString(KEY_THEME, theme)
        putString(KEY_SPACING, lineSpacing)
        putString(KEY_WIDTH, width)
    }

    companion object {
        const val MIN_FONT_SIZE = 12
        const val MAX_FONT_SIZE = 32
        const val FONT_STEP = 2
        const val DEFAULT_FONT_SIZE = 18

        const val FONT_SERIF = "serif"
        const val FONT_SANS = "sans"
        val FONTS = listOf(FONT_SERIF, FONT_SANS)

        const val THEME_AUTO = "auto"
        const val THEME_LIGHT = "light"
        const val THEME_SEPIA = "sepia"
        const val THEME_DARK = "dark"
        val THEMES = listOf(THEME_AUTO, THEME_LIGHT, THEME_SEPIA, THEME_DARK)

        const val SPACING_COMPACT = "compact"
        const val SPACING_NORMAL = "normal"
        const val SPACING_RELAXED = "relaxed"
        val SPACINGS = listOf(SPACING_COMPACT, SPACING_NORMAL, SPACING_RELAXED)

        const val WIDTH_NARROW = "narrow"
        const val WIDTH_MEDIUM = "medium"
        const val WIDTH_WIDE = "wide"
        val WIDTHS = listOf(WIDTH_NARROW, WIDTH_MEDIUM, WIDTH_WIDE)

        private const val KEY_FONT_SIZE = "reader_font_size"
        private const val KEY_FONT = "reader_font"
        private const val KEY_THEME = "reader_theme"
        private const val KEY_SPACING = "reader_line_spacing"
        private const val KEY_WIDTH = "reader_width"

        fun load(prefs: SharedPreferences) = ReaderSettings(
            fontSize = prefs.getInt(KEY_FONT_SIZE, DEFAULT_FONT_SIZE).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE),
            font = prefs.getString(KEY_FONT, null).takeIf { it in FONTS } ?: FONT_SERIF,
            theme = prefs.getString(KEY_THEME, null).takeIf { it in THEMES } ?: THEME_AUTO,
            lineSpacing = prefs.getString(KEY_SPACING, null).takeIf { it in SPACINGS } ?: SPACING_NORMAL,
            width = prefs.getString(KEY_WIDTH, null).takeIf { it in WIDTHS } ?: WIDTH_MEDIUM
        )
    }
}
