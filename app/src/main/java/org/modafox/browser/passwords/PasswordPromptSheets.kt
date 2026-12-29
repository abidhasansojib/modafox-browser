package org.modafox.browser.passwords

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.browser.sheets.LongPressContentMaxWidth
import org.modafox.browser.ui.ModaFoxDialogStatusBarEffect
import org.modafox.browser.ui.ModaFoxSheetWindowInsets
import org.modafox.browser.ui.rememberModaFoxBottomSheetState
import org.modafox.browser.ui.rememberModaFoxFavicon
import org.modafox.browser.ui.rememberSheetFlingConnection
import org.modafox.browser.ui.rememberSyncedTextFieldState
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.ui.theme.ModaFoxColors
import org.mozilla.geckoview.Autocomplete

data class LoginSavePromptRequest(
    val id: String,
    val option: Autocomplete.LoginSaveOption,
    val isUpdate: Boolean,
    val existingGuid: String?,
    val onConfirm: (Autocomplete.LoginSaveOption) -> Unit,
    val onNeverSave: (origin: String) -> Unit,
    val onDismiss: () -> Unit
)

data class LoginSelectPromptRequest(
    val id: String,
    val pageUrl: String,
    val options: List<Autocomplete.LoginSelectOption>,
    val onSelect: (Autocomplete.LoginSelectOption) -> Unit,
    val onManagePasswords: () -> Unit,
    val onDismiss: () -> Unit
)

internal val PasswordSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

