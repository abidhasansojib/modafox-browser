package org.modafox.browser.sync

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.SendToMobile
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mozilla.appservices.sync15.DeviceType
import org.modafox.browser.R
import org.modafox.browser.profiles.ProfileRepository
import org.modafox.browser.profiles.WebProfiles
import org.modafox.browser.settings.common.CollapsibleSettingsSection
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsChevron
import org.modafox.browser.settings.common.SettingsIconTile
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxDialogActionFooter
import org.modafox.browser.ui.ModaFoxOutlinedTextField
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.util.formatRelativeTimestamp

@Composable
fun SyncMainSettingsCard(
    summary: SyncProfileSummary,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalModaFoxColors.current
    val avatarBitmap by rememberSyncAvatar(summary.customAvatarUrl)
    val customProfileName = remember(summary.profileId) {
        if (summary.profileId == WebProfiles.DEFAULT_ID || summary.profileId.isBlank()) {
            null
        } else {
            ProfileRepository.get(context, summary.profileId)?.name?.takeIf { it.isNotBlank() }
        }
    }
    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (selected) Modifier.background(colors.primary.copy(alpha = 0.12f)) else Modifier)
                .clickable(onClick = onClick)
                .heightIn(min = 68.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (summary.isSignedIn) {
                SyncAvatar(
                    bitmap = avatarBitmap,
                    label = summary.label ?: "?",
                    size = 42.dp,
                    hasError = summary.hasAuthIssues
                )
            } else {
                SettingsIconTile(Icons.Rounded.Sync, colors)
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 10.dp)
            ) {
                Text(
                    text = if (summary.isSignedIn) {
                        summary.label ?: stringResource(R.string.sync_title)
                    } else {
                        stringResource(R.string.sync_title)
                    },
                    color = colors.onSurface,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val baseSubtitle = when {
                    !summary.isSignedIn -> stringResource(R.string.sync_settings_summary_signed_out)
                    summary.hasAuthIssues -> stringResource(R.string.sync_status_reconnect_required)
                    summary.lastSyncedAtMs > 0L -> stringResource(
                        R.string.sync_status_synced_time,
                        formatRelativeTimestamp(summary.lastSyncedAtMs)
                    )
                    !summary.email.isNullOrBlank() && summary.label != summary.email -> summary.email
                    summary.lastRefreshedAtMs > 0L -> stringResource(
                        R.string.sync_status_connected_time,
                        formatRelativeTimestamp(summary.lastRefreshedAtMs)
                    )
                    else -> stringResource(R.string.sync_status_connected)
                }
                val subtitle = if (customProfileName != null) {
                    "$customProfileName · $baseSubtitle"
                } else {
                    baseSubtitle
                }
                Text(
                    text = subtitle,
                    color = if (summary.hasAuthIssues) colors.colorError else colors.secondaryText,
                    fontSize = 13.sp,
                    lineHeight = 17.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            SettingsChevron(colors)
        }
    }
}

