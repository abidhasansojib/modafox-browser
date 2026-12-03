package org.modafox.browser.settings.lookandfeel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.ui.theme.ModaFoxColors

@Composable
fun LookAndFeelScreen(
    state: LookAndFeelUiState,
    onThemeSelected: (String) -> Unit,
    onAccentSelected: (String) -> Unit,
    onIntensitySelected: (String) -> Unit,
    onAddressBarPositionSelected: (String) -> Unit,
    onScrollHideModeSelected: (String) -> Unit,
    onHideStatusBarRowClicked: () -> Unit,
    onHideSystemNavigationRowClicked: () -> Unit,
    onShowHomeButtonRowClicked: () -> Unit,
    onStripUrlSchemeRowClicked: () -> Unit,
    onCustomizeMenuRowClicked: () -> Unit,
    onCustomizeToolbarRowClicked: () -> Unit,
    onHomepageRowClicked: () -> Unit
) {
    val colors = LocalModaFoxColors.current

    SettingsScreenScaffold(
        overlay = {
            when (state.openDialog) {
                LookAndFeelDialog.THEME -> ThemeSelectorDialog(
                    current = state.theme, hideStatusBar = state.hideStatusBar, hideSystemNavigation = state.hideSystemNavigation,
                    onSelect = onThemeSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.ACCENT -> AccentColorDialog(
                    current = state.accent, theme = state.theme, hideStatusBar = state.hideStatusBar, hideSystemNavigation = state.hideSystemNavigation,
                    onSelect = onAccentSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.SURFACE_INTENSITY -> SurfaceIntensityDialog(
                    current = state.intensity, theme = state.theme, accent = state.accent, hideStatusBar = state.hideStatusBar, hideSystemNavigation = state.hideSystemNavigation,
                    onSelect = onIntensitySelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.ADDRESS_BAR_POSITION -> AddressBarPositionDialog(
                    current = state.addressBarPosition, theme = state.theme, accent = state.accent, hideStatusBar = state.hideStatusBar, hideSystemNavigation = state.hideSystemNavigation,
                    onSelect = onAddressBarPositionSelected, onDismiss = { state.openDialog = null }
                )
                LookAndFeelDialog.SCROLL_HIDE_MODE -> ScrollHideModeDialog(
                    current = state.scrollHideMode, addressBarPosition = state.addressBarPosition, theme = state.theme, accent = state.accent,
                    hideStatusBar = state.hideStatusBar, hideSystemNavigation = state.hideSystemNavigation, onSelect = onScrollHideModeSelected, onDismiss = { state.openDialog = null }
                )
                null -> {}
            }
        }
    ) {
        SettingsSectionLabel(stringResource(R.string.pref_category_appearance))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Palette,
                title = stringResource(R.string.pref_app_theme_title),
                summary = stringResource(themeSummaryRes(state.theme)),
                colors = colors,
                onClick = { state.openDialog = LookAndFeelDialog.THEME }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Brush,
                title = stringResource(R.string.pref_accent_color_title),
                summary = stringResource(accentSummaryRes(state.accent)),
                colors = colors,
                onClick = { state.openDialog = LookAndFeelDialog.ACCENT }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Contrast,
                title = stringResource(R.string.pref_surface_intensity_title),
                summary = stringResource(intensitySummaryRes(state.intensity)),
                colors = colors,
                onClick = { state.openDialog = LookAndFeelDialog.SURFACE_INTENSITY }
            )
        }

        SettingsSectionLabel(stringResource(R.string.pref_category_homepage))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Home,
                title = stringResource(R.string.homepage_title),
                summary = stringResource(R.string.homepage_settings_summary),
                colors = colors,
                showChevron = true,
                onClick = onHomepageRowClicked
            )
        }

        SettingsSectionLabel(stringResource(R.string.pref_category_address_bar))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.WebAsset,
                title = stringResource(R.string.pref_address_bar_position_title),
                summary = stringResource(addressBarPositionSummaryRes(state.addressBarPosition)),
                colors = colors,
                onClick = { state.openDialog = LookAndFeelDialog.ADDRESS_BAR_POSITION }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.SwapVert,
                title = stringResource(R.string.pref_nested_scroll_title),
                summary = stringResource(nestedScrollSummaryRes(state.scrollHideMode)),
                colors = colors,
                onClick = { state.openDialog = LookAndFeelDialog.SCROLL_HIDE_MODE }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Home,
                title = stringResource(R.string.pref_show_home_button_title),
                summary = stringResource(R.string.pref_show_home_button_summary),
                colors = colors,
                onClick = onShowHomeButtonRowClicked,
                trailing = { ModaFoxSwitch(checked = state.showHomeButton) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Link,
                title = stringResource(R.string.pref_strip_url_scheme_title),
                summary = stringResource(R.string.pref_strip_url_scheme_summary),
                colors = colors,
                onClick = onStripUrlSchemeRowClicked,
                trailing = { ModaFoxSwitch(checked = state.stripUrlScheme) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Reorder,
                title = stringResource(R.string.toolbar_customization_title),
                summary = stringResource(R.string.toolbar_customization_settings_summary),
                colors = colors,
                showChevron = true,
                onClick = onCustomizeToolbarRowClicked
            )
        }

        SettingsSectionLabel(stringResource(R.string.menu))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Reorder,
                title = stringResource(R.string.menu_customization_title),
                summary = stringResource(R.string.menu_customization_settings_summary),
                colors = colors,
                showChevron = true,
                onClick = onCustomizeMenuRowClicked
            )
        }

        SettingsSectionLabel(stringResource(R.string.pref_category_fullscreen))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Fullscreen,
                title = stringResource(R.string.hide_status_bar),
                summary = stringResource(R.string.hide_status_bar_summary),
                colors = colors,
                onClick = onHideStatusBarRowClicked,
                trailing = { ModaFoxSwitch(checked = state.hideStatusBar) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Fullscreen,
                title = stringResource(R.string.hide_system_navigation),
                summary = stringResource(R.string.hide_system_navigation_summary),
                colors = colors,
                onClick = onHideSystemNavigationRowClicked,
                trailing = { ModaFoxSwitch(checked = state.hideSystemNavigation) }
            )
        }

        DarkReaderColorHint(colors)
    }
}

