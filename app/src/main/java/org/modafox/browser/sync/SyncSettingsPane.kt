package org.modafox.browser.sync

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.R
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.qr.QrScannerDialog
import org.modafox.browser.profiles.ProfilePickerDialog
import org.modafox.browser.profiles.ProfileRepository
import org.modafox.browser.profiles.ProfilesActivity
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.ui.showModaFoxSnackbar

@Composable
fun SyncSettingsPane(activity: SettingsActivity) {
    val state by SyncAccountManager.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val hideStatusBar = remember { prefs.getBoolean("hide_status_bar", false) }
    val hideSystemNavigation = remember { prefs.getBoolean("hide_system_navigation", false) }

    var showQrGuide by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var showProfilePicker by remember { mutableStateOf(false) }
    var profileListRevision by remember { mutableIntStateOf(0) }
    val profiles = remember(profileListRevision, showProfilePicker) { ProfileRepository.all(activity) }

    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            activity.showModaFoxSnackbar(
                message = activity.getString(R.string.sync_signed_in_snackbar),
                icon = Icons.Rounded.CheckCircle
            )
            scope.launch {
                SyncAccountManager.loadForActiveProfile(activity, forceRefresh = true)
                SyncAccountManager.syncNow(activity, reason = SyncReason.STARTUP)
            }
        } else {
            scope.launch { SyncAccountManager.loadForActiveProfile(activity, forceRefresh = false) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            showQrScanner = true
        } else {
            activity.showModaFoxSnackbar(
                message = activity.getString(R.string.qr_scanner_camera_permission_denied),
                icon = Icons.Rounded.ErrorOutline
            )
        }
    }

    fun openQrScannerWithPermission() {
        val granted = ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            showQrScanner = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchAuthFlow(authUrl: String) {
        val origin = SyncAccountManager.effectiveContentOrigin(activity)
        authLauncher.launch(FxaAuthActivity.createIntent(activity, authUrl, origin))
    }

    fun presentReceivedTabs(received: List<ReceivedTabNotification>) {
        if (received.isEmpty()) return
        val postedNotification = SendTabNotifications.showReceivedTabs(activity, received)
        if (!postedNotification) {
            val first = received.first()
            val msg = if (!first.senderName.isNullOrBlank()) {
                activity.getString(R.string.sync_tab_received_from, first.senderName)
            } else {
                activity.getString(R.string.sync_tab_received_title)
            }
            activity.showModaFoxSnackbar(
                message = "$msg: ${first.title}",
                actionLabel = activity.getString(R.string.action_open),
                icon = Icons.Rounded.Devices
            ) {
                activity.startActivity(
                    MainActivity.createOpenUrlsIntent(activity, listOf(first.url), MainActivity.OPEN_TARGET_NEW_TAB)
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        SyncAccountManager.loadForActiveProfile(activity, forceRefresh = false)
    }

    LaunchedEffect(lifecycleOwner, state.connectionState, state.syncPreferences.sendTabEnabled) {
        if (state.connectionState != SyncConnectionState.CONNECTED || !state.syncPreferences.sendTabEnabled) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var idlePolls = 0
            while (true) {
                val received = SyncAccountManager.pollIncomingCommands(activity, throttleMs = 5_000L)
                presentReceivedTabs(received)
                idlePolls = if (received.isNotEmpty()) 0 else (idlePolls + 1).coerceAtMost(12)
                val intervalMs = when {
                    SyncAccountManager.isPowerSaveMode(activity) -> 60_000L
                    idlePolls >= 12 -> 45_000L
                    else -> 15_000L
                }
                delay(intervalMs)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                profileListRevision++
                scope.launch { SyncAccountManager.loadForActiveProfile(activity, forceRefresh = false) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SyncSettingsScreen(
        state = state,
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onSwitchProfileClick = { showProfilePicker = true },
        onPairWithQrClick = { showQrGuide = true },
        onSignInWithEmailClick = {
            scope.launch {
                SyncAccountManager.beginEmailSignIn(activity)
                    .onSuccess(::launchAuthFlow)
                    .onFailure { err ->
                        activity.showModaFoxSnackbar(
                            message = err.message ?: activity.getString(R.string.sync_error_generic),
                            icon = Icons.Rounded.ErrorOutline
                        )
                    }
            }
        },
        onReconnectClick = {
            scope.launch {
                SyncAccountManager.beginEmailSignIn(activity)
                    .onSuccess(::launchAuthFlow)
                    .onFailure { err ->
                        activity.showModaFoxSnackbar(
                            message = err.message ?: activity.getString(R.string.sync_error_generic),
                            icon = Icons.Rounded.ErrorOutline
                        )
                    }
            }
        },
        onSyncNowClick = {
            scope.launch {
                val outcome = SyncAccountManager.syncNow(activity, reason = SyncReason.USER)
                val received = if (!outcome.authError && state.syncPreferences.sendTabEnabled) {
                    SyncAccountManager.pollIncomingCommands(activity, throttleMs = 0L)
                } else emptyList()
                if (received.isNotEmpty()) {
                    presentReceivedTabs(received)
                }
                if (outcome.succeeded) {
                    activity.showModaFoxSnackbar(
                        message = activity.getString(R.string.sync_completed_snackbar),
                        icon = Icons.Rounded.CheckCircle
                    )
                } else if (!outcome.errorMessage.isNullOrBlank()) {
                    activity.showModaFoxSnackbar(
                        message = outcome.errorMessage,
                        icon = Icons.Rounded.ErrorOutline
                    )
                }
            }
        },
        onUpdateSyncPreferences = { updated ->
            SyncAccountManager.updateSyncPreferences(activity, updated)
        },
        onRenameDevice = { newName ->
            scope.launch {
                SyncAccountManager.renameDevice(activity, newName)
                    .onSuccess {
                        activity.showModaFoxSnackbar(
                            message = activity.getString(R.string.sync_device_renamed_snackbar),
                            icon = Icons.Rounded.CheckCircle
                        )
                    }
            }
        },
        onManageAccountClick = {
            scope.launch {
                val url = SyncAccountManager.manageAccountUrl(activity)
                    ?: SyncAccountManager.effectiveContentOrigin(activity)
                val openIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .setClass(activity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                activity.startActivity(openIntent)
            }
        },
        onSaveServerConfig = { config ->
            scope.launch {
                SyncAccountManager.updateServerConfig(activity, config)
                    .onSuccess {
                        activity.showModaFoxSnackbar(
                            message = activity.getString(R.string.sync_custom_server_saved),
                            icon = Icons.Rounded.CheckCircle
                        )
                    }
                    .onFailure { err ->
                        activity.showModaFoxSnackbar(
                            message = err.message ?: activity.getString(R.string.sync_custom_server_invalid_url),
                            icon = Icons.Rounded.ErrorOutline
                        )
                    }
            }
        },
        onSignOutConfirm = {
            scope.launch {
                SyncAccountManager.signOut(activity)
                activity.showModaFoxSnackbar(
                    message = activity.getString(R.string.sync_signed_out_snackbar),
                    icon = Icons.Rounded.CheckCircle
                )
            }
        },
        onDismissError = { SyncAccountManager.clearError() }
    )

    if (showProfilePicker) {
        ProfilePickerDialog(
            profiles = profiles,
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            selectedId = state.profileId,
            onPick = { pickedId ->
                showProfilePicker = false
                if (pickedId != state.profileId) {
                    scope.launch {
                        SyncAccountManager.switchActiveProfile(activity, pickedId)
                    }
                }
            },
            onManage = {
                showProfilePicker = false
                activity.startActivity(Intent(activity, ProfilesActivity::class.java))
            },
            onDismiss = { showProfilePicker = false }
        )
    }

    if (showQrGuide) {
        SyncQrPairingDialog(
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onScanClick = {
                showQrGuide = false
                openQrScannerWithPermission()
            },
            onDismiss = { showQrGuide = false }
        )
    }

    if (showQrScanner) {
        QrScannerDialog(
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onResult = { scanned ->
                showQrScanner = false
                scope.launch {
                    SyncAccountManager.beginQrPairing(activity, scanned)
                        .onSuccess(::launchAuthFlow)
                        .onFailure { err ->
                            activity.showModaFoxSnackbar(
                                message = err.message ?: activity.getString(R.string.sync_qr_invalid_code),
                                icon = Icons.Rounded.ErrorOutline
                            )
                        }
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }
}
