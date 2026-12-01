package org.modafox.browser.ui

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import org.modafox.browser.ui.theme.resolveModaFoxTheme

internal object ThemeSwatchUtils {

    data class SwatchColors(val bg: Int, val surface: Int, val accent: Int)

    fun resolveSwatchColors(context: Context, theme: String, accent: String): SwatchColors {
        val resolved = resolveModaFoxTheme(context, theme, accent, "strong_tint")
        return SwatchColors(resolved.background.toArgb(), resolved.surface.toArgb(), resolved.primary.toArgb())
    }

    fun resolveSoftTintSwatchBgSurface(context: Context, theme: String, accent: String): Pair<Int, Int> {
        val resolved = resolveModaFoxTheme(context, theme, accent, "soft_tint")
        return resolved.background.toArgb() to resolved.surface.toArgb()
    }

    fun resolveNoTintSwatchBgSurface(context: Context, theme: String, accent: String): Pair<Int, Int> {
        val resolved = resolveModaFoxTheme(context, theme, accent, "no_tint")
        return resolved.background.toArgb() to resolved.surface.toArgb()
    }
}