@Composable
internal fun SyncSettingsScreen(
    state: SyncUiState,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onSwitchProfileClick: () -> Unit,
    onPairWithQrClick: () -> Unit,
    onSignInWithEmailClick: () -> Unit,
    onReconnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onUpdateSyncPreferences: (SyncPreferences) -> Unit,
    onRenameDevice: (String) -> Unit,
    onManageAccountClick: () -> Unit,
    onManageDevicesClick: () -> Unit,
    onSaveServerConfig: (SyncServerConfig) -> Unit,
    onSignOutConfirm: () -> Unit,
    onDismissError: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showFrequencyDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    SettingsScreenScaffold {
        state.errorMessage?.let { message ->
            SettingsSection(colors.colorError.copy(alpha = 0.12f), bottomSpacing = 14.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.colorError,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = message,
                        color = colors.onSurface,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )
                    TextButton(onClick = onDismissError, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(stringResource(R.string.action_ok), color = colors.colorError, fontSize = 13.sp)
                    }
                }
            }
        }

        if (state.isTemporaryProfile) {
            SyncTemporaryProfileCard(
                state = state,
                onSwitchProfileClick = onSwitchProfileClick
            )
        } else if (state.connectionState == SyncConnectionState.CONNECTED ||
            state.connectionState == SyncConnectionState.AUTH_ISSUES
        ) {
            SyncSignedInContent(
                state = state,
                onSwitchProfileClick = onSwitchProfileClick,
                onReconnectClick = onReconnectClick,
                onSyncNowClick = onSyncNowClick,
                onToggleBookmarks = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(bookmarksEnabled = enabled))
                },
                onToggleHistory = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(historyEnabled = enabled))
                },
                onToggleTabs = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(tabsEnabled = enabled))
                },
                onTogglePasswords = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(passwordsEnabled = enabled))
                },
                onToggleCreditCards = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(creditCardsEnabled = enabled))
                },
                onToggleAddresses = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(addressesEnabled = enabled))
                },
                onToggleSendTab = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(sendTabEnabled = enabled))
                },
                onFrequencyClick = { showFrequencyDialog = true },
                onToggleWifiOnly = { enabled ->
                    onUpdateSyncPreferences(state.syncPreferences.copy(wifiOnly = enabled))
                },
                onRenameDeviceClick = { showRenameDialog = true },
                onManageAccountClick = onManageAccountClick,
                onManageDevicesClick = onManageDevicesClick,
                onSignOutClick = { showSignOutDialog = true }
            )
        } else {
            SyncSignedOutContent(
                state = state,
                onSwitchProfileClick = onSwitchProfileClick,
                onPairWithQrClick = onPairWithQrClick,
                onSignInWithEmailClick = onSignInWithEmailClick,
                onSaveServerConfig = onSaveServerConfig
            )
        }
    }

    if (showRenameDialog) {
        SyncRenameDeviceDialog(
            initialName = state.deviceName,
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                showRenameDialog = false
                onRenameDevice(newName)
            }
        )
    }

    if (showFrequencyDialog) {
        SyncFrequencyDialog(
            current = state.syncPreferences.frequency,
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onDismiss = { showFrequencyDialog = false },
            onSelect = { freq ->
                showFrequencyDialog = false
                onUpdateSyncPreferences(state.syncPreferences.copy(frequency = freq))
            }
        )
    }

    if (showSignOutDialog) {
        SyncSignOutDialog(
            email = state.accountProfile?.email.orEmpty(),
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onDismiss = { showSignOutDialog = false },
            onConfirm = {
                showSignOutDialog = false
                onSignOutConfirm()
            }
        )
    }
}

@Composable
private fun SyncTemporaryProfileCard(
    state: SyncUiState,
    onSwitchProfileClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    SettingsSection(colors.cardBackground) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.sync_temp_profile_title),
                color = colors.onSurface,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = stringResource(R.string.sync_temp_profile_unsupported),
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        ProfileSwitcherFooterRow(state = state, onSwitchProfileClick = onSwitchProfileClick)
    }
}

@Composable
private fun SyncSignedOutContent(
    state: SyncUiState,
    onSwitchProfileClick: () -> Unit,
    onPairWithQrClick: () -> Unit,
    onSignInWithEmailClick: () -> Unit,
    onSaveServerConfig: (SyncServerConfig) -> Unit
) {
    val colors = LocalModaFoxColors.current
    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.illustration_sync_fox),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            )
            Text(
                text = stringResource(R.string.sync_hero_title),
                color = colors.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp)
            )
            Text(
                text = stringResource(R.string.sync_hero_description),
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 22.dp)
            )

            val primaryContentColor = MaterialTheme.colorScheme.onPrimary
            Button(
                onClick = onPairWithQrClick,
                enabled = !state.isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = primaryContentColor
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = primaryContentColor,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.sync_action_pair_qr),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(10.dp))

            FilledTonalButton(
                onClick = onSignInWithEmailClick,
                enabled = !state.isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.primary.copy(alpha = 0.12f),
                    contentColor = colors.primary
                ),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Rounded.Email,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.sync_action_sign_in_email),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        ProfileSwitcherFooterRow(state = state, onSwitchProfileClick = onSwitchProfileClick)
    }

    CustomServerSection(
        config = state.serverConfig,
        onSave = onSaveServerConfig
    )
}

