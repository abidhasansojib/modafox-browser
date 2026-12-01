package org.modafox.browser.browser.delegates

import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.dialogs.HttpAuthRequest
import org.modafox.browser.browser.dialogs.HttpsOnlyRequest
import org.modafox.browser.browser.dialogs.SslWarningRequest

internal fun MainActivity.onHttpAuthRequest(request: HttpAuthRequest) {
    uiState.httpAuthRequest?.cancel()
    uiState.httpAuthRequest = request
}

internal fun MainActivity.onSslWarningRequest(request: SslWarningRequest) {
    uiState.sslWarningRequest?.cancel()
    uiState.sslWarningRequest = request
}

internal fun MainActivity.onHttpsOnlyBlockedRequest(request: HttpsOnlyRequest) {
    uiState.httpsOnlyRequest?.cancel()
    uiState.httpsOnlyRequest = request
}