private fun themeSummaryRes(theme: String): Int = when (theme) {
    "light" -> R.string.theme_light
    "dark" -> R.string.theme_dark
    else -> R.string.theme_system
}

private fun accentSummaryRes(accent: String): Int = when (accent) {
    "material_you" -> R.string.accent_material_you
    "blue" -> R.string.accent_blue
    "indigo" -> R.string.accent_indigo
    "purple" -> R.string.accent_purple
    "pink" -> R.string.accent_pink
    "crimson" -> R.string.accent_crimson
    "orange" -> R.string.accent_orange
    "amber" -> R.string.accent_amber
    "emerald" -> R.string.accent_emerald
    "teal" -> R.string.accent_teal
    "slate" -> R.string.accent_slate
    else -> R.string.accent_default
}

private fun intensitySummaryRes(intensity: String): Int = when (intensity) {
    "amoled_no_tint" -> R.string.surface_intensity_amoled_no_tint
    "no_tint" -> R.string.surface_intensity_no_tint
    "strong_tint" -> R.string.surface_intensity_strong
    "pure_mode" -> R.string.surface_intensity_pure
    else -> R.string.surface_intensity_soft
}

private fun nestedScrollSummaryRes(mode: String): Int =
    if (mode == "off") R.string.nested_scroll_off else R.string.nested_scroll_search_bar

private fun addressBarPositionSummaryRes(position: String): Int =
    if (position == "bottom") R.string.address_bar_position_bottom else R.string.address_bar_position_top

@Composable
fun languageSummaryText(language: String): String {
    val option = languageOptions.firstOrNull { it.tag == language }
    return stringResource(option?.nameRes ?: R.string.language_system)
}

private fun Color.toHex(): String = String.format(java.util.Locale.ROOT, "#%06X", toArgb() and 0xFFFFFF)

@Composable
private fun DarkReaderColorHint(colors: ModaFoxColors) {
    val context = LocalContext.current
    val copiedText = stringResource(R.string.download_props_copied)
    val entries = listOf(
        stringResource(R.string.pref_dark_reader_label_background) to colors.background,
        stringResource(R.string.pref_dark_reader_label_text) to colors.onSurface,
        stringResource(R.string.pref_dark_reader_label_scrollbar) to colors.primary,
        stringResource(R.string.pref_dark_reader_label_selection) to colors.primary
    )
    Text(
        text = stringResource(R.string.pref_dark_reader_theme_hint),
        color = colors.secondaryText,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 8.dp)
    )
    SettingsSection(colors.cardBackground, bottomSpacing = 10.dp) {
        entries.forEachIndexed { index, (label, color) ->
            if (index > 0) RowDivider(colors.divider)
            val hex = color.toHex()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText(label, hex))
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(1.dp, colors.divider, CircleShape)
                )
                Text(
                    text = label,
                    color = colors.onSurface,
                    fontSize = 14.5.sp,
                    modifier = Modifier.weight(1f).padding(start = 12.dp)
                )
                Text(
                    text = hex,
                    color = colors.secondaryText,
                    fontSize = 13.5.sp,
                    fontFamily = FontFamily.Monospace
                )
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = colors.secondaryText,
                    modifier = Modifier.padding(start = 10.dp).size(17.dp)
                )
            }
        }
    }
    Text(
        text = stringResource(R.string.pref_dark_reader_detect_hint),
        color = colors.secondaryText,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 12.dp)
    )
}
