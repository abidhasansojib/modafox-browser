package org.modafox.browser.settings.browser

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.browser.video.VideoPlayerSettings
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun VideoPlayerSettingsPane(activity: SettingsActivity) {
    val colors = LocalModaFoxColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var enabled by remember { mutableStateOf(VideoPlayerSettings.isEnabled(activity)) }
    var orientation by remember { mutableStateOf(VideoPlayerSettings.orientation(activity)) }
    var hideStatusBar by remember { mutableStateOf(prefs.getBoolean("hide_status_bar", false)) }
    var hideSystemNavigation by remember { mutableStateOf(prefs.getBoolean("hide_system_navigation", false)) }
    var orientationDialogOpen by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = VideoPlayerSettings.isEnabled(activity)
        orientation = VideoPlayerSettings.orientation(activity)
        hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)
    }

    SettingsScreenScaffold(
        overlay = {
            if (orientationDialogOpen) {
                VideoOrientationDialog(
                    current = orientation,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onSelect = { selected ->
                        orientationDialogOpen = false
                        VideoPlayerSettings.saveOrientation(activity, selected)
                        orientation = selected
                    },
                    onDismiss = { orientationDialogOpen = false }
                )
            }
        }
    ) {
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.SmartDisplay,
                title = stringResource(R.string.video_player_title),
                summary = stringResource(R.string.video_player_summary),
                colors = colors,
                onClick = {
                    val next = !enabled
                    prefs.edit().putBoolean(VideoPlayerSettings.PREF_ENABLED, next).apply()
                    enabled = next
                },
                trailing = { ModaFoxSwitch(checked = enabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.ScreenRotation,
                title = stringResource(R.string.video_orientation_title),
                summary = stringResource(orientation.label),
                colors = colors,
                onClick = { orientationDialogOpen = true }
            )
        }
    }
}
