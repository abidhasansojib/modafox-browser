package org.modafox.browser.sync

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import mozilla.appservices.sync15.DeviceType
import org.modafox.browser.R
import org.modafox.browser.browser.sheets.LongPressContentMaxWidth
import org.modafox.browser.ui.ModaFoxDialogStatusBarEffect
import org.modafox.browser.ui.ModaFoxSheetWindowInsets
import org.modafox.browser.ui.rememberModaFoxBottomSheetState
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.util.formatRelativeTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SendTabSheet(
    title: String,
    url: String,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onSent: (deviceName: String) -> Unit,
    onError: (message: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalModaFoxColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)

    var loading by remember { mutableStateOf(true) }
    var sendingDeviceId by remember { mutableStateOf<String?>(null) }
    var targets by remember { mutableStateOf<List<SyncDeviceInfo>>(emptyList()) }

    fun loadTargets(force: Boolean) {
        scope.launch {
            loading = true
            targets = SyncAccountManager.fetchSendTabTargets(context, forceRefresh = force)
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadTargets(force = true)
    }

    val host = remember(url) {
        runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() } ?: url
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.popupBackground,
        contentWindowInsets = { ModaFoxSheetWindowInsets },
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.secondaryText.copy(alpha = 0.4f)) }
    ) {
        ModaFoxDialogStatusBarEffect(hideStatusBar, hideSystemNavigation)
        Column(
            modifier = Modifier
                .widthIn(max = LongPressContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sync_send_tab_title),
                        color = colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = title.ifBlank { host },
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                IconButton(onClick = { loadTargets(force = true) }, enabled = !loading && sendingDeviceId == null) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh),
                        tint = colors.secondaryText
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    ) {
                        CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
                    }
                }

                targets.isEmpty() -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardBackground,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp)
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
                                text = stringResource(R.string.sync_send_tab_empty_title),
                                color = colors.onSurface,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                            Text(
                                text = stringResource(R.string.sync_send_tab_empty_summary),
                                color = colors.secondaryText,
                                fontSize = 13.sp,
                                lineHeight = 18.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                else -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.cardBackground,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            targets.forEachIndexed { index, device ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = colors.divider.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                                val isSending = sendingDeviceId == device.id
                                val icon = when (device.deviceType) {
                                    DeviceType.DESKTOP -> Icons.Rounded.Computer
                                    DeviceType.MOBILE -> Icons.Rounded.Smartphone
                                    DeviceType.TABLET -> Icons.Rounded.TabletAndroid
                                    else -> Icons.Rounded.Devices
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = sendingDeviceId == null) {
                                            sendingDeviceId = device.id
                                            scope.launch {
                                                val result = SyncAccountManager.sendTabToDevice(
                                                    context = context,
                                                    targetDeviceId = device.id,
                                                    title = title,
                                                    url = url
                                                )
                                                sendingDeviceId = null
                                                result.onSuccess {
                                                    onSent(device.displayName)
                                                }.onFailure { err ->
                                                    onError(err.message ?: context.getString(R.string.sync_error_generic))
                                                }
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(colors.primary.copy(alpha = 0.12f))
                                    ) {
                                        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = device.displayName,
                                            color = colors.onSurface,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        device.lastAccessTimeMs?.takeIf { it > 0L }?.let { ts ->
                                            Text(
                                                text = formatRelativeTimestamp(ts),
                                                color = colors.secondaryText,
                                                fontSize = 12.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 1.dp)
                                            )
                                        }
                                    }
                                    if (isSending) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = colors.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
