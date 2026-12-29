package org.modafox.browser.passwords

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.browser.sheets.LongPressContentMaxWidth
import org.modafox.browser.ui.AdaptiveWidthContainer
import org.modafox.browser.ui.ModaFoxDialogStatusBarEffect
import org.modafox.browser.ui.ModaFoxSheetWindowInsets
import org.modafox.browser.ui.listscreen.ModaFoxSearchField
import org.modafox.browser.ui.rememberModaFoxBottomSheetState
import org.modafox.browser.ui.rememberModaFoxFavicon
import org.modafox.browser.ui.rememberSheetFlingConnection
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.util.formatRelativeTimestamp

private enum class PasswordSortOrder {
    NAME_ASC,
    RECENTLY_USED,
    RECENTLY_UPDATED
}

@Composable
internal fun PasswordsScreen(
    isUnlocked: Boolean,
    authInProgress: Boolean,
    isLoading: Boolean,
    isTemporaryProfile: Boolean,
    logins: List<SavedLogin>,
    neverSaveOrigins: List<String>,
    showExternalAutofillBanner: Boolean,
    syncPasswordsEnabled: Boolean,
    isSyncing: Boolean,
    maxContentWidth: Dp?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onBack: () -> Unit,
    onUnlockClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onSwitchToBuiltIn: () -> Unit,
    onOpenAutofillSettings: () -> Unit,
    onCopyUsername: (String) -> Unit,
    onCopyPassword: (String) -> Unit,
    onOpenSite: (String) -> Unit,
    onAddLogin: (LoginDraft) -> Unit,
    onUpdateLogin: (String, LoginDraft) -> Unit,
    onDeleteLogin: (SavedLogin) -> Unit,
    onRemoveNeverSave: (String) -> Unit,
    onImportCsvClick: () -> Unit,
    onExportCsvClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(PasswordSortOrder.NAME_ASC) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var overflowMenuOpen by remember { mutableStateOf(false) }

    var selectedLogin by remember { mutableStateOf<SavedLogin?>(null) }
    var editorTarget by remember { mutableStateOf<SavedLogin?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var exceptionsDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(isUnlocked) {
        if (!isUnlocked) {
            selectedLogin = null
            editorTarget = null
            editorOpen = false
            exceptionsDialogOpen = false
            searchActive = false
            searchQuery = ""
        }
    }

    BackHandler(enabled = searchActive) {
        searchActive = false
        searchQuery = ""
    }

    val displayed = remember(logins, searchQuery, sortOrder) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            logins
        } else {
            logins.filter {
                it.displayHost.lowercase().contains(q) ||
                    it.origin.lowercase().contains(q) ||
                    it.username.lowercase().contains(q)
            }
        }
        when (sortOrder) {
            PasswordSortOrder.NAME_ASC -> filtered.sortedWith(
                compareBy<SavedLogin> { it.displayHost.lowercase() }.thenBy { it.username.lowercase() }
            )
            PasswordSortOrder.RECENTLY_USED -> filtered.sortedByDescending { maxOf(it.timeLastUsed, it.timeCreated) }
            PasswordSortOrder.RECENTLY_UPDATED -> filtered.sortedByDescending { maxOf(it.timePasswordChanged, it.timeCreated) }
        }
    }

    Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Surface(color = colors.background, modifier = Modifier.statusBarsPadding()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        IconButton(onClick = {
                            if (searchActive) {
                                searchActive = false
                                searchQuery = ""
                            } else {
                                onBack()
                            }
                        }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = colors.onSurface
                            )
                        }

                        if (searchActive && isUnlocked) {
                            ModaFoxSearchField(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                hint = stringResource(R.string.passwords_search_hint),
                                onClose = {
                                    searchActive = false
                                    searchQuery = ""
                                }
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.passwords_title),
                                color = colors.onSurface,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 4.dp)
                            )
                            if (isUnlocked && !isTemporaryProfile) {
                                IconButton(onClick = { searchActive = true }) {
                                    Icon(
                                        Icons.Filled.Search,
                                        contentDescription = stringResource(R.string.passwords_search_hint),
                                        tint = colors.onSurface
                                    )
                                }
                                if (syncPasswordsEnabled) {
                                    IconButton(onClick = onSyncNowClick, enabled = !isSyncing) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = colors.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Icon(
                                                Icons.Filled.Sync,
                                                contentDescription = stringResource(R.string.sync_action_sync_now),
                                                tint = colors.onSurface
                                            )
                                        }
                                    }
                                }
                                Box {
                                    IconButton(onClick = { sortMenuOpen = true }) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = stringResource(R.string.passwords_sort_title),
                                            tint = colors.onSurface
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = sortMenuOpen,
                                        onDismissRequest = { sortMenuOpen = false },
                                        containerColor = colors.popupBackground
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    stringResource(R.string.passwords_sort_name),
                                                    color = if (sortOrder == PasswordSortOrder.NAME_ASC) colors.primary else colors.onSurface
                                                )
                                            },
                                            onClick = { sortOrder = PasswordSortOrder.NAME_ASC; sortMenuOpen = false }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    stringResource(R.string.passwords_sort_recent_used),
                                                    color = if (sortOrder == PasswordSortOrder.RECENTLY_USED) colors.primary else colors.onSurface
                                                )
                                            },
                                            onClick = { sortOrder = PasswordSortOrder.RECENTLY_USED; sortMenuOpen = false }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    stringResource(R.string.passwords_sort_recent_updated),
                                                    color = if (sortOrder == PasswordSortOrder.RECENTLY_UPDATED) colors.primary else colors.onSurface
                                                )
                                            },
                                            onClick = { sortOrder = PasswordSortOrder.RECENTLY_UPDATED; sortMenuOpen = false }
                                        )
                                    }
                                }
                                Box {
                                    IconButton(onClick = { overflowMenuOpen = true }) {
                                        Icon(
                                            Icons.Filled.MoreVert,
                                            contentDescription = stringResource(R.string.history_more_options),
                                            tint = colors.onSurface
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = overflowMenuOpen,
                                        onDismissRequest = { overflowMenuOpen = false },
                                        containerColor = colors.popupBackground
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.passwords_exceptions_title), color = colors.onSurface) },
                                            leadingIcon = { Icon(Icons.Rounded.Block, null, tint = colors.secondaryText) },
                                            onClick = { overflowMenuOpen = false; exceptionsDialogOpen = true }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.passwords_import_csv), color = colors.onSurface) },
                                            leadingIcon = { Icon(Icons.Filled.FileDownload, null, tint = colors.secondaryText) },
                                            onClick = { overflowMenuOpen = false; onImportCsvClick() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.passwords_export_csv), color = colors.onSurface) },
                                            leadingIcon = { Icon(Icons.Filled.FileUpload, null, tint = colors.secondaryText) },
                                            enabled = logins.isNotEmpty(),
                                            onClick = { overflowMenuOpen = false; onExportCsvClick() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.passwords_autofill_settings), color = colors.onSurface) },
                                            leadingIcon = { Icon(Icons.Filled.Settings, null, tint = colors.secondaryText) },
                                            onClick = { overflowMenuOpen = false; onOpenAutofillSettings() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AdaptiveWidthContainer(maxContentWidth = maxContentWidth, modifier = Modifier.fillMaxSize()) {
                        when {
                            !isUnlocked -> LockedVaultView(
                                authInProgress = authInProgress,
                                onUnlockClick = onUnlockClick
                            )
                            isTemporaryProfile -> TemporaryProfileVaultView()
                            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = colors.primary)
                            }
                            else -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = 96.dp
                                    ),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding()
                                ) {
                                    if (showExternalAutofillBanner) {
                                        item(key = "external_banner") {
                                            ExternalAutofillInfoBanner(
                                                onSwitchToBuiltIn = onSwitchToBuiltIn,
                                                onOpenSettings = onOpenAutofillSettings
                                            )
                                            Spacer(Modifier.height(14.dp))
                                        }
                                    }

                                    if (displayed.isEmpty()) {
                                        item(key = "empty") {
                                            EmptyVaultView(
                                                isSearching = searchQuery.isNotBlank(),
                                                onAddClick = {
                                                    editorTarget = null
                                                    editorOpen = true
                                                }
                                            )
                                        }
                                    } else {
                                        item(key = "count_header") {
                                            Text(
                                                text = stringResource(R.string.passwords_count_label, displayed.size),
                                                color = colors.secondaryText,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
                                            )
                                        }
                                        itemsIndexed(
                                            items = displayed,
                                            key = { _, item -> item.id }
                                        ) { index, login ->
                                            val shape = cardShapeFor(index, displayed.size)
                                            PasswordRowCard(
                                                login = login,
                                                shape = shape,
                                                onClick = { selectedLogin = login },
                                                onCopyPassword = { onCopyPassword(login.password) }
                                            )
                                            if (index < displayed.lastIndex) {
                                                Spacer(Modifier.height(3.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isUnlocked && !isTemporaryProfile) {
                FloatingActionButton(
                    onClick = {
                        editorTarget = null
                        editorOpen = true
                    },
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(20.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.passwords_add_title))
                }
            }
        }
    }

    if (isUnlocked) {
        selectedLogin?.let { login ->
            PasswordDetailSheet(
                login = login,
                hideStatusBar = hideStatusBar,
                hideSystemNavigation = hideSystemNavigation,
                onCopyUsername = { onCopyUsername(login.username) },
                onCopyPassword = { onCopyPassword(login.password) },
                onOpenSite = {
                    selectedLogin = null
                    onOpenSite(login.origin)
                },
                onEdit = {
                    selectedLogin = null
                    editorTarget = login
                    editorOpen = true
                },
                onDelete = {
                    selectedLogin = null
                    onDeleteLogin(login)
                },
                onDismiss = { selectedLogin = null }
            )
        }

        if (editorOpen) {
            PasswordEditorDialog(
                existing = editorTarget,
                hideStatusBar = hideStatusBar,
                hideSystemNavigation = hideSystemNavigation,
                onConfirm = { draft ->
                    val target = editorTarget
                    editorOpen = false
                    editorTarget = null
                    if (target == null) onAddLogin(draft)
                    else onUpdateLogin(target.id, draft)
                },
                onDismiss = {
                    editorOpen = false
                    editorTarget = null
                }
            )
        }

        if (exceptionsDialogOpen) {
            NeverSaveExceptionsDialog(
                origins = neverSaveOrigins,
                hideStatusBar = hideStatusBar,
                hideSystemNavigation = hideSystemNavigation,
                onRemove = onRemoveNeverSave,
                onDismiss = { exceptionsDialogOpen = false }
            )
        }
    }
}

private fun cardShapeFor(index: Int, total: Int): Shape {
    val outer = 20.dp
    val inner = 6.dp
    return when {
        total <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
private fun LockedVaultView(
    authInProgress: Boolean,
    onUnlockClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f))
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(38.dp)
            )
        }
        Text(
            text = stringResource(R.string.passwords_locked_title),
            color = colors.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp)
        )
        Text(
            text = stringResource(R.string.passwords_locked_summary),
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )
        Button(
            onClick = onUnlockClick,
            enabled = !authInProgress,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(stringResource(R.string.passwords_unlock_action), fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun TemporaryProfileVaultView() {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
    ) {
        Icon(
            Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(42.dp)
        )
        Text(
            text = stringResource(R.string.passwords_temp_profile_title),
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp)
        )
        Text(
            text = stringResource(R.string.passwords_temp_profile_summary),
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun ExternalAutofillInfoBanner(
    onSwitchToBuiltIn: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    Surface(
        color = colors.primary.copy(alpha = 0.10f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.padding(top = 2.dp).size(20.dp)
                )
                Column(Modifier.padding(start = 10.dp)) {
                    Text(
                        text = stringResource(R.string.passwords_external_banner_title),
                        color = colors.onSurface,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.passwords_external_banner_summary),
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                TextButton(onClick = onOpenSettings) {
                    Text(stringResource(R.string.passwords_autofill_settings), color = colors.secondaryText)
                }
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(
                    onClick = onSwitchToBuiltIn,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.primary.copy(alpha = 0.16f),
                        contentColor = colors.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.passwords_switch_builtin_action), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultView(
    isSearching: Boolean,
    onAddClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f))
        ) {
            Icon(
                imageVector = if (isSearching) Icons.Filled.SearchOff else Icons.Filled.Password,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Text(
            text = stringResource(
                if (isSearching) R.string.passwords_search_empty else R.string.passwords_empty_title
            ),
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp)
        )
        if (!isSearching) {
            Text(
                text = stringResource(R.string.passwords_empty_summary),
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
            )
            FilledTonalButton(
                onClick = onAddClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.primary.copy(alpha = 0.12f),
                    contentColor = colors.primary
                )
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.passwords_add_title))
            }
        }
    }
}

