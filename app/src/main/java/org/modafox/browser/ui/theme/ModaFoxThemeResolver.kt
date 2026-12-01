package org.modafox.browser.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal data class ModaFoxResolvedTheme(
    val primary: Color,
    val onPrimary: Color,
    val surface: Color,
    val onSurface: Color,
    val background: Color,
    val statusBar: Color,
    val navigationBar: Color,
    val addressBar: Color,
    val popupBackground: Color,
    val popupText: Color,
    val popupStroke: Color,
    val popupCheck: Color,
    val secondaryText: Color,
    val divider: Color,
    val surfaceVariant: Color,
    val buttonBackground: Color,
    val buttonTextColor: Color,
    val buttonIconTint: Color,
    val iconTint: Color,
    val cardBackground: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val isLight: Boolean
)

private val M3_DARK = darkColorScheme()
private val M3_LIGHT = lightColorScheme()

internal fun dynamicScheme(context: Context, isLight: Boolean): ColorScheme {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
    } else {
        if (isLight) M3_LIGHT else M3_DARK
    }
}

private fun materialYouBase(context: Context, isLight: Boolean): ModaFoxResolvedTheme {
    val s = dynamicScheme(context, isLight)
    return ModaFoxResolvedTheme(
        primary = s.primary,
        onPrimary = s.onPrimary,
        surface = s.surface,
        onSurface = s.onSurface,
        background = s.background,
        statusBar = s.surface,
        navigationBar = s.surface,
        addressBar = s.surfaceVariant,
        popupBackground = s.surfaceContainerHigh,
        popupText = s.onSurface,
        popupStroke = if (isLight) Color(0x1A000000) else Color(0x33FFFFFF),
        popupCheck = s.primary,
        secondaryText = s.onSurfaceVariant,
        divider = s.outlineVariant,
        surfaceVariant = s.surfaceVariant,
        buttonBackground = s.primary,
        buttonTextColor = s.onPrimary,
        buttonIconTint = s.onPrimary,
        iconTint = s.primary,
        cardBackground = s.surfaceContainerHigh,
        error = s.error,
        errorContainer = s.errorContainer,
        onErrorContainer = s.onErrorContainer,
        isLight = isLight
    )
}

