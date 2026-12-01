package org.modafox.browser.settings.site
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Videocam

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.modafox.browser.R
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.desktopmode.DesktopModeActivity
import org.modafox.browser.settings.sitepermissions.SitePermissionActivity
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun SiteSettingsScreen(
    state: SiteSettingsUiState,
    onCameraClick: () -> Unit,
    onMicClick: () -> Unit,
    onLocationClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onClipboardClick: () -> Unit,
    onOpenInAppClick: () -> Unit,
    onDesktopModeClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current

    SettingsScreenScaffold {
        SettingsSectionLabel(stringResource(R.string.site_section_permissions))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Videocam,
                title = stringResource(R.string.site_settings_camera),
                summary = stringResource(permissionSummaryRes(state.cameraBehavior)),
                colors = colors,
                showChevron = true,
                onClick = onCameraClick
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Mic,
                title = stringResource(R.string.site_settings_mic),
                summary = stringResource(permissionSummaryRes(state.micBehavior)),
                colors = colors,
                showChevron = true,
                onClick = onMicClick
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.LocationOn,
                title = stringResource(R.string.site_settings_location),
                summary = stringResource(permissionSummaryRes(state.locationBehavior)),
                colors = colors,
                showChevron = true,
                onClick = onLocationClick
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Notifications,
                title = stringResource(R.string.site_settings_notifications),
                summary = stringResource(permissionSummaryRes(state.notificationsBehavior)),
                colors = colors,
                showChevron = true,
                onClick = onNotificationsClick
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.ContentPaste,
                title = stringResource(R.string.site_settings_clipboard),
                summary = stringResource(permissionSummaryRes(state.clipboardBehavior)),
                colors = colors,
                showChevron = true,
                onClick = onClipboardClick
            )
        }

        SettingsSectionLabel(stringResource(R.string.site_section_open_in_app))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.AutoMirrored.Filled.OpenInNew,
                title = stringResource(R.string.site_settings_open_in_app),
                summary = stringResource(openInAppSummaryRes(state.openInAppBehavior)),
                colors = colors,
                showChevron = true,
                onClick = onOpenInAppClick
            )
        }

        SettingsSectionLabel(stringResource(R.string.site_section_desktop_mode))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.DesktopWindows,
                title = stringResource(R.string.site_settings_desktop_mode),
                summary = stringResource(
                    if (state.desktopModeSaveState == DesktopModeActivity.VALUE_DO_NOT_SAVE)
                        R.string.desktop_mode_do_not_save_state
                    else
                        R.string.desktop_mode_save_state
                ),
                colors = colors,
                showChevron = true,
                onClick = onDesktopModeClick
            )
        }
    }
}

private fun permissionSummaryRes(behavior: String): Int = when (behavior) {
    SitePermissionActivity.PREF_VALUE_DENY -> R.string.site_permission_always_deny
    SitePermissionActivity.PREF_VALUE_ALLOW -> R.string.site_permission_always_allow
    else -> R.string.site_permission_ask_first
}

private fun openInAppSummaryRes(behavior: String): Int = when (behavior) {
    SitePermissionActivity.PREF_VALUE_STAY -> R.string.open_in_app_mode_stay
    SitePermissionActivity.PREF_VALUE_OPEN -> R.string.open_in_app_mode_open
    else -> R.string.open_in_app_mode_ask
}
