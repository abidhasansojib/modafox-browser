package org.modafox.browser.settings.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class UpdateSettingsUiState(
    initialCheckOnLaunch: Boolean,
    initialSkipOnMetered: Boolean,
    initialBetaChannel: Boolean,
    val versionName: String,
    initialArchLabel: String,
    initialLastCheckedAt: Long,
    val hideStatusBar: Boolean,
    val hideSystemNavigation: Boolean
) {
    var checkOnLaunch by mutableStateOf(initialCheckOnLaunch)
    var skipOnMetered by mutableStateOf(initialSkipOnMetered)
    var betaChannel by mutableStateOf(initialBetaChannel)
    var archLabel by mutableStateOf(initialArchLabel)
    var lastCheckedAt by mutableLongStateOf(initialLastCheckedAt)
    var betaConfirmDialogOpen by mutableStateOf(false)
}