@Composable
private fun CustomServerSection(
    config: SyncServerConfig,
    onSave: (SyncServerConfig) -> Unit
) {
    val colors = LocalModaFoxColors.current
    var fxaUrl by remember(config.customFxaUrl) { mutableStateOf(config.customFxaUrl) }
    var tokenUrl by remember(config.customTokenServerUrl) { mutableStateOf(config.customTokenServerUrl) }
    val hasChanges = fxaUrl.trim() != config.customFxaUrl || tokenUrl.trim() != config.customTokenServerUrl

    CollapsibleSettingsSection(
        icon = Icons.Rounded.Dns,
        title = stringResource(R.string.sync_custom_server_title),
        summary = if (config.isCustom) {
            config.customFxaUrl.ifBlank { config.customTokenServerUrl }
        } else {
            stringResource(R.string.sync_custom_server_summary)
        },
        searchTitles = setOf(stringResource(R.string.sync_custom_server_title))
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.sync_custom_server_description),
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            ModaFoxOutlinedTextField(
                value = fxaUrl,
                onValueChange = { fxaUrl = it },
                label = { Text(stringResource(R.string.sync_custom_fxa_label)) },
                placeholder = { Text("https://accounts.firefox.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            ModaFoxOutlinedTextField(
                value = tokenUrl,
                onValueChange = { tokenUrl = it },
                label = { Text(stringResource(R.string.sync_custom_token_label)) },
                placeholder = { Text("https://token.services.mozilla.com/1.0/sync/1.5") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                if (config.isCustom || fxaUrl.isNotBlank() || tokenUrl.isNotBlank()) {
                    Button(
                        onClick = {
                            fxaUrl = ""
                            tokenUrl = ""
                            onSave(SyncServerConfig())
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceVariant.copy(alpha = 0.8f),
                            contentColor = colors.onSurface
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                    ) {
                        Text(stringResource(R.string.sync_custom_server_reset))
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Button(
                    onClick = { onSave(SyncServerConfig(fxaUrl.trim(), tokenUrl.trim())) },
                    enabled = hasChanges,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@Composable
private fun SyncSignedInContent(
    state: SyncUiState,
    onSwitchProfileClick: () -> Unit,
    onReconnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onToggleBookmarks: (Boolean) -> Unit,
    onToggleHistory: (Boolean) -> Unit,
    onToggleTabs: (Boolean) -> Unit,
    onTogglePasswords: (Boolean) -> Unit,
    onToggleCreditCards: (Boolean) -> Unit,
    onToggleAddresses: (Boolean) -> Unit,
    onToggleSendTab: (Boolean) -> Unit,
    onFrequencyClick: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onRenameDeviceClick: () -> Unit,
    onManageAccountClick: () -> Unit,
    onManageDevicesClick: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val profile = state.accountProfile
    val avatarBitmap by rememberSyncAvatar(profile?.avatarUrl?.takeIf { !profile.isDefaultAvatar })
    val working = state.isBusy || state.isSyncing

    if (state.connectionState == SyncConnectionState.AUTH_ISSUES) {
        SettingsSection(colors.colorError.copy(alpha = 0.10f), bottomSpacing = 18.dp) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.illustration_sync_error_fox),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                )
                Text(
                    text = stringResource(R.string.sync_reconnect_title),
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp)
                )
                Text(
                    text = stringResource(R.string.sync_reconnect_description),
                    color = colors.secondaryText,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                )
                Button(
                    onClick = onReconnectClick,
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.colorError,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.SyncProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.sync_action_reconnect))
                }
            }
        }
    }

    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SyncAvatar(
                    bitmap = avatarBitmap,
                    label = profile?.label ?: "?",
                    size = 54.dp,
                    hasError = state.connectionState == SyncConnectionState.AUTH_ISSUES
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp)
                ) {
                    Text(
                        text = profile?.label ?: stringResource(R.string.sync_title),
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile != null && profile.email.isNotBlank() && profile.label != profile.email) {
                        Text(
                            text = profile.email,
                            color = colors.secondaryText,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    val statusText = when {
                        state.isSyncing -> stringResource(R.string.sync_status_syncing)
                        state.isBusy -> stringResource(R.string.sync_status_refreshing)
                        state.connectionState == SyncConnectionState.AUTH_ISSUES ->
                            stringResource(R.string.sync_status_reconnect_required)
                        state.lastSyncedAtMs > 0L -> stringResource(
                            R.string.sync_status_synced_time,
                            formatRelativeTimestamp(state.lastSyncedAtMs)
                        )
                        state.lastRefreshedAtMs > 0L -> stringResource(
                            R.string.sync_status_connected_time,
                            formatRelativeTimestamp(state.lastRefreshedAtMs)
                        )
                        else -> stringResource(R.string.sync_status_connected)
                    }
                    Text(
                        text = statusText,
                        color = if (state.connectionState == SyncConnectionState.AUTH_ISSUES) {
                            colors.colorError
                        } else {
                            colors.primary
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            FilledTonalButton(
                onClick = onSyncNowClick,
                enabled = !working && state.connectionState == SyncConnectionState.CONNECTED,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.primary.copy(alpha = 0.12f),
                    contentColor = colors.primary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (working) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (state.isSyncing) R.string.sync_status_syncing else R.string.sync_action_sync_now),
                    fontWeight = FontWeight.Medium
                )
            }
        }
        ProfileSwitcherFooterRow(state = state, onSwitchProfileClick = onSwitchProfileClick)
    }

    SettingsSectionLabel(stringResource(R.string.sync_section_data))
    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        SettingsRow(
            icon = Icons.Rounded.Bookmarks,
            title = stringResource(R.string.sync_toggle_bookmarks_title),
            summary = stringResource(R.string.sync_toggle_bookmarks_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.bookmarksEnabled) },
            onClick = { onToggleBookmarks(!state.syncPreferences.bookmarksEnabled) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.History,
            title = stringResource(R.string.sync_toggle_history_title),
            summary = stringResource(R.string.sync_toggle_history_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.historyEnabled) },
            onClick = { onToggleHistory(!state.syncPreferences.historyEnabled) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.Tab,
            title = stringResource(R.string.sync_toggle_tabs_title),
            summary = stringResource(R.string.sync_toggle_tabs_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.tabsEnabled) },
            onClick = { onToggleTabs(!state.syncPreferences.tabsEnabled) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.Password,
            title = stringResource(R.string.sync_toggle_passwords_title),
            summary = stringResource(R.string.sync_toggle_passwords_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.passwordsEnabled) },
            onClick = { onTogglePasswords(!state.syncPreferences.passwordsEnabled) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.CreditCard,
            title = stringResource(R.string.sync_toggle_credit_cards_title),
            summary = stringResource(R.string.sync_toggle_credit_cards_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.creditCardsEnabled) },
            onClick = { onToggleCreditCards(!state.syncPreferences.creditCardsEnabled) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.Home,
            title = stringResource(R.string.sync_toggle_addresses_title),
            summary = stringResource(R.string.sync_toggle_addresses_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.addressesEnabled) },
            onClick = { onToggleAddresses(!state.syncPreferences.addressesEnabled) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.AutoMirrored.Rounded.SendToMobile,
            title = stringResource(R.string.sync_toggle_send_tab_title),
            summary = stringResource(R.string.sync_toggle_send_tab_summary),
            colors = colors,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.sendTabEnabled) },
            onClick = { onToggleSendTab(!state.syncPreferences.sendTabEnabled) }
        )
    }

    SettingsSectionLabel(stringResource(R.string.sync_section_device_account))
    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        SettingsRow(
            icon = Icons.Rounded.Schedule,
            title = stringResource(R.string.sync_frequency_title),
            summary = syncFrequencyLabel(state.syncPreferences.frequency),
            colors = colors,
            showChevron = true,
            onClick = onFrequencyClick
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.Wifi,
            title = stringResource(R.string.sync_wifi_only_title),
            summary = stringResource(R.string.sync_wifi_only_summary),
            colors = colors,
            enabled = state.syncPreferences.frequency != SyncFrequency.MANUAL,
            trailing = { ModaFoxSwitch(checked = state.syncPreferences.wifiOnly) },
            onClick = { onToggleWifiOnly(!state.syncPreferences.wifiOnly) }
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.Rounded.Edit,
            title = stringResource(R.string.sync_device_name_title),
            summary = state.deviceName,
            colors = colors,
            showChevron = true,
            onClick = onRenameDeviceClick
        )
        RowDivider(colors.divider)
        SettingsRow(
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            title = stringResource(R.string.sync_manage_account_title),
            summary = stringResource(R.string.sync_manage_account_summary),
            colors = colors,
            showChevron = true,
            onClick = onManageAccountClick
        )
        if (state.serverConfig.isCustom) {
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Rounded.Dns,
                title = stringResource(R.string.sync_custom_server_title),
                summary = state.serverConfig.customFxaUrl.ifBlank { state.serverConfig.customTokenServerUrl },
                colors = colors,
                enabled = false,
                onClick = {}
            )
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(Modifier.weight(1f)) {
            SettingsSectionLabel(stringResource(R.string.sync_section_connected_devices))
        }
        TextButton(
            onClick = onManageDevicesClick,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
        ) {
            Text(
                text = stringResource(R.string.sync_devices_manage_action),
                color = colors.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        if (state.devices.isEmpty()) {
            SyncDevicesEmptyState(
                title = stringResource(R.string.sync_devices_empty_title),
                subtitle = stringResource(R.string.sync_devices_empty_summary)
            )
        } else {
            state.devices.forEachIndexed { index, device ->
                if (index > 0) RowDivider(colors.divider)
                SyncDeviceRow(device = device)
            }
            if (state.devices.none { !it.isCurrentDevice }) {
                RowDivider(colors.divider)
                SyncDevicesEmptyState(
                    title = stringResource(R.string.sync_devices_add_desktop_title),
                    subtitle = stringResource(R.string.sync_devices_empty_summary)
                )
            }
        }
    }

    SettingsSection(colors.cardBackground, bottomSpacing = 18.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.isBusy, onClick = onSignOutClick)
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.colorError.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = colors.colorError,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    text = stringResource(R.string.sync_action_sign_out),
                    color = colors.colorError,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(R.string.sync_sign_out_row_summary),
                    color = colors.secondaryText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SyncDeviceRow(device: SyncDeviceInfo) {
    val colors = LocalModaFoxColors.current
    val icon: ImageVector = when (device.deviceType) {
        DeviceType.DESKTOP -> Icons.Rounded.Computer
        DeviceType.MOBILE -> Icons.Rounded.Smartphone
        DeviceType.TABLET -> Icons.Rounded.TabletAndroid
        else -> Icons.Rounded.Devices
    }
    val typeLabel = when (device.deviceType) {
        DeviceType.DESKTOP -> stringResource(R.string.sync_device_type_desktop)
        DeviceType.MOBILE -> stringResource(R.string.sync_device_type_mobile)
        DeviceType.TABLET -> stringResource(R.string.sync_device_type_tablet)
        else -> stringResource(R.string.sync_device_type_other)
    }
    val subtitle = buildString {
        append(typeLabel)
        device.lastAccessTimeMs?.takeIf { it > 0L }?.let { ts ->
            append(" · ")
            append(formatRelativeTimestamp(ts))
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconTile(icon, colors)
        Column(
            Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 8.dp)
        ) {
            Text(
                text = device.displayName,
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.secondaryText,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (device.isCurrentDevice) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.primary.copy(alpha = 0.12f)
            ) {
                Text(
                    text = stringResource(R.string.sync_this_device_badge),
                    color = colors.primary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SyncDevicesEmptyState(title: String, subtitle: String) {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.illustration_sync_devices_fox),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
        )
        Text(
            text = title,
            color = colors.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            text = subtitle,
            color = colors.secondaryText,
            fontSize = 13.sp,
            lineHeight = 18.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
internal fun SyncQrPairingDialog(
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onScanClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.sync_qr_guide_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            ModaFoxDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.sync_qr_guide_scan_button),
                onPositive = onScanClick
            )
        }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.illustration_sync_qr_fox),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
            )
            Spacer(Modifier.height(14.dp))
            QrGuideStepRow(number = "1", text = stringResource(R.string.sync_qr_guide_step_1))
            Spacer(Modifier.height(10.dp))
            QrGuideStepRow(number = "2", text = stringResource(R.string.sync_qr_guide_step_2))
        }
    }
}