@Composable
private fun PasswordRowCard(
    login: SavedLogin,
    shape: Shape,
    onClick: () -> Unit,
    onCopyPassword: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val favicon = rememberModaFoxFavicon(login.origin)

    Surface(
        color = colors.cardBackground,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
            ) {
                if (favicon != null) {
                    Image(
                        bitmap = favicon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp).clip(CircleShape)
                    )
                } else {
                    Icon(
                        Icons.Filled.Key,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 6.dp)
            ) {
                Text(
                    text = login.displayHost,
                    color = colors.onSurface,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = login.username.ifBlank { stringResource(R.string.passwords_no_username) },
                    color = colors.secondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            IconButton(onClick = onCopyPassword) {
                Icon(
                    Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.passwords_copy_password),
                    tint = colors.secondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasswordDetailSheet(
    login: SavedLogin,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onCopyUsername: () -> Unit,
    onCopyPassword: () -> Unit,
    onOpenSite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)
    val idleBorder = passwordTileIdleBorder(colors)
    val favicon = rememberModaFoxFavicon(login.origin)
    var revealed by remember(login.id) { mutableStateOf(false) }
    val strength = remember(login.password) { PasswordGenerator.evaluateStrength(login.password) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PasswordSheetShape,
        containerColor = colors.background,
        contentColor = colors.onSurface,
        contentWindowInsets = { ModaFoxSheetWindowInsets },
        dragHandle = { PasswordSheetDragHandle() }
    ) {
        ModaFoxDialogStatusBarEffect(hideStatusBar, hideSystemNavigation)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = LongPressContentMaxWidth)
                    .heightIn(max = maxSheetHeight)
                    .navigationBarsPadding()
            ) {
                PasswordSheetHeader(
                    title = login.displayHost,
                    subtitle = login.origin,
                    fallbackIcon = Icons.Filled.Key,
                    favicon = favicon,
                    trailing = {
                        PasswordTonalIconButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.action_open),
                            active = true,
                            size = 38.dp,
                            iconSize = 19.dp,
                            onClick = onOpenSite
                        )
                    }
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .nestedScroll(rememberSheetFlingConnection(sheetState, consumeFling = false))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    Surface(
                        shape = passwordTileShape(0, 2),
                        color = colors.cardBackground,
                        border = idleBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.passwords_field_username),
                                        color = colors.secondaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = login.username.ifBlank { stringResource(R.string.passwords_no_username) },
                                    color = if (login.username.isBlank()) colors.secondaryText else colors.onSurface,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(top = 5.dp)
                                )
                            }
                            if (login.username.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                PasswordTonalIconButton(
                                    icon = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.passwords_copy_username),
                                    onClick = onCopyUsername
                                )
                            }
                        }
                    }

                    Surface(
                        shape = passwordTileShape(1, 2),
                        color = colors.cardBackground,
                        border = idleBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.passwords_field_password),
                                    color = colors.secondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                PasswordStrengthPill(strength = strength)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                            ) {
                                Text(
                                    text = if (revealed) login.password else "••••••••••••",
                                    color = colors.onSurface,
                                    fontSize = 15.5.sp,
                                    fontFamily = if (revealed) FontFamily.Monospace else FontFamily.Default,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                PasswordTonalIconButton(
                                    icon = if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = stringResource(
                                        if (revealed) R.string.passwords_hide_password else R.string.passwords_show_password
                                    ),
                                    active = revealed,
                                    onClick = { revealed = !revealed }
                                )
                                Spacer(Modifier.width(6.dp))
                                PasswordTonalIconButton(
                                    icon = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.passwords_copy_password),
                                    onClick = onCopyPassword
                                )
                            }
                            PasswordStrengthBar(
                                strength = strength,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }

                    if (login.timeLastUsed > 0L || login.timePasswordChanged > 0L) {
                        val metaParts = buildList {
                            if (login.timeLastUsed > 0L) {
                                add(stringResource(R.string.passwords_last_used, formatRelativeTimestamp(login.timeLastUsed)))
                            }
                            if (login.timePasswordChanged > 0L) {
                                add(stringResource(R.string.passwords_last_updated, formatRelativeTimestamp(login.timePasswordChanged)))
                            }
                        }
                        Text(
                            text = metaParts.joinToString(" · "),
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    PasswordDangerPillButton(
                        text = stringResource(R.string.action_delete),
                        icon = Icons.Filled.Delete,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordPrimaryPillButton(
                        text = stringResource(R.string.action_edit),
                        icon = Icons.Filled.Edit,
                        onClick = onEdit,
                        modifier = Modifier.weight(1.35f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasswordEditorDialog(
    existing: SavedLogin?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onConfirm: (LoginDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)

    var site by remember(existing?.id) { mutableStateOf(existing?.origin.orEmpty()) }
    var username by remember(existing?.id) { mutableStateOf(existing?.username.orEmpty()) }
    var password by remember(existing?.id) { mutableStateOf(existing?.password.orEmpty()) }
    var showPassword by remember(existing?.id) { mutableStateOf(existing == null) }
    val siteFocusRequester = remember(existing?.id) { FocusRequester() }

    LaunchedEffect(existing?.id) {
        if (existing == null) {
            org.modafox.browser.util.runQuietly { siteFocusRequester.requestFocus() }
        }
    }

    val normalizedOrigin = remember(site) { PasswordVaultStorage.normalizeOrigin(site) }
    val siteInvalid = site.trim().isNotEmpty() && normalizedOrigin == null
    val previewHost = remember(normalizedOrigin) {
        normalizedOrigin?.let { PasswordVaultStorage.displayHost(it) }
    }
    val previewFavicon = rememberModaFoxFavicon(normalizedOrigin.orEmpty())
    val canSave = normalizedOrigin != null && password.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PasswordSheetShape,
        containerColor = colors.background,
        contentColor = colors.onSurface,
        contentWindowInsets = { ModaFoxSheetWindowInsets },
        dragHandle = { PasswordSheetDragHandle() }
    ) {
        ModaFoxDialogStatusBarEffect(hideStatusBar, hideSystemNavigation)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = LongPressContentMaxWidth)
                    .heightIn(max = maxSheetHeight)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                PasswordSheetHeader(
                    title = stringResource(
                        if (existing == null) R.string.passwords_add_title
                        else R.string.passwords_edit_title
                    ),
                    subtitle = previewHost,
                    subtitleColor = colors.primary,
                    fallbackIcon = Icons.Filled.Key,
                    favicon = if (normalizedOrigin != null) previewFavicon else null
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .nestedScroll(rememberSheetFlingConnection(sheetState, consumeFling = false))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    PasswordTextInputTile(
                        label = stringResource(R.string.passwords_field_website),
                        value = site,
                        onValueChange = { site = it },
                        leadingIcon = Icons.Filled.Language,
                        placeholder = "https://example.com",
                        isError = siteInvalid,
                        errorText = stringResource(R.string.passwords_invalid_entry_error),
                        shape = passwordTileShape(0, 3),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        ),
                        focusRequester = siteFocusRequester,
                        trailing = if (site.isNotEmpty()) {
                            {
                                PasswordTonalIconButton(
                                    icon = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_clear_search),
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                    onClick = { site = "" }
                                )
                            }
                        } else null
                    )

                    PasswordTextInputTile(
                        label = stringResource(R.string.passwords_field_username),
                        value = username,
                        onValueChange = { username = it },
                        leadingIcon = Icons.Filled.Person,
                        shape = passwordTileShape(1, 3),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )

                    PasswordSecretInputTile(
                        label = stringResource(R.string.passwords_field_password),
                        value = password,
                        onValueChange = { password = it },
                        passwordVisible = showPassword,
                        onToggleVisibility = { showPassword = !showPassword },
                        shape = passwordTileShape(2, 3),
                        bottomAction = {
                            HorizontalDivider(
                                color = colors.divider.copy(alpha = 0.4f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        password = PasswordGenerator.generate()
                                        showPassword = true
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.passwords_generate_action),
                                    color = colors.primary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordPrimaryPillButton(
                        text = stringResource(R.string.action_save),
                        enabled = canSave,
                        onClick = {
                            val origin = normalizedOrigin ?: return@PasswordPrimaryPillButton
                            onConfirm(
                                LoginDraft(
                                    origin = origin,
                                    username = username.trim(),
                                    password = password,
                                    formActionOrigin = existing?.formActionOrigin ?: origin,
                                    httpRealm = existing?.httpRealm,
                                    usernameField = existing?.usernameField.orEmpty(),
                                    passwordField = existing?.passwordField.orEmpty()
                                )
                            )
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NeverSaveExceptionsDialog(
    origins: List<String>,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val idleBorder = passwordTileIdleBorder(colors)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PasswordSheetShape,
        containerColor = colors.background,
        contentColor = colors.onSurface,
        contentWindowInsets = { ModaFoxSheetWindowInsets },
        dragHandle = { PasswordSheetDragHandle() }
    ) {
        ModaFoxDialogStatusBarEffect(hideStatusBar, hideSystemNavigation)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = LongPressContentMaxWidth)
                    .navigationBarsPadding()
            ) {
                PasswordSheetHeader(
                    title = stringResource(R.string.passwords_exceptions_title),
                    subtitle = null,
                    fallbackIcon = Icons.Rounded.Block
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    if (origins.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = colors.cardBackground,
                            border = idleBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.passwords_exceptions_empty),
                                color = colors.secondaryText,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 22.dp)
                            )
                        }
                    } else {
                        origins.forEachIndexed { index, origin ->
                            Surface(
                                shape = passwordTileShape(index, origins.size),
                                color = colors.cardBackground,
                                border = idleBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 10.dp, top = 11.dp, bottom = 11.dp)
                                ) {
                                    Text(
                                        text = PasswordVaultStorage.displayHost(origin),
                                        color = colors.onSurface,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    PasswordTonalIconButton(
                                        icon = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_delete),
                                        size = 32.dp,
                                        iconSize = 16.dp,
                                        onClick = { onRemove(origin) }
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    PasswordPrimaryPillButton(
                        text = stringResource(R.string.action_ok),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