private fun accentBase(isLight: Boolean, accent: String): ModaFoxResolvedTheme = when (accent) {
    "default" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.lightThemeAccent,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.lightThemeSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.lightThemeBackground,
            statusBar = ModaFoxPalette.lightThemeToolbar,
            navigationBar = ModaFoxPalette.lightThemeToolbar,
            addressBar = ModaFoxPalette.lightThemeAddressBar,
            popupBackground = ModaFoxPalette.lightPopupBackground,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = ModaFoxPalette.lightPopupStrokeColor,
            popupCheck = ModaFoxPalette.lightPopupCheckColor,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.lightButtonBackground,
            buttonTextColor = ModaFoxPalette.lightButtonText,
            buttonIconTint = ModaFoxPalette.lightButtonText,
            iconTint = ModaFoxPalette.lightThemeAccent,
            cardBackground = ModaFoxPalette.lightThemeSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.darkThemeAccent,
            onPrimary = ModaFoxPalette.darkThemeBackground,
            surface = ModaFoxPalette.darkThemeSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.darkThemeBackground,
            statusBar = ModaFoxPalette.darkThemeToolbar,
            navigationBar = ModaFoxPalette.darkThemeToolbar,
            addressBar = ModaFoxPalette.darkThemeAddressBar,
            popupBackground = ModaFoxPalette.darkThemeSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x33FFFFFF),
            popupCheck = ModaFoxPalette.darkThemeAccent,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.darkButtonBackground,
            buttonTextColor = ModaFoxPalette.darkButtonText,
            buttonIconTint = ModaFoxPalette.darkButtonText,
            iconTint = ModaFoxPalette.darkThemeAccent,
            cardBackground = ModaFoxPalette.darkThemeSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "purple" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.purpleAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.purpleAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.purpleAccentLightBg,
            statusBar = ModaFoxPalette.purpleAccentLightSurface,
            navigationBar = ModaFoxPalette.purpleAccentLightSurface,
            addressBar = ModaFoxPalette.purpleAccentLightAddressBar,
            popupBackground = ModaFoxPalette.purpleAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A7053B5),
            popupCheck = ModaFoxPalette.purpleAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.purpleAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.purpleAccentLightPrimary,
            cardBackground = ModaFoxPalette.purpleAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.purpleAccentPrimary,
            onPrimary = ModaFoxPalette.purpleAccentDarkBg,
            surface = ModaFoxPalette.purpleAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.purpleAccentDarkBg,
            statusBar = ModaFoxPalette.purpleAccentDarkSurface,
            navigationBar = ModaFoxPalette.purpleAccentDarkSurface,
            addressBar = ModaFoxPalette.purpleAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.purpleAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x339B7EDB),
            popupCheck = ModaFoxPalette.purpleAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.purpleAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.purpleAccentPrimary,
            cardBackground = ModaFoxPalette.purpleAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "teal" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.tealAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.tealAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.tealAccentLightBg,
            statusBar = ModaFoxPalette.tealAccentLightSurface,
            navigationBar = ModaFoxPalette.tealAccentLightSurface,
            addressBar = ModaFoxPalette.tealAccentLightAddressBar,
            popupBackground = ModaFoxPalette.tealAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A1E8C86),
            popupCheck = ModaFoxPalette.tealAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.tealAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.tealAccentLightPrimary,
            cardBackground = ModaFoxPalette.tealAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.tealAccentPrimary,
            onPrimary = ModaFoxPalette.tealAccentDarkBg,
            surface = ModaFoxPalette.tealAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.tealAccentDarkBg,
            statusBar = ModaFoxPalette.tealAccentDarkSurface,
            navigationBar = ModaFoxPalette.tealAccentDarkSurface,
            addressBar = ModaFoxPalette.tealAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.tealAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x335EC6C0),
            popupCheck = ModaFoxPalette.tealAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.tealAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.tealAccentPrimary,
            cardBackground = ModaFoxPalette.tealAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "pink" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.pinkAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.pinkAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.pinkAccentLightBg,
            statusBar = ModaFoxPalette.pinkAccentLightSurface,
            navigationBar = ModaFoxPalette.pinkAccentLightSurface,
            addressBar = ModaFoxPalette.pinkAccentLightAddressBar,
            popupBackground = ModaFoxPalette.pinkAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1AB5527F),
            popupCheck = ModaFoxPalette.pinkAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.pinkAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.pinkAccentLightPrimary,
            cardBackground = ModaFoxPalette.pinkAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.pinkAccentPrimary,
            onPrimary = ModaFoxPalette.pinkAccentDarkBg,
            surface = ModaFoxPalette.pinkAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.pinkAccentDarkBg,
            statusBar = ModaFoxPalette.pinkAccentDarkSurface,
            navigationBar = ModaFoxPalette.pinkAccentDarkSurface,
            addressBar = ModaFoxPalette.pinkAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.pinkAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x33E091B0),
            popupCheck = ModaFoxPalette.pinkAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.pinkAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.pinkAccentPrimary,
            cardBackground = ModaFoxPalette.pinkAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "indigo" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.indigoAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.indigoAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.indigoAccentLightBg,
            statusBar = ModaFoxPalette.indigoAccentLightSurface,
            navigationBar = ModaFoxPalette.indigoAccentLightSurface,
            addressBar = ModaFoxPalette.indigoAccentLightAddressBar,
            popupBackground = ModaFoxPalette.indigoAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A5361B5),
            popupCheck = ModaFoxPalette.indigoAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.indigoAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.indigoAccentLightPrimary,
            cardBackground = ModaFoxPalette.indigoAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.indigoAccentPrimary,
            onPrimary = ModaFoxPalette.indigoAccentDarkBg,
            surface = ModaFoxPalette.indigoAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.indigoAccentDarkBg,
            statusBar = ModaFoxPalette.indigoAccentDarkSurface,
            navigationBar = ModaFoxPalette.indigoAccentDarkSurface,
            addressBar = ModaFoxPalette.indigoAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.indigoAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x337E8FDB),
            popupCheck = ModaFoxPalette.indigoAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.indigoAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.indigoAccentPrimary,
            cardBackground = ModaFoxPalette.indigoAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "amber" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.amberAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.amberAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.amberAccentLightBg,
            statusBar = ModaFoxPalette.amberAccentLightSurface,
            navigationBar = ModaFoxPalette.amberAccentLightSurface,
            addressBar = ModaFoxPalette.amberAccentLightAddressBar,
            popupBackground = ModaFoxPalette.amberAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1AB5821E),
            popupCheck = ModaFoxPalette.amberAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.amberAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.amberAccentLightPrimary,
            cardBackground = ModaFoxPalette.amberAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.amberAccentPrimary,
            onPrimary = ModaFoxPalette.amberAccentDarkBg,
            surface = ModaFoxPalette.amberAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.amberAccentDarkBg,
            statusBar = ModaFoxPalette.amberAccentDarkSurface,
            navigationBar = ModaFoxPalette.amberAccentDarkSurface,
            addressBar = ModaFoxPalette.amberAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.amberAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x33E0AC5E),
            popupCheck = ModaFoxPalette.amberAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.amberAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.amberAccentPrimary,
            cardBackground = ModaFoxPalette.amberAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "crimson" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.crimsonAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.crimsonAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.crimsonAccentLightBg,
            statusBar = ModaFoxPalette.crimsonAccentLightSurface,
            navigationBar = ModaFoxPalette.crimsonAccentLightSurface,
            addressBar = ModaFoxPalette.crimsonAccentLightAddressBar,
            popupBackground = ModaFoxPalette.crimsonAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1AB01E30),
            popupCheck = ModaFoxPalette.crimsonAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.crimsonAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.crimsonAccentLightPrimary,
            cardBackground = ModaFoxPalette.crimsonAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.crimsonAccentPrimary,
            onPrimary = ModaFoxPalette.crimsonAccentDarkBg,
            surface = ModaFoxPalette.crimsonAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.crimsonAccentDarkBg,
            statusBar = ModaFoxPalette.crimsonAccentDarkSurface,
            navigationBar = ModaFoxPalette.crimsonAccentDarkSurface,
            addressBar = ModaFoxPalette.crimsonAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.crimsonAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x33DB6F7E),
            popupCheck = ModaFoxPalette.crimsonAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.crimsonAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.crimsonAccentPrimary,
            cardBackground = ModaFoxPalette.crimsonAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "slate" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.slateAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.slateAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.slateAccentLightBg,
            statusBar = ModaFoxPalette.slateAccentLightSurface,
            navigationBar = ModaFoxPalette.slateAccentLightSurface,
            addressBar = ModaFoxPalette.slateAccentLightAddressBar,
            popupBackground = ModaFoxPalette.slateAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A5C6875),
            popupCheck = ModaFoxPalette.slateAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.slateAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.slateAccentLightPrimary,
            cardBackground = ModaFoxPalette.slateAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.slateAccentPrimary,
            onPrimary = ModaFoxPalette.slateAccentDarkBg,
            surface = ModaFoxPalette.slateAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.slateAccentDarkBg,
            statusBar = ModaFoxPalette.slateAccentDarkSurface,
            navigationBar = ModaFoxPalette.slateAccentDarkSurface,
            addressBar = ModaFoxPalette.slateAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.slateAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x339AA5B1),
            popupCheck = ModaFoxPalette.slateAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.slateAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.slateAccentPrimary,
            cardBackground = ModaFoxPalette.slateAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "emerald" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.emeraldAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.emeraldAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.emeraldAccentLightBg,
            statusBar = ModaFoxPalette.emeraldAccentLightSurface,
            navigationBar = ModaFoxPalette.emeraldAccentLightSurface,
            addressBar = ModaFoxPalette.emeraldAccentLightAddressBar,
            popupBackground = ModaFoxPalette.emeraldAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A138A5E),
            popupCheck = ModaFoxPalette.emeraldAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.emeraldAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.emeraldAccentLightPrimary,
            cardBackground = ModaFoxPalette.emeraldAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.emeraldAccentPrimary,
            onPrimary = ModaFoxPalette.emeraldAccentDarkBg,
            surface = ModaFoxPalette.emeraldAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.emeraldAccentDarkBg,
            statusBar = ModaFoxPalette.emeraldAccentDarkSurface,
            navigationBar = ModaFoxPalette.emeraldAccentDarkSurface,
            addressBar = ModaFoxPalette.emeraldAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.emeraldAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x333FCA8B),
            popupCheck = ModaFoxPalette.emeraldAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.emeraldAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.emeraldAccentPrimary,
            cardBackground = ModaFoxPalette.emeraldAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "blue" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.blueAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.blueAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.blueAccentLightBg,
            statusBar = ModaFoxPalette.blueAccentLightSurface,
            navigationBar = ModaFoxPalette.blueAccentLightSurface,
            addressBar = ModaFoxPalette.blueAccentLightAddressBar,
            popupBackground = ModaFoxPalette.blueAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A1B58B0),
            popupCheck = ModaFoxPalette.blueAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.blueAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.blueAccentLightPrimary,
            cardBackground = ModaFoxPalette.blueAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.blueAccentPrimary,
            onPrimary = ModaFoxPalette.blueAccentDarkBg,
            surface = ModaFoxPalette.blueAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.blueAccentDarkBg,
            statusBar = ModaFoxPalette.blueAccentDarkSurface,
            navigationBar = ModaFoxPalette.blueAccentDarkSurface,
            addressBar = ModaFoxPalette.blueAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.blueAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x3379ADEF),
            popupCheck = ModaFoxPalette.blueAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.blueAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.blueAccentPrimary,
            cardBackground = ModaFoxPalette.blueAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    "orange" -> if (isLight) ModaFoxResolvedTheme(
            primary = ModaFoxPalette.orangeAccentLightPrimary,
            onPrimary = ModaFoxPalette.onSurface,
            surface = ModaFoxPalette.orangeAccentLightSurface,
            onSurface = ModaFoxPalette.onSurfaceDark,
            background = ModaFoxPalette.orangeAccentLightBg,
            statusBar = ModaFoxPalette.orangeAccentLightSurface,
            navigationBar = ModaFoxPalette.orangeAccentLightSurface,
            addressBar = ModaFoxPalette.orangeAccentLightAddressBar,
            popupBackground = ModaFoxPalette.orangeAccentLightSurface,
            popupText = ModaFoxPalette.onSurfaceDark,
            popupStroke = Color(0x1A7A3500),
            popupCheck = ModaFoxPalette.orangeAccentLightPrimary,
            secondaryText = ModaFoxPalette.onSurfaceDarkMedium,
            divider = ModaFoxPalette.lightDividerColor,
            surfaceVariant = Color(0x0A000000),
            buttonBackground = ModaFoxPalette.orangeAccentLightPrimary,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.orangeAccentLightPrimary,
            cardBackground = ModaFoxPalette.orangeAccentLightSurface,
            error = M3_LIGHT.error,
            errorContainer = M3_LIGHT.errorContainer,
            onErrorContainer = M3_LIGHT.onErrorContainer,
            isLight = true
        ) else ModaFoxResolvedTheme(
            primary = ModaFoxPalette.orangeAccentPrimary,
            onPrimary = ModaFoxPalette.orangeAccentDarkBg,
            surface = ModaFoxPalette.orangeAccentDarkSurface,
            onSurface = ModaFoxPalette.onSurface,
            background = ModaFoxPalette.orangeAccentDarkBg,
            statusBar = ModaFoxPalette.orangeAccentDarkSurface,
            navigationBar = ModaFoxPalette.orangeAccentDarkSurface,
            addressBar = ModaFoxPalette.orangeAccentDarkAddressBar,
            popupBackground = ModaFoxPalette.orangeAccentDarkSurface,
            popupText = ModaFoxPalette.onSurface,
            popupStroke = Color(0x33FFAD66),
            popupCheck = ModaFoxPalette.orangeAccentPrimary,
            secondaryText = ModaFoxPalette.onSurfaceMedium,
            divider = ModaFoxPalette.darkDividerColor,
            surfaceVariant = Color(0x1AFFFFFF),
            buttonBackground = ModaFoxPalette.orangeAccentButton,
            buttonTextColor = ModaFoxPalette.onSurface,
            buttonIconTint = ModaFoxPalette.onSurface,
            iconTint = ModaFoxPalette.orangeAccentPrimary,
            cardBackground = ModaFoxPalette.orangeAccentDarkSurface,
            error = M3_DARK.error,
            errorContainer = M3_DARK.errorContainer,
            onErrorContainer = M3_DARK.onErrorContainer,
            isLight = false
        )
    else -> accentBase(isLight, "default")
}

