package org.modafox.browser.browser.dialogs

import android.net.http.SslError
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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

class SslWarningRequest(
    val host: String,
    val errorType: Int,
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
internal fun SslWarningDialog(request: SslWarningRequest, hideStatusBar: Boolean, hideSystemNavigation: Boolean, onDismiss: () -> Unit) {
    val colors = LocalModaFoxColors.current

    DisposableEffect(request) { onDispose { request.cancel() } }

    val reasonRes = when (request.errorType) {
        SslError.SSL_UNTRUSTED -> R.string.ssl_error_untrusted
        SslError.SSL_EXPIRED -> R.string.ssl_error_expired
        SslError.SSL_IDMISMATCH -> R.string.ssl_error_id_mismatch
        SslError.SSL_NOTYETVALID -> R.string.ssl_error_not_yet_valid
        SslError.SSL_DATE_INVALID -> R.string.ssl_error_date_invalid
        else -> R.string.ssl_error_invalid
    }

    ModaFoxDialog(
        title = stringResource(R.string.ssl_warning_title),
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
                        stringResource(R.string.ssl_warning_proceed),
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
                stringResource(R.string.ssl_warning_message, request.host),
                color = colors.onSurface,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                color = colors.colorErrorContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(reasonRes),
                    color = colors.colorOnErrorContainer,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
