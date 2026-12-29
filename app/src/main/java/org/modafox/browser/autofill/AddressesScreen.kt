package org.modafox.browser.autofill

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkunreadMailbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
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
import org.modafox.browser.passwords.PasswordDangerPillButton
import org.modafox.browser.passwords.PasswordPrimaryPillButton
import org.modafox.browser.passwords.PasswordSecondaryPillButton
import org.modafox.browser.passwords.PasswordSheetDragHandle
import org.modafox.browser.passwords.PasswordSheetHeader
import org.modafox.browser.passwords.PasswordSheetShape
import org.modafox.browser.passwords.PasswordTextInputTile
import org.modafox.browser.passwords.PasswordTonalIconButton
import org.modafox.browser.passwords.passwordTileIdleBorder
import org.modafox.browser.passwords.passwordTileShape
import org.modafox.browser.ui.AdaptiveWidthContainer
import org.modafox.browser.ui.ModaFoxDialogStatusBarEffect
import org.modafox.browser.ui.ModaFoxSheetWindowInsets
import org.modafox.browser.ui.rememberModaFoxBottomSheetState
import org.modafox.browser.ui.rememberSheetFlingConnection
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
internal fun AddressesScreen(
    isLoading: Boolean,
    isTemporaryProfile: Boolean,
    addresses: List<SavedAddress>,
    syncAddressesEnabled: Boolean,
    isSyncing: Boolean,
    maxContentWidth: Dp?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onBack: () -> Unit,
    onSyncNowClick: () -> Unit,
    onCopyText: (label: String, text: String, isFullAddress: Boolean) -> Unit,
    onAddAddress: (AddressDraft) -> Unit,
    onUpdateAddress: (String, AddressDraft) -> Unit,
    onDeleteAddress: (SavedAddress) -> Unit
) {
    val colors = LocalModaFoxColors.current
    var selectedAddress by remember { mutableStateOf<SavedAddress?>(null) }
    var editorTarget by remember { mutableStateOf<SavedAddress?>(null) }
    var editorOpen by remember { mutableStateOf(false) }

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
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = colors.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.autofill_addresses_title),
                            color = colors.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                        )
                        if (!isTemporaryProfile && syncAddressesEnabled) {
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
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AdaptiveWidthContainer(maxContentWidth = maxContentWidth, modifier = Modifier.fillMaxSize()) {
                        when {
                            isTemporaryProfile -> TemporaryAutofillView(
                                title = stringResource(R.string.autofill_temp_profile_title),
                                summary = stringResource(R.string.autofill_temp_profile_summary)
                            )
                            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
                            }
                            addresses.isEmpty() -> EmptyAddressesView(onAddClick = {
                                editorTarget = null
                                editorOpen = true
                            })
                            else -> {
                                val idleBorder = passwordTileIdleBorder(colors)
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(addresses, key = { _, item -> item.guid }) { index, address ->
                                        val shape = passwordTileShape(index, addresses.size)
                                        Surface(
                                            color = colors.cardBackground,
                                            shape = shape,
                                            border = idleBorder,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(shape)
                                                .clickable { selectedAddress = address }
                                        ) {
                                            val addressCopyLabel = stringResource(R.string.autofill_addresses_title)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, end = 10.dp, top = 13.dp, bottom = 13.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.primary.copy(alpha = 0.12f))
                                                ) {
                                                    Icon(
                                                        Icons.Filled.LocationOn,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)) {
                                                    Text(
                                                        text = address.displayTitle,
                                                        color = colors.onSurface,
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (address.displaySummary.isNotBlank()) {
                                                        Text(
                                                            text = address.displaySummary,
                                                            color = colors.secondaryText,
                                                            fontSize = 13.sp,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(top = 2.dp)
                                                        )
                                                    }
                                                }
                                                PasswordTonalIconButton(
                                                    icon = Icons.Filled.ContentCopy,
                                                    contentDescription = stringResource(R.string.action_copy),
                                                    size = 36.dp,
                                                    iconSize = 18.dp,
                                                    onClick = { onCopyText(addressCopyLabel, address.formattedForCopy, true) }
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

            if (!isTemporaryProfile) {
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
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.autofill_address_add_title))
                }
            }
        }
    }

    selectedAddress?.let { address ->
        AddressDetailSheet(
            address = address,
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onCopyText = onCopyText,
            onEdit = {
                selectedAddress = null
                editorTarget = address
                editorOpen = true
            },
            onDelete = {
                selectedAddress = null
                onDeleteAddress(address)
            },
            onDismiss = { selectedAddress = null }
        )
    }

    if (editorOpen) {
        AddressEditorSheet(
            existing = editorTarget,
            hideStatusBar = hideStatusBar,
            hideSystemNavigation = hideSystemNavigation,
            onConfirm = { draft ->
                val target = editorTarget
                editorOpen = false
                editorTarget = null
                if (target == null) onAddAddress(draft) else onUpdateAddress(target.guid, draft)
            },
            onDismiss = {
                editorOpen = false
                editorTarget = null
            }
        )
    }
}