private fun applySurfaceIntensity(
    base: ModaFoxResolvedTheme,
    context: Context,
    accent: String,
    intensity: String,
    isLight: Boolean
): ModaFoxResolvedTheme {
    return when (intensity) {
        "no_tint" -> if (isLight) base.copy(
            surface = ModaFoxPalette.lightThemeSurface,
            background = ModaFoxPalette.lightThemeBackground,
            statusBar = ModaFoxPalette.lightThemeToolbar,
            navigationBar = ModaFoxPalette.lightThemeToolbar,
            addressBar = ModaFoxPalette.lightThemeAddressBar,
            popupBackground = ModaFoxPalette.lightThemeSurface,
            cardBackground = ModaFoxPalette.lightThemeSurface
        ) else base.copy(
            surface = ModaFoxPalette.darkThemeSurface,
            background = ModaFoxPalette.darkThemeBackground,
            statusBar = ModaFoxPalette.darkThemeToolbar,
            navigationBar = ModaFoxPalette.darkThemeToolbar,
            addressBar = ModaFoxPalette.darkThemeAddressBar,
            popupBackground = ModaFoxPalette.darkThemeSurface,
            cardBackground = ModaFoxPalette.darkThemeSurface
        )
        "amoled_no_tint" -> if (isLight) base.copy(
            surface = ModaFoxPalette.pureModeLightSurface,
            background = ModaFoxPalette.pureModeLightBg,
            statusBar = ModaFoxPalette.pureModeLightSurface,
            navigationBar = ModaFoxPalette.pureModeLightSurface,
            addressBar = ModaFoxPalette.pureModeLightSurface,
            popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
            cardBackground = ModaFoxPalette.pureModeLightSurface
        ) else base.copy(
            surface = ModaFoxPalette.pureModeDarkSurface,
            background = ModaFoxPalette.pureModeDarkBg,
            statusBar = ModaFoxPalette.pureModeDarkSurface,
            navigationBar = ModaFoxPalette.pureModeDarkSurface,
            addressBar = ModaFoxPalette.pureModeDarkSurface,
            popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
            cardBackground = ModaFoxPalette.pureModeDarkSurface
        )
        "soft_tint" -> when (accent) {
            "default" -> if (isLight) base.copy(
                surface = ModaFoxPalette.lightThemeSurfaceSoft,
                background = ModaFoxPalette.lightThemeBgSoft,
                statusBar = ModaFoxPalette.lightThemeSurfaceSoft,
                navigationBar = ModaFoxPalette.lightThemeSurfaceSoft,
                addressBar = ModaFoxPalette.lightThemeAddressBarSoft,
                popupBackground = ModaFoxPalette.lightThemeSurfaceSoft,
                cardBackground = ModaFoxPalette.lightThemeSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.darkThemeSurfaceSoft,
                background = ModaFoxPalette.darkThemeBgSoft,
                statusBar = ModaFoxPalette.darkThemeSurfaceSoft,
                navigationBar = ModaFoxPalette.darkThemeSurfaceSoft,
                addressBar = ModaFoxPalette.darkThemeAddressBarSoft,
                popupBackground = ModaFoxPalette.darkThemeSurfaceSoft,
                cardBackground = ModaFoxPalette.darkThemeSurfaceSoft
            )
            "blue" -> if (isLight) base.copy(
                surface = ModaFoxPalette.blueAccentLightSurfaceSoft,
                background = ModaFoxPalette.blueAccentLightBgSoft,
                statusBar = ModaFoxPalette.blueAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.blueAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.blueAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.blueAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.blueAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.blueAccentDarkSurfaceSoft,
                background = ModaFoxPalette.blueAccentDarkBgSoft,
                statusBar = ModaFoxPalette.blueAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.blueAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.blueAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.blueAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.blueAccentDarkSurfaceSoft
            )
            "material_you" -> {
                val s = dynamicScheme(context, isLight)
                if (isLight) base.copy(
                surface = s.surfaceContainer,
                statusBar = s.surfaceContainer,
                navigationBar = s.surfaceContainer,
                addressBar = s.surfaceContainerHighest
            ) else base.copy(
                surface = s.surfaceContainer,
                statusBar = s.surfaceContainer,
                navigationBar = s.surfaceContainer,
                addressBar = s.surfaceContainerHighest
            )
            }
            "orange" -> if (isLight) base.copy(
                surface = ModaFoxPalette.orangeAccentLightSurfaceSoft,
                background = ModaFoxPalette.orangeAccentLightBgSoft,
                statusBar = ModaFoxPalette.orangeAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.orangeAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.orangeAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.orangeAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.orangeAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.orangeAccentDarkSurfaceSoft,
                background = ModaFoxPalette.orangeAccentDarkBgSoft,
                statusBar = ModaFoxPalette.orangeAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.orangeAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.orangeAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.orangeAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.orangeAccentDarkSurfaceSoft
            )
            "purple" -> if (isLight) base.copy(
                surface = ModaFoxPalette.purpleAccentLightSurfaceSoft,
                background = ModaFoxPalette.purpleAccentLightBgSoft,
                statusBar = ModaFoxPalette.purpleAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.purpleAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.purpleAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.purpleAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.purpleAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.purpleAccentDarkSurfaceSoft,
                background = ModaFoxPalette.purpleAccentDarkBgSoft,
                statusBar = ModaFoxPalette.purpleAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.purpleAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.purpleAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.purpleAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.purpleAccentDarkSurfaceSoft
            )
            "teal" -> if (isLight) base.copy(
                surface = ModaFoxPalette.tealAccentLightSurfaceSoft,
                background = ModaFoxPalette.tealAccentLightBgSoft,
                statusBar = ModaFoxPalette.tealAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.tealAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.tealAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.tealAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.tealAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.tealAccentDarkSurfaceSoft,
                background = ModaFoxPalette.tealAccentDarkBgSoft,
                statusBar = ModaFoxPalette.tealAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.tealAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.tealAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.tealAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.tealAccentDarkSurfaceSoft
            )
            "pink" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pinkAccentLightSurfaceSoft,
                background = ModaFoxPalette.pinkAccentLightBgSoft,
                statusBar = ModaFoxPalette.pinkAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.pinkAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.pinkAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.pinkAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.pinkAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.pinkAccentDarkSurfaceSoft,
                background = ModaFoxPalette.pinkAccentDarkBgSoft,
                statusBar = ModaFoxPalette.pinkAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.pinkAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.pinkAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pinkAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.pinkAccentDarkSurfaceSoft
            )
            "indigo" -> if (isLight) base.copy(
                surface = ModaFoxPalette.indigoAccentLightSurfaceSoft,
                background = ModaFoxPalette.indigoAccentLightBgSoft,
                statusBar = ModaFoxPalette.indigoAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.indigoAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.indigoAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.indigoAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.indigoAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.indigoAccentDarkSurfaceSoft,
                background = ModaFoxPalette.indigoAccentDarkBgSoft,
                statusBar = ModaFoxPalette.indigoAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.indigoAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.indigoAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.indigoAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.indigoAccentDarkSurfaceSoft
            )
            "amber" -> if (isLight) base.copy(
                surface = ModaFoxPalette.amberAccentLightSurfaceSoft,
                background = ModaFoxPalette.amberAccentLightBgSoft,
                statusBar = ModaFoxPalette.amberAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.amberAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.amberAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.amberAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.amberAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.amberAccentDarkSurfaceSoft,
                background = ModaFoxPalette.amberAccentDarkBgSoft,
                statusBar = ModaFoxPalette.amberAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.amberAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.amberAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.amberAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.amberAccentDarkSurfaceSoft
            )
            "crimson" -> if (isLight) base.copy(
                surface = ModaFoxPalette.crimsonAccentLightSurfaceSoft,
                background = ModaFoxPalette.crimsonAccentLightBgSoft,
                statusBar = ModaFoxPalette.crimsonAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.crimsonAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.crimsonAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.crimsonAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.crimsonAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.crimsonAccentDarkSurfaceSoft,
                background = ModaFoxPalette.crimsonAccentDarkBgSoft,
                statusBar = ModaFoxPalette.crimsonAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.crimsonAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.crimsonAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.crimsonAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.crimsonAccentDarkSurfaceSoft
            )
            "slate" -> if (isLight) base.copy(
                surface = ModaFoxPalette.slateAccentLightSurfaceSoft,
                background = ModaFoxPalette.slateAccentLightBgSoft,
                statusBar = ModaFoxPalette.slateAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.slateAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.slateAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.slateAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.slateAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.slateAccentDarkSurfaceSoft,
                background = ModaFoxPalette.slateAccentDarkBgSoft,
                statusBar = ModaFoxPalette.slateAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.slateAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.slateAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.slateAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.slateAccentDarkSurfaceSoft
            )
            "emerald" -> if (isLight) base.copy(
                surface = ModaFoxPalette.emeraldAccentLightSurfaceSoft,
                background = ModaFoxPalette.emeraldAccentLightBgSoft,
                statusBar = ModaFoxPalette.emeraldAccentLightSurfaceSoft,
                navigationBar = ModaFoxPalette.emeraldAccentLightSurfaceSoft,
                addressBar = ModaFoxPalette.emeraldAccentLightAddressBarSoft,
                popupBackground = ModaFoxPalette.emeraldAccentLightSurfaceSoft,
                cardBackground = ModaFoxPalette.emeraldAccentLightSurfaceSoft
            ) else base.copy(
                surface = ModaFoxPalette.emeraldAccentDarkSurfaceSoft,
                background = ModaFoxPalette.emeraldAccentDarkBgSoft,
                statusBar = ModaFoxPalette.emeraldAccentDarkSurfaceSoft,
                navigationBar = ModaFoxPalette.emeraldAccentDarkSurfaceSoft,
                addressBar = ModaFoxPalette.emeraldAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.emeraldAccentDarkSurfaceSoft,
                cardBackground = ModaFoxPalette.emeraldAccentDarkSurfaceSoft
            )
            else -> base
        }
        "pure_mode" -> when (accent) {
            "blue" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightBlueAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightBlueCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.blueAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkBlueCard
            )
            "default" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.pureModeDarkAddressBar,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkCard
            )
            "material_you" -> {
                val s = dynamicScheme(context, isLight)
                if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = s.surfaceContainerHigh,
                popupBackground = s.surfaceContainerHigh,
                cardBackground = s.surfaceContainer
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = s.surfaceContainerHigh,
                popupBackground = s.surfaceContainerHigh,
                cardBackground = s.surfaceContainer
            )
            }
            "orange" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightOrangeAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightOrangeCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.orangeAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkOrangeCard
            )
            "teal" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightTealAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightTealCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.tealAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkTealCard
            )
            "pink" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightPinkAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightPinkCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.pinkAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkPinkCard
            )
            "indigo" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightIndigoAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightIndigoCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.indigoAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkIndigoCard
            )
            "amber" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightAmberAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightAmberCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.amberAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkAmberCard
            )
            "crimson" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightCrimsonAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightCrimsonCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.crimsonAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkCrimsonCard
            )
            "slate" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightSlateAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightSlateCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.slateAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkSlateCard
            )
            "emerald" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightEmeraldAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightEmeraldCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.emeraldAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkEmeraldCard
            )
            "purple" -> if (isLight) base.copy(
                surface = ModaFoxPalette.pureModeLightSurface,
                background = ModaFoxPalette.pureModeLightBg,
                statusBar = ModaFoxPalette.pureModeLightSurface,
                navigationBar = ModaFoxPalette.pureModeLightSurface,
                addressBar = ModaFoxPalette.pureModeLightPurpleAddressBar,
                popupBackground = ModaFoxPalette.pureModeLightDialogSurface,
                cardBackground = ModaFoxPalette.pureModeLightPurpleCard
            ) else base.copy(
                surface = ModaFoxPalette.pureModeDarkSurface,
                background = ModaFoxPalette.pureModeDarkBg,
                statusBar = ModaFoxPalette.pureModeDarkSurface,
                navigationBar = ModaFoxPalette.pureModeDarkSurface,
                addressBar = ModaFoxPalette.purpleAccentDarkAddressBarSoft,
                popupBackground = ModaFoxPalette.pureModeDarkDialogSurface,
                cardBackground = ModaFoxPalette.pureModeDarkPurpleCard
            )
            else -> base
        }
        "strong_tint" -> when (accent) {
            "default" -> if (isLight) base.copy(
                surface = ModaFoxPalette.lightThemeSurfaceStrong,
                background = ModaFoxPalette.lightThemeBgStrong,
                statusBar = ModaFoxPalette.lightThemeSurfaceStrong,
                navigationBar = ModaFoxPalette.lightThemeSurfaceStrong,
                addressBar = ModaFoxPalette.lightThemeAddressBarStrong,
                popupBackground = ModaFoxPalette.lightThemeSurfaceStrong,
                cardBackground = ModaFoxPalette.lightThemeSurfaceStrong
            ) else base.copy(
                surface = ModaFoxPalette.darkThemeSurfaceStrong,
                background = ModaFoxPalette.darkThemeBgStrong,
                statusBar = ModaFoxPalette.darkThemeSurfaceStrong,
                navigationBar = ModaFoxPalette.darkThemeSurfaceStrong,
                addressBar = ModaFoxPalette.darkThemeAddressBarStrong,
                popupBackground = ModaFoxPalette.darkThemeSurfaceStrong,
                cardBackground = ModaFoxPalette.darkThemeSurfaceStrong
            )
            "material_you" -> {
                val s = dynamicScheme(context, isLight)
                val pct = 0.16f
                base.copy(
                    surface = lerp(s.surfaceContainer, s.primary, pct),
                    background = lerp(base.background, s.primary, pct),
                    statusBar = lerp(s.surfaceContainer, s.primary, pct),
                    navigationBar = lerp(s.surfaceContainer, s.primary, pct),
                    addressBar = lerp(s.surfaceContainerHighest, s.primary, pct + 0.04f),
                    popupBackground = lerp(base.popupBackground, s.primary, pct),
                    cardBackground = lerp(base.cardBackground, s.primary, pct)
                )
            }
            else -> base
        }
        else -> base
    }
}

private val SupportedAccents = setOf(
    "default", "material_you", "blue", "indigo", "purple", "pink",
    "crimson", "orange", "amber", "emerald", "teal", "slate"
)

internal fun resolveModaFoxTheme(context: Context, theme: String, accent: String, intensity: String): ModaFoxResolvedTheme {
    val effectiveAccent = if (accent in SupportedAccents) accent else "default"
    val isLight = ThemeMode.isLight(theme)
    val base = if (effectiveAccent == "material_you") materialYouBase(context, isLight) else accentBase(isLight, effectiveAccent)
    return applySurfaceIntensity(base, context, effectiveAccent, intensity, isLight)
}
