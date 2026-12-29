package org.modafox.browser.sync

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mozilla.appservices.sync15.DeviceType
import mozilla.appservices.syncmanager.SyncReason
import org.modafox.browser.R
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.ui.rememberModaFoxFavicon
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.util.formatRelativeTimestamp

private const val AUTO_REFRESH_THROTTLE_MS = 5_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SyncedTabsPanel(
    onOpenTabUrl: (String) -> Unit,
    onOpenTabUrls: (List<String>) -> Unit = { urls -> urls.firstOrNull()?.let(onOpenTabUrl) },
    onShowMessage: (message: String, isError: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalModaFoxColors.current
    val scope = rememberCoroutineScope()
    val isTabsSyncing by SyncAccountManager.isTabsSyncing.collectAsState()
    val lastTabsSyncedAtMs by SyncAccountManager.lastTabsSyncedAtMs.collectAsState()
    val syncRevision by SyncAccountManager.summaryRevision.collectAsState()
    val remotePair by SyncAccountManager.remoteDeviceTabs.collectAsState()
    val closeCapablePair by SyncAccountManager.closeTabsCapableDeviceIds.collectAsState()
    val activeProfileId = remember(syncRevision) { ActiveProfile.id(context) }
    var cachedDevices by remember(activeProfileId) { mutableStateOf<List<SyncedDeviceTabs>>(emptyList()) }
    val devices = remember(remotePair, cachedDevices, activeProfileId) {
        if (remotePair.first == activeProfileId) {
            remotePair.second
        } else {
            cachedDevices
        }
    }
    val closeCapableIds = remember(closeCapablePair, activeProfileId) {
        if (closeCapablePair.first == activeProfileId) closeCapablePair.second else emptySet()
    }
    val searchState = rememberTextFieldState()
    LaunchedEffect(activeProfileId) {
        if (searchState.text.isNotEmpty()) searchState.clearText()
    }
    val searchQuery = searchState.text.toString()
    val isSearching = searchQuery.isNotBlank()
    val filteredDevices = remember(devices, searchQuery) {
        filterSyncedDevices(devices, searchQuery)
    }
    val collapsedByClient = remember(activeProfileId) { mutableStateMapOf<String, Boolean>() }
    val closingKeys = remember(activeProfileId) { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(activeProfileId) {
        val loadedCache = withContext(Dispatchers.IO) {
            SyncAccountManager.cachedRemoteTabs(context)
        }
        cachedDevices = loadedCache
        launch {
            SyncAccountManager.loadForProfile(context, activeProfileId, forceRefresh = false)
        }
        val now = System.currentTimeMillis()
        if (loadedCache.isEmpty() || now - SyncAccountManager.lastTabsSyncedAtMs.value > AUTO_REFRESH_THROTTLE_MS) {
            SyncAccountManager.syncNow(
                context = context,
                reason = SyncReason.USER,
                onlyEngines = listOf("tabs")
            )
        }
    }

    val triggerSync: () -> Unit = {
        if (!isTabsSyncing) {
            scope.launch {
                SyncAccountManager.syncNow(
                    context = context,
                    reason = SyncReason.USER,
                    onlyEngines = listOf("tabs")
                )
            }
        }
    }

    val closeRemoteTab: (SyncedDeviceTabs, SyncedTabItem) -> Unit = { device, tab ->
        val key = "${device.clientId}\u0000${tab.url}"
        if (closingKeys[key] != true) {
            closingKeys[key] = true
            scope.launch {
                try {
                    val result = SyncAccountManager.closeRemoteTab(
                        context = context,
                        targetDeviceId = device.clientId,
                        url = tab.url
                    )
                    if (result.isSuccess) {
                        onShowMessage(
                            context.getString(R.string.sync_close_remote_tab_sent, device.clientName),
                            false
                        )
                    } else {
                        onShowMessage(
                            context.getString(R.string.sync_close_remote_tab_failed, device.clientName),
                            true
                        )
                    }
                } finally {
                    closingKeys.remove(key)
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sync_synced_tabs_title),
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                val lastSynced = lastTabsSyncedAtMs.takeIf { it > 0L }
                    ?: SyncAccountManager.activeSummary(context).lastSyncedAtMs
                val subtitle = when {
                    isTabsSyncing -> stringResource(R.string.sync_status_syncing)
                    lastSynced > 0L -> stringResource(R.string.sync_status_synced_time, formatRelativeTimestamp(lastSynced))
                    else -> stringResource(R.string.sync_synced_tabs_subtitle)
                }
                Text(
                    text = subtitle,
                    color = colors.secondaryText,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = triggerSync,
                enabled = !isTabsSyncing,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.primary.copy(alpha = 0.12f),
                    contentColor = colors.primary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (isTabsSyncing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.sync_action_sync_now),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (devices.isNotEmpty() || searchQuery.isNotEmpty()) {
            SyncedTabsSearchBar(
                state = searchState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        PullToRefreshBox(
            isRefreshing = isTabsSyncing,
            onRefresh = triggerSync,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (devices.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.illustration_sync_devices_fox),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp)
                        )
                        Text(
                            text = stringResource(R.string.sync_synced_tabs_empty_title),
                            color = colors.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                        Text(
                            text = stringResource(R.string.sync_synced_tabs_empty_summary),
                            color = colors.secondaryText,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            } else if (filteredDevices.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                Icons.Rounded.SearchOff,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.sync_synced_tabs_search_empty),
                            color = colors.onSurface,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredDevices, key = { it.clientId }) { device ->
                        val collapsed = if (isSearching) false else collapsedByClient[device.clientId] == true
                        val canCloseRemote = device.clientId in closeCapableIds
                        SyncedDeviceCard(
                            device = device,
                            collapsed = collapsed,
                            canCloseRemote = canCloseRemote,
                            isClosingTab = { tab -> closingKeys["${device.clientId}\u0000${tab.url}"] == true },
                            onToggleCollapsed = { collapsedByClient[device.clientId] = !collapsed },
                            onOpenTabUrl = onOpenTabUrl,
                            onOpenAllTabs = { onOpenTabUrls(device.tabs.map { it.url }) },
                            onCloseRemoteTab = { tab -> closeRemoteTab(device, tab) }
                        )
                    }
                    item(key = "bottom_spacer") {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedTabsSearchBar(
    state: androidx.compose.foundation.text.input.TextFieldState,
    modifier: Modifier = Modifier
) {
    val colors = LocalModaFoxColors.current
    val hasQuery = state.text.isNotEmpty()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.cardBackground,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(18.dp)
            )
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            ) {
                if (!hasQuery) {
                    Text(
                        text = stringResource(R.string.sync_synced_tabs_search_hint),
                        color = colors.secondaryText.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    state = state,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = TextStyle(
                        color = colors.onSurface,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (hasQuery) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceVariant.copy(alpha = 0.8f))
                        .clickable { state.clearText() }
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                        tint = colors.secondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedDeviceCard(
    device: SyncedDeviceTabs,
    collapsed: Boolean,
    canCloseRemote: Boolean,
    isClosingTab: (SyncedTabItem) -> Boolean,
    onToggleCollapsed: () -> Unit,
    onOpenTabUrl: (String) -> Unit,
    onOpenAllTabs: () -> Unit,
    onCloseRemoteTab: (SyncedTabItem) -> Unit
) {
    val colors = LocalModaFoxColors.current
    val rotation by animateFloatAsState(if (collapsed) 0f else 180f, tween(180), label = "syncedDeviceChevron")
    val deviceIcon = when (device.deviceType) {
        DeviceType.DESKTOP -> Icons.Rounded.Computer
        DeviceType.MOBILE -> Icons.Rounded.Smartphone
        DeviceType.TABLET -> Icons.Rounded.TabletAndroid
        else -> Icons.Rounded.Devices
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.cardBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapsed)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primary.copy(alpha = 0.12f))
                ) {
                    Icon(deviceIcon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(19.dp))
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 8.dp)
                ) {
                    Text(
                        text = device.clientName,
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val countLabel = pluralStringResource(R.plurals.sync_device_tab_count, device.tabs.size, device.tabs.size)
                    val meta = if (device.lastModifiedMs > 0L) {
                        "$countLabel · ${formatRelativeTimestamp(device.lastModifiedMs)}"
                    } else {
                        countLabel
                    }
                    Text(
                        text = meta,
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
                if (device.tabs.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.primary.copy(alpha = 0.11f),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAllTabs)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.sync_synced_tabs_open_all),
                                color = colors.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.secondaryText,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(rotation)
                )
            }

            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
            ) {
                Column {
                    device.tabs.forEachIndexed { index, tab ->
                        HorizontalDivider(
                            color = colors.divider.copy(alpha = 0.5f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SyncedTabRow(
                            tab = tab,
                            deviceName = device.clientName,
                            canCloseRemote = canCloseRemote,
                            isClosing = isClosingTab(tab),
                            onClick = { onOpenTabUrl(tab.url) },
                            onCloseRemote = { onCloseRemoteTab(tab) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedTabRow(
    tab: SyncedTabItem,
    deviceName: String,
    canCloseRemote: Boolean,
    isClosing: Boolean,
    onClick: () -> Unit,
    onCloseRemote: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val favicon = rememberModaFoxFavicon(tab.url)
    val host = remember(tab.url) {
        runCatching { Uri.parse(tab.url).host?.removePrefix("www.") }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: tab.url
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = 14.dp,
                end = if (canCloseRemote) 8.dp else 14.dp,
                top = 10.dp,
                bottom = 10.dp
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.7f))
        ) {
            if (favicon != null) {
                Image(
                    bitmap = favicon.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            } else {
                Icon(
                    Icons.Rounded.Public,
                    contentDescription = null,
                    tint = colors.secondaryText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp, end = if (canCloseRemote) 6.dp else 0.dp)
        ) {
            Text(
                text = tab.title.ifBlank { host },
                color = colors.onSurface,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = host,
                color = colors.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
        if (canCloseRemote) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isClosing, onClick = onCloseRemote)
            ) {
                if (isClosing) {
                    CircularProgressIndicator(
                        strokeWidth = 1.8.dp,
                        color = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.sync_close_remote_tab_desc, deviceName),
                        tint = colors.secondaryText,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}
