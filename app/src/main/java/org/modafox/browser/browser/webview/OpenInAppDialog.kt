package org.modafox.browser.browser.webview

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import org.modafox.browser.R
import org.modafox.browser.ui.ModaFoxCheckbox
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxDialogPrimaryButton
import org.modafox.browser.ui.theme.LocalModaFoxColors

interface OpenInAppHostActivity {
    var openInAppRequest: OpenInAppRequest?
}

data class OpenInAppMatch(val label: String, val icon: Drawable?, val packageName: String)

data class OpenInAppRequest(
    val host: String,
    val matches: List<OpenInAppMatch>,
    val showRemember: Boolean,
    val onStayHere: (remember: Boolean) -> Unit,
    val onOpenApp: (packageName: String, remember: Boolean) -> Unit,
    val onReplaced: (() -> Unit)? = null
)

@Composable
internal fun OpenInAppDialog(request: OpenInAppRequest, hideStatusBar: Boolean, hideSystemNavigation: Boolean, onDismiss: () -> Unit) {
    val colors = LocalModaFoxColors.current
    val single = request.matches.singleOrNull()
    var dontAsk by remember(request) { mutableStateOf(false) }

    ModaFoxDialog(
        title = stringResource(if (single != null) R.string.open_in_app_dialog_title else R.string.open_in_app_chooser_title),
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        cancelable = false,
        onDismiss = onDismiss,
        footer = {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onDismiss(); request.onStayHere(dontAsk && request.showRemember) }) {
                    Text(
                        stringResource(R.string.open_in_app_dialog_stay_here),
                        color = if (single != null) colors.secondaryText else colors.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (single != null) {
                    Spacer(Modifier.width(6.dp))
                    ModaFoxDialogPrimaryButton(
                        label = stringResource(R.string.open_in_app_dialog_confirm),
                        onClick = { onDismiss(); request.onOpenApp(single.packageName, dontAsk && request.showRemember) }
                    )
                }
            }
        }
    ) {
        if (single != null) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (single.icon != null) AppIcon(single.icon, sizeDp = 40, modifier = Modifier.padding(end = 12.dp))
                    Text(
                        stringResource(R.string.open_in_app_dialog_message, request.host, single.label),
                        color = colors.onSurface,
                        fontSize = 14.sp
                    )
                }
                if (request.showRemember) DontAskAgainRow(dontAsk) { dontAsk = it }
            }
        } else {
            Column {
                Text(
                    stringResource(R.string.open_in_app_chooser_message, request.host),
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                if (request.showRemember) DontAskAgainRow(dontAsk) { dontAsk = it }
                request.matches.forEach { match ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onDismiss(); request.onOpenApp(match.packageName, dontAsk && request.showRemember) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (match.icon != null) AppIcon(match.icon, sizeDp = 32, modifier = Modifier.padding(end = 16.dp))
                        Text(match.label, color = colors.onSurface, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DontAskAgainRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalModaFoxColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModaFoxCheckbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(stringResource(R.string.open_in_app_dont_ask_again), color = colors.onSurface, fontSize = 14.sp)
    }
}

@Composable
private fun AppIcon(drawable: Drawable, sizeDp: Int, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { sizeDp.dp.roundToPx().coerceAtLeast(1) }
    val bitmap = remember(drawable, px) {
        runCatching { drawable.toBitmap(width = px, height = px).asImageBitmap() }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(sizeDp.dp)
        )
    }
}
