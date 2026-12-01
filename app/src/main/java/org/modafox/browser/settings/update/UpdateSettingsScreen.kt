package org.modafox.browser.settings.update
import android.text.format.DateUtils
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.remember
import org.modafox.browser.settings.common.SettingsStatusBanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import org.modafox.browser.ui.ModaFoxSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
private fun BetaEnrolConfirmDialog(hideStatusBar: Boolean, hideSystemNavigation: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.beta_enrol_title),
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            Row(
                Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = colors.secondaryText, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onConfirm) {
                    Text(stringResource(R.string.beta_enrol_confirm), color = colors.primary, fontWeight = FontWeight.Medium)
                }
            }
        }
    ) {
        Text(
            stringResource(R.string.beta_enrol_message),
            color = colors.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun UpdateSettingsScreen(
    state: UpdateSettingsUiState,
    onCheckOnLaunchClick: () -> Unit,
    onSkipOnMeteredClick: () -> Unit,
    onCheckForUpdatesClick: () -> Unit,
    onViewChangelogClick: () -> Unit,
    onBetaChannelClick: () -> Unit,
    onBetaConfirm: () -> Unit
) {
    val colors = LocalModaFoxColors.current

    SettingsScreenScaffold(
        overlay = {
            if (state.betaConfirmDialogOpen) {
                BetaEnrolConfirmDialog(
                    hideStatusBar = state.hideStatusBar, hideSystemNavigation = state.hideSystemNavigation,
                    onConfirm = onBetaConfirm,
                    onDismiss = { state.betaConfirmDialogOpen = false }
                )
            }
        }
    ) {
        val channelText = stringResource(
            if (state.betaChannel) R.string.update_channel_beta else R.string.update_channel_stable
        )
        val neverText = stringResource(R.string.update_last_checked_never)
        val lastCheckedLabel = remember(state.lastCheckedAt, neverText) {
            if (state.lastCheckedAt <= 0L) {
                neverText
            } else {
                DateUtils.getRelativeTimeSpanString(
                    state.lastCheckedAt,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE
                ).toString()
            }
        }
        SettingsStatusBanner(
            icon = Icons.Filled.Update,
            title = stringResource(R.string.update_status_version, state.versionName, state.archLabel),
            pills = listOf(
                channelText,
                stringResource(R.string.update_last_checked_pill, lastCheckedLabel)
            ),
            colors = colors
        )

        SettingsSectionLabel(stringResource(R.string.update_section_updates))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Refresh,
                title = stringResource(R.string.check_update_on_launch_title),
                summary = stringResource(R.string.check_update_on_launch_summary),
                colors = colors,
                onClick = onCheckOnLaunchClick,
                trailing = {
                    ModaFoxSwitch(checked = state.checkOnLaunch)
                }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Wifi,
                title = stringResource(R.string.skip_update_on_metered_title),
                summary = stringResource(R.string.skip_update_on_metered_summary),
                colors = colors,
                onClick = onSkipOnMeteredClick,
                enabled = state.checkOnLaunch,
                trailing = {
                    ModaFoxSwitch(checked = state.skipOnMetered)
                }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Update,
                title = stringResource(R.string.check_for_updates_title),
                summary = stringResource(R.string.check_for_updates_summary),
                colors = colors,
                onClick = onCheckForUpdatesClick
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.History,
                title = stringResource(R.string.view_changelog_title),
                summary = stringResource(R.string.view_changelog_summary),
                colors = colors,
                onClick = onViewChangelogClick
            )
        }

        SettingsSectionLabel(stringResource(R.string.update_section_channel))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = androidx.compose.material.icons.Icons.Filled.Warning,
                title = stringResource(R.string.beta_channel_title),
                summary = stringResource(R.string.beta_channel_summary),
                colors = colors,
                onClick = onBetaChannelClick,
                trailing = {
                    ModaFoxSwitch(checked = state.betaChannel)
                }
            )
        }
    }
}
