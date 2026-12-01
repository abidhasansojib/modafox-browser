package org.modafox.browser.settings.lookandfeel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class LookAndFeelDialog {
    THEME, ACCENT, SURFACE_INTENSITY, ADDRESS_BAR_POSITION, SCROLL_HIDE_MODE
}

class LookAndFeelUiState(
    initialTheme: String,
    initialAccent: String,
    initialIntensity: String,
    initialScrollHideMode: String,
    initialAddressBarPosition: String,
    initialHideStatusBar: Boolean,
    initialHideSystemNavigation: Boolean,
    initialShowHomeButton: Boolean,
    initialStripUrlScheme: Boolean
) {
    var theme by mutableStateOf(initialTheme)
    var accent by mutableStateOf(initialAccent)
    var intensity by mutableStateOf(initialIntensity)

    var scrollHideMode by mutableStateOf(initialScrollHideMode)
    var addressBarPosition by mutableStateOf(initialAddressBarPosition)
    var hideStatusBar by mutableStateOf(initialHideStatusBar)
    var hideSystemNavigation by mutableStateOf(initialHideSystemNavigation)
    var showHomeButton by mutableStateOf(initialShowHomeButton)
    var stripUrlScheme by mutableStateOf(initialStripUrlScheme)

    var openDialog by mutableStateOf<LookAndFeelDialog?>(null)
}
