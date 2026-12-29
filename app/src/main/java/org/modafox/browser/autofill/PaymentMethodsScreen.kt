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
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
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
internal fun PaymentMethodsScreen(
    isUnlocked: Boolean,
    authInProgress: Boolean,
    isLoading: Boolean,
    isTemporaryProfile: Boolean,
    cards: List<SavedCreditCard>,
    syncCardsEnabled: Boolean,
    isSyncing: Boolean,
    maxContentWidth: Dp?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onBack: () -> Unit,
    onUnlockClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onCopyCardNumber: (String) -> Unit,
    onAddCard: (CreditCardDraft) -> Unit,
    onUpdateCard: (String, CreditCardDraft) -> Unit,
    onDeleteCard: (SavedCreditCard) -> Unit
) {
    val colors = LocalModaFoxColors.current
    var selectedCard by remember { mutableStateOf<SavedCreditCard?>(null) }
    var editorTarget by remember { mutableStateOf<SavedCreditCard?>(null) }
    var editorOpen by remember { mutableStateOf(false) }

    LaunchedEffect(isUnlocked) {
        if (!isUnlocked) {
            selectedCard = null
            editorTarget = null
            editorOpen = false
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
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = colors.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.autofill_cards_title),
                            color = colors.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                        )
                        if (isUnlocked && !isTemporaryProfile && syncCardsEnabled) {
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
                            !isUnlocked -> CardsLockedView(authInProgress = authInProgress, onUnlockClick = onUnlockClick)
                            isTemporaryProfile -> TemporaryAutofillView(
                                title = stringResource(R.string.autofill_temp_profile_title),
                                summary = stringResource(R.string.autofill_temp_profile_summary)
                            )
                            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
                            }
                            cards.isEmpty() -> EmptyCardsView(onAddClick = {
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
                                    itemsIndexed(cards, key = { _, item -> item.guid }) { index, card ->
                                        val shape = passwordTileShape(index, cards.size)
                                        Surface(
                                            color = colors.cardBackground,
                                            shape = shape,
                                            border = idleBorder,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(shape)
                                                .clickable { selectedCard = card }
                                        ) {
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
                                                        Icons.Filled.CreditCard,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Column(Modifier.weight(1f).padding(start = 12.dp, end = 6.dp)) {
                                                    Text(
                                                        text = listOfNotNull(
                                                            card.networkLabel.takeIf { it.isNotBlank() },
                                                            card.maskedNumber
                                                        ).joinToString(" · "),
                                                        color = colors.onSurface,
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val sub = listOfNotNull(
                                                        card.billingName.takeIf { it.isNotBlank() },
                                                        card.formattedExpiry.takeIf { it.isNotBlank() }
                                                    ).joinToString(" · ")
                                                    if (sub.isNotBlank()) {
                                                        Text(
                                                            text = sub,
                                                            color = colors.secondaryText,
                                                            fontSize = 13.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(top = 2.dp)
                                                        )
                                                    }
                                                }
                                                PasswordTonalIconButton(
                                                    icon = Icons.Filled.ContentCopy,
                                                    contentDescription = stringResource(R.string.autofill_card_copy_number),
                                                    size = 36.dp,
                                                    iconSize = 18.dp,
                                                    onClick = { onCopyCardNumber(card.cardNumber) }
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
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.autofill_card_add_title))
                }
            }
        }
    }

    if (isUnlocked) {
        selectedCard?.let { card ->
            CreditCardDetailSheet(
                card = card,
                hideStatusBar = hideStatusBar,
                hideSystemNavigation = hideSystemNavigation,
                onCopyNumber = { onCopyCardNumber(card.cardNumber) },
                onEdit = {
                    selectedCard = null
                    editorTarget = card
                    editorOpen = true
                },
                onDelete = {
                    selectedCard = null
                    onDeleteCard(card)
                },
                onDismiss = { selectedCard = null }
            )
        }

        if (editorOpen) {
            CreditCardEditorSheet(
                existing = editorTarget,
                hideStatusBar = hideStatusBar,
                hideSystemNavigation = hideSystemNavigation,
                onConfirm = { draft ->
                    val target = editorTarget
                    editorOpen = false
                    editorTarget = null
                    if (target == null) onAddCard(draft) else onUpdateCard(target.guid, draft)
                },
                onDismiss = {
                    editorOpen = false
                    editorTarget = null
                }
            )
        }
    }
}

