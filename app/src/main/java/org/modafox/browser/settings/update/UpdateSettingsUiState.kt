package org.modafox.browser.settings.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.modafox.browser.update.UpdateCheckOutcome

class UpdateSettingsUiState(
    initialCheckOnLaunch: Boolean,
    initialSkipOnMetered: Boolean,
    val versionName: String,
    initialArchLabel: String,
    initialLastCheckedAt: Long,
    initialSkippedVersionName: String?
) {
    var checkOnLaunch by mutableStateOf(initialCheckOnLaunch)
    var skipOnMetered by mutableStateOf(initialSkipOnMetered)
    var archLabel by mutableStateOf(initialArchLabel)
    var lastCheckedAt by mutableLongStateOf(initialLastCheckedAt)
    var skippedVersionName by mutableStateOf(initialSkippedVersionName)
    var isChecking by mutableStateOf(false)
    var checkOutcome by mutableStateOf<UpdateCheckOutcome?>(null)
}