@Composable
private fun EmptyAddressesView(onAddClick: () -> Unit) {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 56.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f))
        ) {
            Icon(Icons.Filled.Home, contentDescription = null, tint = colors.primary, modifier = Modifier.size(34.dp))
        }
        Text(
            text = stringResource(R.string.autofill_addresses_empty_title),
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp)
        )
        Text(
            text = stringResource(R.string.autofill_addresses_empty_summary),
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
        )
        FilledTonalButton(
            onClick = onAddClick,
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.primary.copy(alpha = 0.12f),
                contentColor = colors.primary
            )
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.autofill_address_add_title))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddressDetailSheet(
    address: SavedAddress,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onCopyText: (label: String, text: String, isFullAddress: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)
    val idleBorder = passwordTileIdleBorder(colors)
    val fullAddressLabel = stringResource(R.string.autofill_addresses_title)

    val detailRows = buildList {
        if (address.name.isNotBlank()) add(R.string.autofill_address_field_name to address.name)
        if (address.organization.isNotBlank()) add(R.string.autofill_address_field_org to address.organization)
        if (address.streetAddress.isNotBlank()) add(R.string.autofill_address_field_street to address.streetAddress)
        val cityLine = listOf(address.addressLevel2, address.addressLevel1, address.postalCode)
            .filter { it.isNotBlank() }.joinToString(", ")
        if (cityLine.isNotBlank()) add(R.string.autofill_address_field_city to cityLine)
        if (address.country.isNotBlank()) add(R.string.autofill_address_field_country to address.country)
        if (address.tel.isNotBlank()) add(R.string.autofill_address_field_phone to address.tel)
        if (address.email.isNotBlank()) add(R.string.autofill_address_field_email to address.email)
    }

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
                    title = address.displayTitle,
                    subtitle = address.country.ifBlank { null },
                    fallbackIcon = Icons.Filled.Home,
                    trailing = {
                        PasswordTonalIconButton(
                            icon = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.action_copy),
                            active = true,
                            size = 38.dp,
                            iconSize = 18.dp,
                            onClick = { onCopyText(fullAddressLabel, address.formattedForCopy, true) }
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
                    detailRows.forEachIndexed { index, (labelRes, value) ->
                        val label = stringResource(labelRes)
                        Surface(
                            shape = passwordTileShape(index, detailRows.size),
                            color = colors.cardBackground,
                            border = idleBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        color = colors.secondaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = value,
                                        color = colors.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                PasswordTonalIconButton(
                                    icon = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.action_copy),
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    onClick = { onCopyText(label, value, false) }
                                )
                            }
                        }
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
private fun AddressEditorSheet(
    existing: SavedAddress?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onConfirm: (AddressDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)

    var name by remember(existing?.guid) { mutableStateOf(existing?.name.orEmpty()) }
    var organization by remember(existing?.guid) { mutableStateOf(existing?.organization.orEmpty()) }
    var street by remember(existing?.guid) { mutableStateOf(existing?.streetAddress.orEmpty()) }
    var city by remember(existing?.guid) { mutableStateOf(existing?.addressLevel2.orEmpty()) }
    var stateRegion by remember(existing?.guid) { mutableStateOf(existing?.addressLevel1.orEmpty()) }
    var postalCode by remember(existing?.guid) { mutableStateOf(existing?.postalCode.orEmpty()) }
    var country by remember(existing?.guid) { mutableStateOf(existing?.country.orEmpty()) }
    var phone by remember(existing?.guid) { mutableStateOf(existing?.tel.orEmpty()) }
    var email by remember(existing?.guid) { mutableStateOf(existing?.email.orEmpty()) }
    val nameFocus = remember(existing?.guid) { FocusRequester() }

    LaunchedEffect(existing?.guid) {
        if (existing == null) {
            org.modafox.browser.util.runQuietly { nameFocus.requestFocus() }
        }
    }

    val draft = AddressDraft(
        name = name,
        organization = organization,
        streetAddress = street,
        addressLevel2 = city,
        addressLevel1 = stateRegion,
        postalCode = postalCode,
        country = country,
        tel = phone,
        email = email
    )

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
                        if (existing == null) R.string.autofill_address_add_title
                        else R.string.autofill_address_edit_title
                    ),
                    subtitle = null,
                    fallbackIcon = Icons.Filled.Home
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
                        label = stringResource(R.string.autofill_address_field_name),
                        value = name,
                        onValueChange = { name = it },
                        leadingIcon = Icons.Filled.Person,
                        shape = passwordTileShape(0, 8),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        focusRequester = nameFocus
                    )
                    PasswordTextInputTile(
                        label = stringResource(R.string.autofill_address_field_org),
                        value = organization,
                        onValueChange = { organization = it },
                        leadingIcon = Icons.Filled.Business,
                        shape = passwordTileShape(1, 8),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    PasswordTextInputTile(
                        label = stringResource(R.string.autofill_address_field_street),
                        value = street,
                        onValueChange = { street = it },
                        leadingIcon = Icons.Filled.LocationOn,
                        shape = passwordTileShape(2, 8),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                        PasswordTextInputTile(
                            label = stringResource(R.string.autofill_address_field_city),
                            value = city,
                            onValueChange = { city = it },
                            leadingIcon = Icons.Filled.LocationCity,
                            shape = RoundedCornerShape(6.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f)
                        )
                        PasswordTextInputTile(
                            label = stringResource(R.string.autofill_address_field_state),
                            value = stateRegion,
                            onValueChange = { stateRegion = it },
                            leadingIcon = Icons.Filled.LocationOn,
                            shape = RoundedCornerShape(6.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                        PasswordTextInputTile(
                            label = stringResource(R.string.autofill_address_field_postal),
                            value = postalCode,
                            onValueChange = { postalCode = it },
                            leadingIcon = Icons.Filled.MarkunreadMailbox,
                            shape = RoundedCornerShape(6.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f)
                        )
                        PasswordTextInputTile(
                            label = stringResource(R.string.autofill_address_field_country),
                            value = country,
                            onValueChange = { country = it },
                            leadingIcon = Icons.Filled.Public,
                            shape = RoundedCornerShape(6.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PasswordTextInputTile(
                        label = stringResource(R.string.autofill_address_field_phone),
                        value = phone,
                        onValueChange = { phone = it },
                        leadingIcon = Icons.Filled.Phone,
                        shape = passwordTileShape(6, 8),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
                    )
                    PasswordTextInputTile(
                        label = stringResource(R.string.autofill_address_field_email),
                        value = email,
                        onValueChange = { email = it },
                        leadingIcon = Icons.Filled.Email,
                        shape = passwordTileShape(7, 8),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done)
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
                        enabled = draft.hasContent(),
                        onClick = { onConfirm(draft) },
                        modifier = Modifier.weight(1.35f)
                    )
                }
            }
        }
    }
}
