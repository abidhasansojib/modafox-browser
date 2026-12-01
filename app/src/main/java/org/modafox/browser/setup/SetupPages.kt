package org.modafox.browser.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import org.modafox.browser.ui.ThemeSwatchUtils
import org.modafox.browser.ui.theme.rememberIsLightTheme

data class IntensitySwatchColors(
    val noTintBg: Color, val noTintSurface: Color,
    val softBg: Color, val softSurface: Color,
    val strongBg: Color, val strongSurface: Color,
    val pureBg: Color, val pureSurface: Color,
    val accent: Color
)

@Composable
fun rememberIntensitySwatchColors(theme: String, accent: String): IntensitySwatchColors {
    val context = LocalContext.current
    val isLight = rememberIsLightTheme(theme)
    return remember(theme, accent, isLight) {
        val accentColorInt = ThemeSwatchUtils.resolveSwatchColors(context, theme, accent).accent
        val (noTintBg, noTintSurface) = ThemeSwatchUtils.resolveNoTintSwatchBgSurface(context, theme, accent)
        val (softBg, softSurface) = ThemeSwatchUtils.resolveSoftTintSwatchBgSurface(context, theme, accent)
        val strongSwatch = ThemeSwatchUtils.resolveSwatchColors(context, theme, accent)
        val pure = if (isLight) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        IntensitySwatchColors(
            noTintBg = Color(noTintBg), noTintSurface = Color(noTintSurface),
            softBg = Color(softBg), softSurface = Color(softSurface),
            strongBg = Color(strongSwatch.bg),
            strongSurface = Color(strongSwatch.surface),
            pureBg = Color(pure), pureSurface = Color(pure),
            accent = Color(accentColorInt)
        )
    }
}