@Composable
private fun QrGuideStepRow(number: String, text: String) {
    val colors = LocalModaFoxColors.current
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.14f))
        ) {
            Text(
                text = number,
                color = colors.primary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            text = text,
            color = colors.onSurface,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp)
        )
    }
}

@Composable
private fun SyncRenameDeviceDialog(
    initialName: String,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    ModaFoxDialog(
        title = stringResource(R.string.sync_device_name_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            ModaFoxDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.action_save),
                onPositive = { onConfirm(name.trim()) },
                positiveEnabled = name.trim().isNotEmpty()
            )
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ModaFoxOutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 64) name = it },
                label = { Text(stringResource(R.string.sync_device_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun syncFrequencyLabel(frequency: SyncFrequency): String = when (frequency) {
    SyncFrequency.MANUAL -> stringResource(R.string.sync_frequency_manual)
    SyncFrequency.MINUTES_15 -> stringResource(R.string.sync_frequency_15m)
    SyncFrequency.HOURS_1 -> stringResource(R.string.sync_frequency_1h)
    SyncFrequency.HOURS_6 -> stringResource(R.string.sync_frequency_6h)
}

@Composable
private fun SyncFrequencyDialog(
    current: SyncFrequency,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit,
    onSelect: (SyncFrequency) -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.sync_frequency_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            SyncFrequency.entries.forEach { option ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(option) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    RadioButton(
                        selected = option == current,
                        onClick = { onSelect(option) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = colors.primary,
                            unselectedColor = colors.secondaryText
                        )
                    )
                    Text(
                        text = syncFrequencyLabel(option),
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncSignOutDialog(
    email: String,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.sync_sign_out_dialog_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            ModaFoxDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.sync_action_sign_out),
                onPositive = onConfirm
            )
        }
    ) {
        Text(
            text = if (email.isNotBlank()) {
                stringResource(R.string.sync_sign_out_dialog_message_email, email)
            } else {
                stringResource(R.string.sync_sign_out_dialog_message)
            },
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun ProfileSwitcherFooterRow(
    state: SyncUiState,
    onSwitchProfileClick: () -> Unit
) {
    if (!remember { WebProfiles.isSupported() } || state.profileName.isBlank()) return
    val colors = LocalModaFoxColors.current
    val profileLabel = if (state.isTemporaryProfile) {
        "${state.profileName} · ${stringResource(R.string.profiles_temporary_label)}"
    } else {
        state.profileName
    }
    RowDivider(colors.divider)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSwitchProfileClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(state.profileColor))
        )
        Text(
            text = "${stringResource(R.string.sync_profile_switcher_label)} · $profileLabel",
            color = colors.secondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        )
        Text(
            text = stringResource(R.string.sync_profile_switch_action),
            color = colors.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Icon(
            Icons.Rounded.UnfoldMore,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier
                .padding(start = 2.dp)
                .size(16.dp)
        )
    }
}

@Composable
internal fun rememberSyncAvatar(url: String?): androidx.compose.runtime.State<Bitmap?> {
    val context = LocalContext.current
    return produceState(
        initialValue = SyncAccountManager.cachedAvatarBitmap(url),
        key1 = url
    ) {
        value = SyncAccountManager.fetchAvatarBitmap(context, url)
    }
}

@Composable
private fun SyncAvatar(
    bitmap: Bitmap?,
    label: String,
    size: Dp,
    hasError: Boolean
) {
    val colors = LocalModaFoxColors.current
    val ringColor = if (hasError) colors.colorError else colors.primary.copy(alpha = 0.25f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.14f))
            .border(1.5.dp, ringColor, CircleShape)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = label.trim().firstOrNull()?.uppercase() ?: "?",
                color = colors.primary,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
