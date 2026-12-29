package org.modafox.browser.autofill

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.browser.sheets.LongPressContentMaxWidth
import org.modafox.browser.passwords.PasswordPrimaryPillButton
import org.modafox.browser.passwords.PasswordSecondaryPillButton
import org.modafox.browser.passwords.PasswordSheetDragHandle
import org.modafox.browser.passwords.PasswordSheetHeader
import org.modafox.browser.passwords.PasswordSheetShape
import org.modafox.browser.passwords.PasswordTextInputTile
import org.modafox.browser.passwords.passwordTileIdleBorder
import org.modafox.browser.passwords.passwordTileShape
import org.modafox.browser.ui.ModaFoxDialogStatusBarEffect
import org.modafox.browser.ui.ModaFoxSheetWindowInsets
import org.modafox.browser.ui.rememberModaFoxBottomSheetState
import org.modafox.browser.ui.rememberSheetFlingConnection
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.mozilla.geckoview.Autocomplete

data class CreditCardSavePromptRequest(
    val id: String,
    val option: Autocomplete.CreditCardSaveOption,
    val isUpdate: Boolean,
    val existingGuid: String?,
    val onConfirm: (Autocomplete.CreditCardSaveOption) -> Unit,
    val onDismiss: () -> Unit
)

data class CreditCardSelectPromptRequest(
    val id: String,
    val options: List<Autocomplete.CreditCardSelectOption>,
    val onSelect: (Autocomplete.CreditCardSelectOption) -> Unit,
    val onManageCards: () -> Unit,
    val onDismiss: () -> Unit
)

data class AddressSavePromptRequest(
    val id: String,
    val option: Autocomplete.AddressSaveOption,
    val isUpdate: Boolean,
    val existingGuid: String?,
    val onConfirm: (Autocomplete.AddressSaveOption) -> Unit,
    val onDismiss: () -> Unit
)

