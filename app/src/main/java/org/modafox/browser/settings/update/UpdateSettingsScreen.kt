package org.modafox.browser.settings.update

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.settings.common.settingsSearchHighlight
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.ui.theme.ModaFoxColors
import org.modafox.browser.update.UpdateCheckOutcome
import org.modafox.browser.update.UpdateFlowStep

@Composable
private fun UpdateHeroCard(
    state: UpdateSettingsUiState,
    colors: ModaFoxColors,
    onCheckForUpdatesClick: () -> Unit,
    onOpenAvailableUpdate: (UpdateFlowStep.Available) -> Unit,
    onResetSkippedClick: () -> Unit
) {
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

    val outcome = state.checkOutcome
    val available = (outcome as? UpdateCheckOutcome.Available)?.update
    val isError = !state.isChecking && outcome is UpdateCheckOutcome.Failed
    val accentColor = if (isError) colors.colorError else colors.primary

    val statusText = when {
        state.isChecking -> stringResource(R.string.update_status_checking)
        available != null -> stringResource(R.string.update_status_available, available.version)
        outcome is UpdateCheckOutcome.UpToDate -> stringResource(R.string.update_status_up_to_date)
        outcome is UpdateCheckOutcome.Failed -> stringResource(R.string.update_status_failed)
        else -> null
    }

    val statusIcon = when {
        available != null -> Icons.Filled.SystemUpdate
        outcome is UpdateCheckOutcome.UpToDate -> Icons.Filled.CheckCircle
        outcome is UpdateCheckOutcome.Failed -> Icons.Filled.ErrorOutline
        else -> Icons.Filled.Update
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
            .settingsSearchHighlight(stringResource(R.string.check_for_updates_title), colors.primary),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isChecking) {
                        CircularProgressIndicator(
                            color = colors.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(statusIcon, contentDescription = null, tint = accentColor, modifier = Modifier.size(24.dp))
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        text = stringResource(R.string.update_status_version, state.versionName, state.archLabel),
                        color = colors.onSurface,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = statusText ?: stringResource(R.string.update_last_checked_pill, lastCheckedLabel),
                        color = if (isError) colors.colorError else colors.secondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            if (statusText != null) {
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.cardBackground)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.update_last_checked_pill, lastCheckedLabel),
                        color = colors.onSurface,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            val skipped = state.skippedVersionName
            if (skipped != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardBackground)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (skipped.isNotEmpty()) {
                            stringResource(R.string.update_skipped_notice, skipped)
                        } else {
                            stringResource(R.string.update_skipped_notice_generic)
                        },
                        color = colors.secondaryText,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onResetSkippedClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.update_reset_skipped),
                            color = colors.primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (available != null && !state.isChecking) {
                    Button(
                        onClick = { onOpenAvailableUpdate(available) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.update_dialog_download)} v${available.version}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onCheckForUpdatesClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.cardBackground,
                            contentColor = colors.onSurface
                        )
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.check_for_updates_title),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onCheckForUpdatesClick,
                        enabled = !state.isChecking,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.primary.copy(alpha = 0.45f),
                            disabledContentColor = colors.onPrimary.copy(alpha = 0.85f)
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isChecking) {
                            CircularProgressIndicator(
                                color = colors.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.update_status_checking),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.check_for_updates_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateSettingsScreen(
    state: UpdateSettingsUiState,
    onCheckOnLaunchClick: () -> Unit,
    onSkipOnMeteredClick: () -> Unit,
    onCheckForUpdatesClick: () -> Unit,
    onOpenAvailableUpdate: (UpdateFlowStep.Available) -> Unit,
    onResetSkippedClick: () -> Unit,
    onViewChangelogClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current

    SettingsScreenScaffold {
        UpdateHeroCard(
            state = state,
            colors = colors,
            onCheckForUpdatesClick = onCheckForUpdatesClick,
            onOpenAvailableUpdate = onOpenAvailableUpdate,
            onResetSkippedClick = onResetSkippedClick
        )

        SettingsSectionLabel(stringResource(R.string.update_section_updates))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Refresh,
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
                icon = Icons.Filled.Wifi,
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
                icon = Icons.Filled.History,
                title = stringResource(R.string.view_changelog_title),
                summary = stringResource(R.string.view_changelog_summary),
                colors = colors,
                onClick = onViewChangelogClick,
                showChevron = true
            )
        }
    }
}
