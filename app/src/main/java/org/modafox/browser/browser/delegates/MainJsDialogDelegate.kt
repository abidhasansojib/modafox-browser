package org.modafox.browser.browser.delegates

import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.dialogs.JsDialogRequest

internal fun MainActivity.onJsDialogRequest(request: JsDialogRequest) {
    uiState.jsDialogRequest?.cancel()
    uiState.jsDialogRequest = request
}