data class AddressSelectPromptRequest(
    val id: String,
    val options: List<Autocomplete.AddressSelectOption>,
    val onSelect: (Autocomplete.AddressSelectOption) -> Unit,
    val onManageAddresses: () -> Unit,
    val onDismiss: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveCreditCardPromptSheet(
    request: CreditCardSavePromptRequest,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)
    val idleBorder = passwordTileIdleBorder(colors)

    val initial = request.option.value
    val numberDigits = remember(request.id) { AutofillVaultStorage.normalizeCardNumber(initial.number.orEmpty()) }
    val network = remember(numberDigits) {
        AutofillVaultStorage.cardNetworkDisplayName(AutofillVaultStorage.detectCardType(numberDigits))
    }
    val masked = remember(numberDigits) { AutofillVaultStorage.maskCardLast4(numberDigits) }

    var holderName by remember(request.id) { mutableStateOf(initial.name.orEmpty()) }
    var expMonth by remember(request.id) { mutableStateOf(initial.expirationMonth.orEmpty()) }
    var expYear by remember(request.id) { mutableStateOf(initial.expirationYear.orEmpty()) }

    val parsedMonth = expMonth.trim().toLongOrNull() ?: 0L
    val parsedYear = expYear.trim().toLongOrNull() ?: 0L
    val canSave = numberDigits.length in 12..19 && AutofillVaultStorage.isValidExpiry(parsedMonth, parsedYear)

    val dismissPrompt = {
        request.onDismiss()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissPrompt,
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
                        if (request.isUpdate) R.string.autofill_card_prompt_update_title
                        else R.string.autofill_card_prompt_save_title
                    ),
                    subtitle = listOfNotNull(network.takeIf { it.isNotBlank() }, masked).joinToString(" · "),
                    fallbackIcon = Icons.Filled.CreditCard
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
                        shape = passwordTileShape(0, 3),
                        color = colors.cardBackground,
                        border = idleBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CreditCard,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(
                                    text = network.ifBlank { stringResource(R.string.autofill_cards_title) },
                                    color = colors.secondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = masked,
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }

                    PasswordTextInputTile(
                        label = stringResource(R.string.autofill_card_field_name),
                        value = holderName,
                        onValueChange = { holderName = it },
                        leadingIcon = Icons.Filled.Person,
                        shape = passwordTileShape(1, 3),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PasswordTextInputTile(
                            label = stringResource(R.string.autofill_card_field_exp_month),
                            value = expMonth,
                            onValueChange = { expMonth = it.filter { c -> c.isDigit() }.take(2) },
                            leadingIcon = Icons.Filled.DateRange,
                            placeholder = "MM",
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f)
                        )
                        PasswordTextInputTile(
                            label = stringResource(R.string.autofill_card_field_exp_year),
                            value = expYear,
                            onValueChange = { expYear = it.filter { c -> c.isDigit() }.take(4) },
                            leadingIcon = Icons.Filled.DateRange,
                            placeholder = "YYYY",
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.passwords_prompt_not_now),
                        onClick = dismissPrompt,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordPrimaryPillButton(
                        text = stringResource(
                            if (request.isUpdate) R.string.passwords_prompt_update_action
                            else R.string.action_save
                        ),
                        enabled = canSave,
                        onClick = {
                            val updated = Autocomplete.CreditCard.Builder()
                                .guid(request.existingGuid ?: initial.guid)
                                .name(holderName.trim())
                                .number(numberDigits)
                                .expirationMonth(parsedMonth.toString())
                                .expirationYear(AutofillVaultStorage.normalizeExpiryYear(parsedYear).toString())
                                .securityCode("")
                                .build()
                            request.onConfirm(Autocomplete.CreditCardSaveOption(updated))
                            onDismiss()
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
fun SelectCreditCardPromptSheet(
    request: CreditCardSelectPromptRequest,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val idleBorder = passwordTileIdleBorder(colors)

    val dismissPrompt = {
        request.onDismiss()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissPrompt,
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
                    title = stringResource(R.string.autofill_card_select_title),
                    subtitle = null,
                    fallbackIcon = Icons.Filled.CreditCard
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    itemsIndexed(
                        items = request.options,
                        key = { index, opt -> "${opt.value.guid ?: "cc"}:$index" }
                    ) { index, option ->
                        val card = option.value
                        val digits = AutofillVaultStorage.normalizeCardNumber(card.number.orEmpty())
                        val network = AutofillVaultStorage.cardNetworkDisplayName(AutofillVaultStorage.detectCardType(digits))
                        val masked = AutofillVaultStorage.maskCardLast4(digits)
                        val exp = AutofillVaultStorage.formatExpiry(
                            card.expirationMonth.orEmpty().toLongOrNull() ?: 0L,
                            card.expirationYear.orEmpty().toLongOrNull() ?: 0L
                        )
                        val tileShape = passwordTileShape(index, request.options.size)

                        Surface(
                            shape = tileShape,
                            color = colors.cardBackground,
                            border = idleBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(tileShape)
                                .clickable {
                                    request.onSelect(option)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 13.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CreditCard,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)) {
                                    Text(
                                        text = listOfNotNull(network.takeIf { it.isNotBlank() }, masked).joinToString(" · "),
                                        color = colors.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOfNotNull(
                                        card.name.takeIf { it.isNotBlank() },
                                        exp.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            color = colors.secondaryText,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.secondaryText.copy(alpha = 0.6f),
                                    modifier = Modifier.size(20.dp)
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
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.action_cancel),
                        height = 46.dp,
                        onClick = dismissPrompt,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.autofill_cards_manage_action),
                        icon = Icons.Filled.Settings,
                        accented = true,
                        height = 46.dp,
                        onClick = {
                            request.onDismiss()
                            onDismiss()
                            request.onManageCards()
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
fun SaveAddressPromptSheet(
    request: AddressSavePromptRequest,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)
    val idleBorder = passwordTileIdleBorder(colors)

    val draft = remember(request.id) { AutofillRepository.draftFromGecko(request.option.value) }
    val lines = remember(draft) {
        buildList {
            if (draft.name.isNotBlank()) add(Icons.Filled.Person to draft.name)
            val loc = listOf(
                draft.streetAddress.replace("\n", ", "),
                draft.addressLevel2,
                draft.addressLevel1,
                draft.postalCode,
                draft.country
            ).filter { it.isNotBlank() }.joinToString(", ")
            if (loc.isNotBlank()) add(Icons.Filled.LocationOn to loc)
            if (draft.tel.isNotBlank()) add(Icons.Filled.Phone to draft.tel)
            if (draft.email.isNotBlank()) add(Icons.Filled.Email to draft.email)
        }
    }

    val dismissPrompt = {
        request.onDismiss()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissPrompt,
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
                    title = stringResource(
                        if (request.isUpdate) R.string.autofill_address_prompt_update_title
                        else R.string.autofill_address_prompt_save_title
                    ),
                    subtitle = draft.name.ifBlank { null },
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
                    lines.forEachIndexed { index, (icon, text) ->
                        Surface(
                            shape = passwordTileShape(index, lines.size),
                            color = colors.cardBackground,
                            border = idleBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = text,
                                    color = colors.onSurface,
                                    fontSize = 14.5.sp,
                                    lineHeight = 20.sp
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
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.passwords_prompt_not_now),
                        onClick = dismissPrompt,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordPrimaryPillButton(
                        text = stringResource(
                            if (request.isUpdate) R.string.passwords_prompt_update_action
                            else R.string.action_save
                        ),
                        onClick = {
                            val original = request.option.value
                            val updated = if (!request.existingGuid.isNullOrBlank() && original.guid.isNullOrBlank()) {
                                Autocomplete.Address.Builder()
                                    .guid(request.existingGuid)
                                    .name(original.name)
                                    .givenName(original.givenName)
                                    .additionalName(original.additionalName)
                                    .familyName(original.familyName)
                                    .organization(original.organization)
                                    .streetAddress(original.streetAddress)
                                    .addressLevel1(original.addressLevel1)
                                    .addressLevel2(original.addressLevel2)
                                    .addressLevel3(original.addressLevel3)
                                    .postalCode(original.postalCode)
                                    .country(original.country)
                                    .tel(original.tel)
                                    .email(original.email)
                                    .build()
                            } else {
                                original
                            }
                            request.onConfirm(Autocomplete.AddressSaveOption(updated))
                            onDismiss()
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
fun SelectAddressPromptSheet(
    request: AddressSelectPromptRequest,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val idleBorder = passwordTileIdleBorder(colors)

    val dismissPrompt = {
        request.onDismiss()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissPrompt,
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
                    title = stringResource(R.string.autofill_address_select_title),
                    subtitle = null,
                    fallbackIcon = Icons.Filled.Home
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    itemsIndexed(
                        items = request.options,
                        key = { index, opt -> "${opt.value.guid ?: "addr"}:$index" }
                    ) { index, option ->
                        val draft = AutofillRepository.draftFromGecko(option.value)
                        val title = draft.name.ifBlank { draft.streetAddress.lines().firstOrNull().orEmpty() }
                            .ifBlank { draft.email }.ifBlank { draft.tel }
                        val summary = listOf(
                            draft.streetAddress.replace("\n", ", "),
                            draft.addressLevel2,
                            draft.addressLevel1,
                            draft.postalCode,
                            draft.country
                        ).filter { it.isNotBlank() }.joinToString(", ")
                        val tileShape = passwordTileShape(index, request.options.size)

                        Surface(
                            shape = tileShape,
                            color = colors.cardBackground,
                            border = idleBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(tileShape)
                                .clickable {
                                    request.onSelect(option)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 13.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)) {
                                    Text(
                                        text = title,
                                        color = colors.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (summary.isNotBlank() && summary != title) {
                                        Text(
                                            text = summary,
                                            color = colors.secondaryText,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.secondaryText.copy(alpha = 0.6f),
                                    modifier = Modifier.size(20.dp)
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
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.action_cancel),
                        height = 46.dp,
                        onClick = dismissPrompt,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordSecondaryPillButton(
                        text = stringResource(R.string.autofill_addresses_manage_action),
                        icon = Icons.Filled.Settings,
                        accented = true,
                        height = 46.dp,
                        onClick = {
                            request.onDismiss()
                            onDismiss()
                            request.onManageAddresses()
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                }
            }
        }
    }
}