internal fun passwordTileShape(index: Int, total: Int): Shape {
    val outer = 20.dp
    val inner = 6.dp
    return when {
        total <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

internal fun passwordTileIdleBorder(colors: ModaFoxColors): BorderStroke? =
    if (colors.cardBackground == colors.background) {
        BorderStroke(1.dp, colors.divider.copy(alpha = 0.45f))
    } else {
        null
    }

internal fun passwordStrengthTint(strength: PasswordStrength, colors: ModaFoxColors): Color = when (strength) {
    PasswordStrength.WEAK -> colors.colorError
    PasswordStrength.FAIR -> if (colors.isLight) Color(0xFFB26A00) else Color(0xFFFFB74D)
    PasswordStrength.STRONG -> colors.primary
    PasswordStrength.VERY_STRONG -> if (colors.isLight) Color(0xFF1E7E34) else Color(0xFF66BB6A)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PasswordSheetDragHandle() {
    val colors = LocalModaFoxColors.current
    BottomSheetDefaults.DragHandle(
        width = 36.dp,
        height = 4.dp,
        color = colors.secondaryText.copy(alpha = 0.35f)
    )
}

@Composable
internal fun PasswordSheetHeader(
    title: String,
    subtitle: String?,
    fallbackIcon: ImageVector,
    favicon: Bitmap? = null,
    subtitleColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalModaFoxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (favicon != null) colors.cardBackground else colors.primary.copy(alpha = 0.14f),
            border = if (favicon != null && colors.cardBackground == colors.background) {
                BorderStroke(1.dp, colors.divider.copy(alpha = 0.4f))
            } else {
                null
            },
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (favicon != null) {
                    Image(
                        bitmap = favicon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp))
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, end = if (trailing != null) 8.dp else 0.dp)
        ) {
            Text(
                text = title,
                color = colors.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.25).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = subtitleColor ?: colors.secondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun PasswordTonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp
) {
    val colors = LocalModaFoxColors.current
    val bg by animateColorAsState(
        targetValue = if (active) colors.primary.copy(alpha = 0.16f) else colors.onSurface.copy(alpha = 0.06f),
        animationSpec = tween(160),
        label = "tonalIconBg"
    )
    val tint by animateColorAsState(
        targetValue = if (active) colors.primary else colors.secondaryText,
        animationSpec = tween(160),
        label = "tonalIconTint"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
internal fun PasswordStrengthPill(
    strength: PasswordStrength,
    modifier: Modifier = Modifier
) {
    val colors = LocalModaFoxColors.current
    val labelRes = when (strength) {
        PasswordStrength.WEAK -> R.string.passwords_strength_weak
        PasswordStrength.FAIR -> R.string.passwords_strength_fair
        PasswordStrength.STRONG -> R.string.passwords_strength_strong
        PasswordStrength.VERY_STRONG -> R.string.passwords_strength_very_strong
    }
    val tint by animateColorAsState(
        targetValue = passwordStrengthTint(strength, colors),
        animationSpec = tween(180),
        label = "strengthPillTint"
    )
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = CircleShape,
        modifier = modifier
    ) {
        Text(
            text = stringResource(labelRes),
            color = tint,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
internal fun PasswordStrengthBar(
    strength: PasswordStrength,
    modifier: Modifier = Modifier
) {
    val colors = LocalModaFoxColors.current
    val filledCount = when (strength) {
        PasswordStrength.WEAK -> 1
        PasswordStrength.FAIR -> 2
        PasswordStrength.STRONG -> 3
        PasswordStrength.VERY_STRONG -> 4
    }
    val tint by animateColorAsState(
        targetValue = passwordStrengthTint(strength, colors),
        animationSpec = tween(180),
        label = "strengthBarTint"
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        repeat(4) { index ->
            val segColor by animateColorAsState(
                targetValue = if (index < filledCount) tint else colors.onSurface.copy(alpha = 0.10f),
                animationSpec = tween(180),
                label = "strengthSeg$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(segColor)
            )
        }
    }
}

@Composable
internal fun PasswordTextInputTile(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    leadingIcon: ImageVector,
    shape: Shape,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isError: Boolean = false,
    errorText: String? = null,
    monospace: Boolean = false,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    focusRequester: FocusRequester = remember { FocusRequester() },
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = LocalModaFoxColors.current
    var focused by remember { mutableStateOf(false) }
    val state = rememberSyncedTextFieldState(value, onValueChange)
    val idleBorderColor = if (colors.cardBackground == colors.background) {
        colors.divider.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.colorError
            focused -> colors.primary
            else -> idleBorderColor
        },
        animationSpec = tween(150),
        label = "inputBorder"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> colors.colorError
            focused -> colors.primary
            else -> colors.secondaryText
        },
        animationSpec = tween(150),
        label = "inputLabel"
    )
    val borderWidth = if (focused || isError) 1.5.dp else if (idleBorderColor != Color.Transparent) 1.dp else 0.dp

    Surface(
        shape = shape,
        color = colors.cardBackground,
        border = if (borderWidth > 0.dp) BorderStroke(borderWidth, borderColor) else null,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                org.modafox.browser.util.runQuietly { focusRequester.requestFocus() }
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = labelColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(min = 26.dp)
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    BasicTextField(
                        state = state,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = keyboardOptions,
                        outputTransformation = outputTransformation,
                        textStyle = TextStyle(
                            color = colors.onSurface,
                            fontSize = 15.5.sp,
                            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { focused = it.isFocused }
                    )
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            color = colors.secondaryText.copy(alpha = 0.5f),
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = trailing
                    )
                }
            }

            AnimatedVisibility(
                visible = isError && !errorText.isNullOrBlank(),
                enter = expandVertically(tween(150)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(120)) + fadeOut(tween(120))
            ) {
                Text(
                    text = errorText.orEmpty(),
                    color = colors.colorError,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun PasswordSecretInputTile(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    passwordVisible: Boolean,
    onToggleVisibility: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        imeAction = ImeAction.Done
    ),
    focusRequester: FocusRequester = remember { FocusRequester() },
    bottomAction: (@Composable () -> Unit)? = null
) {
    val colors = LocalModaFoxColors.current
    var focused by remember { mutableStateOf(false) }
    val state = rememberSyncedTextFieldState(value, onValueChange)
    val strength = remember(value) {
        if (value.isEmpty()) null else PasswordGenerator.evaluateStrength(value)
    }
    val idleBorderColor = if (colors.cardBackground == colors.background) {
        colors.divider.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }
    val borderColor by animateColorAsState(
        targetValue = if (focused) colors.primary else idleBorderColor,
        animationSpec = tween(150),
        label = "secretBorder"
    )
    val labelColor by animateColorAsState(
        targetValue = if (focused) colors.primary else colors.secondaryText,
        animationSpec = tween(150),
        label = "secretLabel"
    )
    val borderWidth = if (focused) 1.5.dp else if (idleBorderColor != Color.Transparent) 1.dp else 0.dp

    Surface(
        shape = shape,
        color = colors.cardBackground,
        border = if (borderWidth > 0.dp) BorderStroke(borderWidth, borderColor) else null,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                org.modafox.browser.util.runQuietly { focusRequester.requestFocus() }
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = labelColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        color = labelColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (strength != null) {
                        PasswordStrengthPill(strength = strength)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .heightIn(min = 34.dp)
                ) {
                    BasicSecureTextField(
                        state = state,
                        textObfuscationMode = if (passwordVisible) {
                            TextObfuscationMode.Visible
                        } else {
                            TextObfuscationMode.Hidden
                        },
                        keyboardOptions = keyboardOptions,
                        textStyle = TextStyle(
                            color = colors.onSurface,
                            fontSize = 15.5.sp,
                            fontFamily = if (passwordVisible) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { focused = it.isFocused }
                    )
                    Spacer(Modifier.width(8.dp))
                    PasswordTonalIconButton(
                        icon = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(
                            if (passwordVisible) R.string.passwords_hide_password else R.string.passwords_show_password
                        ),
                        active = passwordVisible,
                        size = 34.dp,
                        iconSize = 18.dp,
                        onClick = onToggleVisibility
                    )
                }

                AnimatedVisibility(
                    visible = strength != null,
                    enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(140)) + fadeOut(tween(140))
                ) {
                    if (strength != null) {
                        PasswordStrengthBar(
                            strength = strength,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }

            bottomAction?.invoke()
        }
    }
}

@Composable
internal fun PasswordPrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    height: Dp = 48.dp
) {
    val colors = LocalModaFoxColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.onSurface.copy(alpha = 0.10f),
            disabledContentColor = colors.onSurface.copy(alpha = 0.36f)
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = modifier.height(height)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PasswordSecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accented: Boolean = false,
    height: Dp = 48.dp
) {
    val colors = LocalModaFoxColors.current
    val container = when {
        accented -> colors.primary.copy(alpha = 0.12f)
        colors.cardBackground != colors.background -> colors.cardBackground
        else -> colors.onSurface.copy(alpha = 0.08f)
    }
    val contentColor = if (accented) colors.primary else colors.onSurface
    val border = if (!accented && colors.cardBackground == colors.background) {
        BorderStroke(1.dp, colors.divider.copy(alpha = 0.45f))
    } else {
        null
    }
    FilledTonalButton(
        onClick = onClick,
        shape = CircleShape,
        border = border,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier.height(height)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PasswordDangerPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 48.dp
) {
    val colors = LocalModaFoxColors.current
    FilledTonalButton(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.colorErrorContainer,
            contentColor = colors.colorOnErrorContainer
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier.height(height)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveLoginPromptSheet(
    request: LoginSavePromptRequest,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val configuration = LocalConfiguration.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.85f).coerceAtLeast(320.dp)

    val initialEntry = request.option.value
    val origin = initialEntry.origin.orEmpty()
    val host = remember(origin) { PasswordVaultStorage.displayHost(origin) }
    val favicon = rememberModaFoxFavicon(origin)

    var username by remember(request.id) { mutableStateOf(initialEntry.username.orEmpty()) }
    var password by remember(request.id) { mutableStateOf(initialEntry.password.orEmpty()) }
    var showPassword by remember(request.id) { mutableStateOf(false) }

    val dismissPrompt = {
        request.onDismiss()
        onDismiss()
    }
    val confirmSave = {
        val updatedEntry = Autocomplete.LoginEntry.Builder()
            .guid(request.existingGuid ?: initialEntry.guid)
            .origin(origin)
            .formActionOrigin(initialEntry.formActionOrigin)
            .httpRealm(initialEntry.httpRealm)
            .username(username.trim())
            .password(password)
            .build()
        request.onConfirm(Autocomplete.LoginSaveOption(updatedEntry))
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
                        if (request.isUpdate) R.string.passwords_prompt_update_title
                        else R.string.passwords_prompt_save_title
                    ),
                    subtitle = host.ifBlank { null },
                    fallbackIcon = Icons.Filled.Key,
                    favicon = favicon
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
                        label = stringResource(R.string.passwords_field_username),
                        value = username,
                        onValueChange = { username = it },
                        leadingIcon = Icons.Filled.Person,
                        shape = passwordTileShape(0, 2),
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
                        shape = passwordTileShape(1, 2)
                    )
                }

                val showNeverOption = !request.isUpdate && origin.isNotBlank()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
                ) {
                    if (showNeverOption) {
                        PasswordPrimaryPillButton(
                            text = stringResource(R.string.action_save),
                            enabled = password.isNotEmpty(),
                            height = 50.dp,
                            onClick = confirmSave,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PasswordSecondaryPillButton(
                                text = stringResource(R.string.passwords_prompt_never),
                                height = 44.dp,
                                onClick = {
                                    request.onNeverSave(origin)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PasswordSecondaryPillButton(
                                text = stringResource(R.string.passwords_prompt_not_now),
                                height = 44.dp,
                                onClick = dismissPrompt,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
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
                                enabled = password.isNotEmpty(),
                                onClick = confirmSave,
                                modifier = Modifier.weight(1.35f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectLoginPromptSheet(
    request: LoginSelectPromptRequest,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)
    val idleBorder = passwordTileIdleBorder(colors)
    val host = remember(request.pageUrl) { PasswordVaultStorage.displayHost(request.pageUrl) }
    val favicon = rememberModaFoxFavicon(request.pageUrl)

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
                    title = stringResource(R.string.passwords_select_title),
                    subtitle = host.ifBlank { null },
                    fallbackIcon = Icons.Filled.Password,
                    favicon = favicon
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    val hasInsecureForm = remember(request.pageUrl, request.options) {
                        request.pageUrl.startsWith("http://", ignoreCase = true) ||
                            request.options.any { (it.hint and Autocomplete.SelectOption.Hint.INSECURE_FORM) != 0 }
                    }
                    if (hasInsecureForm) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.colorErrorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = colors.colorOnErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.passwords_insecure_form_warning),
                                    color = colors.colorOnErrorContainer,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        itemsIndexed(
                            items = request.options,
                            key = { index, opt -> "${opt.value.guid ?: "opt"}:$index:${opt.hint}" }
                        ) { index, option ->
                            val isGenerated = (option.hint and Autocomplete.SelectOption.Hint.GENERATED) != 0
                            val entry = option.value
                            val entryHost = PasswordVaultStorage.displayHost(entry.origin.orEmpty())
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
                                            imageVector = if (isGenerated) Icons.Rounded.AutoAwesome else Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .padding(start = 12.dp, end = 6.dp)
                                    ) {
                                        Text(
                                            text = if (isGenerated) {
                                                stringResource(R.string.passwords_use_generated)
                                            } else {
                                                entry.username.takeIf { it.isNotBlank() }
                                                    ?: stringResource(R.string.passwords_no_username)
                                            },
                                            color = colors.onSurface,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isGenerated) {
                                                entry.password.orEmpty()
                                            } else {
                                                listOfNotNull(
                                                    entryHost.takeIf { it.isNotBlank() && it != host },
                                                    "••••••••"
                                                ).joinToString(" · ")
                                            },
                                            color = colors.secondaryText,
                                            fontSize = 12.5.sp,
                                            fontFamily = if (isGenerated) FontFamily.Monospace else FontFamily.Default,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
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
                        text = stringResource(R.string.passwords_manage_action),
                        icon = Icons.Filled.Settings,
                        accented = true,
                        height = 46.dp,
                        onClick = {
                            request.onDismiss()
                            onDismiss()
                            request.onManagePasswords()
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                }
            }
        }
    }
}