@Composable
private fun CardsLockedView(authInProgress: Boolean, onUnlockClick: () -> Unit) {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f))
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primary, modifier = Modifier.size(38.dp))
        }
        Text(
            text = stringResource(R.string.autofill_cards_locked_title),
            color = colors.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp)
        )
        Text(
            text = stringResource(R.string.autofill_cards_locked_summary),
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )
        Button(
            onClick = onUnlockClick,
            enabled = !authInProgress,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(stringResource(R.string.passwords_unlock_action), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun TemporaryAutofillView(title: String, summary: String) {
    val colors = LocalModaFoxColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp)
    ) {
        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.primary, modifier = Modifier.size(42.dp))
        Text(
            text = title,
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp)
        )
        Text(
            text = summary,
            color = colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun EmptyCardsView(onAddClick: () -> Unit) {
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
            Icon(Icons.Filled.CreditCard, contentDescription = null, tint = colors.primary, modifier = Modifier.size(34.dp))
        }
        Text(
            text = stringResource(R.string.autofill_cards_empty_title),
            color = colors.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp)
        )
        Text(
            text = stringResource(R.string.autofill_cards_empty_summary),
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
            Text(stringResource(R.string.autofill_card_add_title))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreditCardDetailSheet(
    card: SavedCreditCard,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onCopyNumber: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val idleBorder = passwordTileIdleBorder(colors)
    var revealed by remember(card.guid) { mutableStateOf(false) }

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
                    title = card.networkLabel.ifBlank { stringResource(R.string.autofill_cards_title) },
                    subtitle = card.maskedNumber,
                    fallbackIcon = Icons.Filled.CreditCard
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 20.dp)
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
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.autofill_card_field_number),
                                    color = colors.secondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (revealed) {
                                        AutofillVaultStorage.formatCardNumberSpaced(card.cardNumber)
                                    } else {
                                        card.maskedNumber
                                    },
                                    color = colors.onSurface,
                                    fontSize = 15.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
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
                                contentDescription = stringResource(R.string.autofill_card_copy_number),
                                onClick = onCopyNumber
                            )
                        }
                    }

                    Surface(
                        shape = passwordTileShape(1, 3),
                        color = colors.cardBackground,
                        border = idleBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
                            Text(
                                text = stringResource(R.string.autofill_card_field_name),
                                color = colors.secondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = card.billingName.ifBlank { "—" },
                                color = colors.onSurface,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = passwordTileShape(2, 3),
                        color = colors.cardBackground,
                        border = idleBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
                            Text(
                                text = stringResource(R.string.autofill_card_field_expiry),
                                color = colors.secondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = card.formattedExpiry.ifBlank { "—" },
                                color = colors.onSurface,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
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
private fun CreditCardEditorSheet(
    existing: SavedCreditCard?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onConfirm: (CreditCardDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)

    var cardNumber by remember(existing?.guid) {
        mutableStateOf(AutofillVaultStorage.normalizeCardNumber(existing?.cardNumber.orEmpty()))
    }
    var holderName by remember(existing?.guid) { mutableStateOf(existing?.billingName.orEmpty()) }
    var expMonth by remember(existing?.guid) {
        mutableStateOf(existing?.expMonth?.takeIf { it in 1..12 }?.toString()?.padStart(2, '0').orEmpty())
    }
    var expYear by remember(existing?.guid) {
        mutableStateOf(existing?.expYear?.takeIf { it > 0L }?.toString().orEmpty())
    }
    val numberFocus = remember(existing?.guid) { FocusRequester() }

    LaunchedEffect(existing?.guid) {
        if (existing == null) {
            org.modafox.browser.util.runQuietly { numberFocus.requestFocus() }
        }
    }

    val digits = AutofillVaultStorage.normalizeCardNumber(cardNumber)
    val detectedType = AutofillVaultStorage.detectCardType(digits)
    val networkName = AutofillVaultStorage.cardNetworkDisplayName(detectedType)
    val numberInvalid = digits.length >= 12 && !AutofillVaultStorage.isValidLuhn(digits)
    val parsedMonth = expMonth.trim().toLongOrNull() ?: 0L
    val parsedYear = expYear.trim().toLongOrNull() ?: 0L
    val expiryValid = AutofillVaultStorage.isValidExpiry(parsedMonth, parsedYear)
    val canSave = digits.length in 12..19 && AutofillVaultStorage.isValidLuhn(digits) && expiryValid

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
                        if (existing == null) R.string.autofill_card_add_title
                        else R.string.autofill_card_edit_title
                    ),
                    subtitle = networkName.ifBlank { null },
                    subtitleColor = colors.primary,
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
                    PasswordTextInputTile(
                        label = stringResource(R.string.autofill_card_field_number),
                        value = cardNumber,
                        onValueChange = { cardNumber = it.filter { c -> c.isDigit() }.take(19) },
                        leadingIcon = Icons.Filled.CreditCard,
                        placeholder = "1234 5678 9012 3456",
                        isError = numberInvalid,
                        errorText = stringResource(R.string.autofill_card_invalid_number),
                        monospace = true,
                        outputTransformation = CardNumberOutputTransformation,
                        shape = passwordTileShape(0, 3),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        focusRequester = numberFocus
                    )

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
                            isError = expMonth.isNotEmpty() && parsedMonth !in 1..12,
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
                            isError = expYear.length >= 2 && !AutofillVaultStorage.isValidExpiry(1L, parsedYear),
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
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    PasswordPrimaryPillButton(
                        text = stringResource(R.string.action_save),
                        enabled = canSave,
                        onClick = {
                            onConfirm(
                                CreditCardDraft(
                                    billingName = holderName.trim(),
                                    cardNumber = digits,
                                    expMonth = parsedMonth,
                                    expYear = AutofillVaultStorage.normalizeExpiryYear(parsedYear),
                                    cardType = detectedType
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

private object CardNumberOutputTransformation : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val raw = asCharSequence().toString()
        val len = raw.length
        if (len <= 4) return
        val isAmex = AutofillVaultStorage.detectCardType(raw) == "amex" && len <= 15
        if (isAmex) {
            if (len > 10) insert(10, " ")
            insert(4, " ")
        } else {
            var pos = ((len - 1) / 4) * 4
            while (pos >= 4) {
                insert(pos, " ")
                pos -= 4
            }
        }
    }
}
