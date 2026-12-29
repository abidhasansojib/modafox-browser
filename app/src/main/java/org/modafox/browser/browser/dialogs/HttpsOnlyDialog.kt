package org.modafox.browser.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxDialogPrimaryButton
import org.modafox.browser.ui.theme.LocalModaFoxColors

class HttpsOnlyRequest(
    val host: String,
    private val onProceed: () -> Unit,
    private val onCancel: () -> Unit
) {
    private var completed = false

    fun proceed() {
        if (completed) return
        completed = true
        onProceed()
    }

    fun cancel() {
        if (completed) return
        completed = true
        onCancel()
    }
}

@Composable
internal fun HttpsOnlyDialog(request: HttpsOnlyRequest, hideStatusBar: Boolean, hideSystemNavigation: Boolean, onDismiss: () -> Unit) {
    val colors = LocalModaFoxColors.current

    DisposableEffect(request) { onDispose { request.cancel() } }

    ModaFoxDialog(
        title = stringResource(R.string.https_only_blocked_title),
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onDismiss = { request.cancel(); onDismiss() },
        footer = {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { request.proceed(); onDismiss() },
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        stringResource(R.string.https_only_blocked_proceed),
                        color = colors.colorError,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End
                    )
                }
                Spacer(Modifier.width(6.dp))
                ModaFoxDialogPrimaryButton(
                    label = stringResource(R.string.action_cancel),
                    onClick = { request.cancel(); onDismiss() }
                )
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.https_only_blocked_message, request.host),
                color = colors.onSurface,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
