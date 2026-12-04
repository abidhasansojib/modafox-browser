package org.modafox.browser.settings.downloads
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.core.graphics.drawable.toBitmap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import org.modafox.browser.ui.ModaFoxOutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.setup.CheckSlot
import org.modafox.browser.setup.SelectableCard
import org.modafox.browser.settings.common.dialogSectionBackground
import org.modafox.browser.settings.common.SettingsPickerOptionBottomSpacing
import org.modafox.browser.settings.common.SettingsPickerOptionContentPadding
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.downloads.DEFAULT_DOWNLOAD_PATH
import org.modafox.browser.downloads.SPEED_LIMIT_UNIT_KB
import org.modafox.browser.downloads.SPEED_LIMIT_UNIT_MB
import org.modafox.browser.downloads.uriToDisplayPath
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.theme.LocalModaFoxColors

private val OptionContentPadding = SettingsPickerOptionContentPadding
private val OptionBottomSpacing = SettingsPickerOptionBottomSpacing

@Composable
fun DownloadLocationDialog(
    locationMode: String,
    customUri: android.net.Uri?,
    savedLocations: List<android.net.Uri>,
    storageInfoText: String,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSelectDefault: () -> Unit,
    onSelectSaved: (android.net.Uri) -> Unit,
    onRemoveSaved: (android.net.Uri) -> Unit,
    onAddFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val isDefault = locationMode != DownloadSettingsKeys.MODE_CUSTOM || customUri == null
    ModaFoxDialog(
        title = stringResource(R.string.download_location_label),
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss
    ) {
        if (storageInfoText.isNotBlank()) {
            Text(
                storageInfoText,
                color = colors.secondaryText,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp)
            )
        }
        SelectableCard(
            selected = isDefault,
            onClick = onSelectDefault,
            cardBackground = colors.surfaceVariant,
            primary = colors.primary,
            contentPadding = OptionContentPadding,
            bottomSpacing = OptionBottomSpacing
        ) {
            Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                Text(
                    stringResource(R.string.download_location_option_default),
                    color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    DEFAULT_DOWNLOAD_PATH,
                    color = colors.secondaryText, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            CheckSlot(isDefault, colors.primary)
        }
        savedLocations.forEach { uri ->
            val selected = !isDefault && uri == customUri
            SelectableCard(
                selected = selected,
                onClick = { onSelectSaved(uri) },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                contentPadding = OptionContentPadding,
                bottomSpacing = OptionBottomSpacing
            ) {
                Text(
                    uriToDisplayPath(uri),
                    color = colors.onSurface, fontSize = 13.5.sp, fontFamily = FontFamily.Monospace,
                    maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp, end = 4.dp)
                )
                IconButton(
                    onClick = { onRemoveSaved(uri) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.download_location_remove),
                        tint = colors.iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                CheckSlot(selected, colors.primary)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onAddFolder)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                androidx.compose.material.icons.Icons.Filled.CreateNewFolder,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                stringResource(R.string.download_location_add_new),
                color = colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
fun DownloadDialogUiDialog(
    current: String,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(title = stringResource(R.string.download_dialog_ui_title), hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation, onDismiss = onDismiss) {
        data class Option(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            Option(DownloadSettingsKeys.DIALOG_UI_STANDARD, R.string.download_dialog_ui_standard, R.string.download_dialog_ui_standard_desc),
            Option(DownloadSettingsKeys.DIALOG_UI_COMPACT, R.string.download_dialog_ui_compact, R.string.download_dialog_ui_compact_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

@Composable
fun DuplicateHandlingDialog(
    current: String,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(title = stringResource(R.string.download_duplicate_handling_title), hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation, onDismiss = onDismiss) {
        data class Option(val key: String, val titleRes: Int, val descRes: Int)
        listOf(
            Option(DownloadSettingsKeys.DUPLICATE_ASK, R.string.download_duplicate_handling_ask, R.string.download_duplicate_handling_ask_desc),
            Option(DownloadSettingsKeys.DUPLICATE_ADD, R.string.download_duplicate_handling_add, R.string.download_duplicate_handling_add_desc),
            Option(DownloadSettingsKeys.DUPLICATE_OVERWRITE, R.string.download_duplicate_handling_overwrite, R.string.download_duplicate_handling_overwrite_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.key, onClick = { onSelect(option.key) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.key, colors.primary)
            }
        }
    }
}

internal fun duplicateHandlingLabelRes(value: String): Int = when (value) {
    DownloadSettingsKeys.DUPLICATE_ADD -> R.string.download_duplicate_handling_add
    DownloadSettingsKeys.DUPLICATE_OVERWRITE -> R.string.download_duplicate_handling_overwrite
    else -> R.string.download_duplicate_handling_ask
}

@Composable
fun MeasurementSystemDialog(
    current: Boolean,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSelect: (decimal: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(title = stringResource(R.string.measurement_system_dialog_title), hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation, onDismiss = onDismiss) {
        data class Option(val decimal: Boolean, val titleRes: Int, val descRes: Int)
        listOf(
            Option(false, R.string.measurement_system_binary, R.string.measurement_system_binary_desc),
            Option(true, R.string.measurement_system_decimal, R.string.measurement_system_decimal_desc)
        ).forEach { option ->
            SelectableCard(
                selected = current == option.decimal, onClick = { onSelect(option.decimal) },
                cardBackground = colors.surfaceVariant, primary = colors.primary,
                contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(current == option.decimal, colors.primary)
            }
        }
    }
}

@Composable
fun DownloadManagerDialog(
    current: String,
    customPackage: String?,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSelect: (appId: String) -> Unit,
    onSelectCustom: (packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var pickingApp by remember { mutableStateOf(false) }
    if (pickingApp) {
        CustomDownloadManagerPickerDialog(
            current = customPackage.takeIf { current == org.modafox.browser.downloads.DownloadManagerAppIds.CUSTOM },
            hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
            onSelect = onSelectCustom,
            onDismiss = { pickingApp = false }
        )
        return
    }
    data class Option(val appId: String, val titleRes: Int)
    val options = listOf(
        Option(org.modafox.browser.downloads.DownloadManagerAppIds.MODAFOX, R.string.download_manager_option_modafox),
        Option(org.modafox.browser.downloads.DownloadManagerAppIds.ONEDM, R.string.download_manager_option_1dm),
        Option(org.modafox.browser.downloads.DownloadManagerAppIds.ONEDM_PLUS, R.string.download_manager_option_1dm_plus),
        Option(org.modafox.browser.downloads.DownloadManagerAppIds.ONEDM_LITE, R.string.download_manager_option_1dm_lite),
        Option(org.modafox.browser.downloads.DownloadManagerAppIds.ADM, R.string.download_manager_option_adm)
    )
    ModaFoxDialog(title = stringResource(R.string.download_manager_dialog_title), hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation, onDismiss = onDismiss) {
        SettingsSection(colors.dialogSectionBackground, bottomSpacing = 12.dp) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    androidx.compose.material.icons.Icons.Filled.Warning, contentDescription = null, tint = colors.colorError,
                    modifier = Modifier.padding(top = 1.dp).size(20.dp)
                )
                Column(Modifier.padding(start = 10.dp)) {
                    Text(
                        stringResource(R.string.download_manager_warning_title), color = colors.onSurface,
                        fontSize = 14.sp, fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.download_manager_custom_note), color = colors.secondaryText,
                        fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        options.forEach { option ->
            val installed = remember(option.appId) { org.modafox.browser.downloads.isDownloadManagerAppInstalled(context, option.appId) }
            val selected = current == option.appId
            Card(
                onClick = { if (installed) onSelect(option.appId) },
                enabled = installed,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = OptionBottomSpacing)
                    .alpha(if (!installed) 0.35f else if (selected) 1.0f else 0.6f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant, disabledContainerColor = colors.surfaceVariant),
                border = if (selected) BorderStroke(3.dp, colors.primary) else null
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(OptionContentPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                        Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        if (!installed) {
                            Text(stringResource(R.string.download_manager_not_installed), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    CheckSlot(selected, colors.primary)
                }
            }
        }
        val customSelected = current == org.modafox.browser.downloads.DownloadManagerAppIds.CUSTOM
        val customLabel = remember(customPackage) { customPackage?.let { org.modafox.browser.downloads.customDownloadManagerLabel(context, it) } }
        val customSubtitle = when {
            customPackage == null -> stringResource(R.string.download_manager_custom_choose)
            customLabel == null -> stringResource(R.string.download_manager_not_installed)
            else -> customLabel
        }
        Card(
            onClick = { pickingApp = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = OptionBottomSpacing)
                .alpha(if (customSelected) 1.0f else 0.6f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant),
            border = if (customSelected) BorderStroke(3.dp, colors.primary) else null
        ) {
            Row(
                Modifier.fillMaxWidth().padding(OptionContentPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(stringResource(R.string.download_manager_option_custom), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(customSubtitle, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                CheckSlot(customSelected, colors.primary)
            }
        }
    }
}

private class CustomDownloadManagerEntry(val packageName: String, val label: String, val icon: androidx.compose.ui.graphics.ImageBitmap?)

@Composable
private fun CustomDownloadManagerPickerDialog(
    current: String?,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSelect: (packageName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val iconSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { 40.dp.roundToPx() }
    val apps by androidx.compose.runtime.produceState<List<CustomDownloadManagerEntry>?>(initialValue = null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            org.modafox.browser.downloads.queryExternalDownloadManagerApps(context).map { app ->
                CustomDownloadManagerEntry(
                    packageName = app.packageName,
                    label = app.label,
                    icon = app.icon?.let { drawable ->
                        runCatching { drawable.toBitmap(iconSizePx, iconSizePx).asImageBitmap() }.getOrNull()
                    }
                )
            }
        }
    }
    ModaFoxDialog(title = stringResource(R.string.download_manager_custom_picker_title), hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation, onDismiss = onDismiss) {
        val list = apps
        when {
            list == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
            }
            list.isEmpty() -> Text(
                stringResource(R.string.download_manager_custom_empty), color = colors.secondaryText, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 4.dp)
            )
            else -> list.forEach { app ->
                val selected = app.packageName == current
                SelectableCard(
                    selected = selected, onClick = { onSelect(app.packageName) },
                    cardBackground = colors.surfaceVariant, primary = colors.primary,
                    contentPadding = OptionContentPadding, bottomSpacing = OptionBottomSpacing
                ) {
                    if (app.icon != null) {
                        androidx.compose.foundation.Image(
                            bitmap = app.icon, contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.Apps, contentDescription = null, tint = colors.iconTint,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        Text(
                            app.label, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            app.packageName, color = colors.secondaryText, fontSize = 12.sp,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    CheckSlot(selected, colors.primary)
                }
            }
        }
    }
}

@Composable
private fun NumberEntryDialog(
    title: String,
    message: String,
    hint: String,
    initialValue: Int,
    minValue: Int,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var text by remember { mutableStateOf(initialValue.toString()) }

    ModaFoxDialog(
        title = title,
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = colors.primary, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { onConfirm(text.toIntOrNull()?.coerceAtLeast(minValue) ?: initialValue) }) {
                    Text(stringResource(R.string.action_ok), color = colors.primary, fontWeight = FontWeight.Medium)
                }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(message, color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            SettingsSection(colors.dialogSectionBackground) {
                Column(Modifier.padding(16.dp)) {
                    ModaFoxOutlinedTextField(
                        value = text,
                        onValueChange = { new -> if (new.all { it.isDigit() }) text = new },
                        label = { Text(hint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun RetryCountDialog(current: Int, hideStatusBar: Boolean, hideSystemNavigation: Boolean, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    NumberEntryDialog(
        title = stringResource(R.string.download_retry_count_dialog_title),
        message = stringResource(R.string.download_retry_count_dialog_message),
        hint = stringResource(R.string.download_retry_count_dialog_hint),
        initialValue = current,
        minValue = 0,
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun RetryIntervalDialog(current: Int, hideStatusBar: Boolean, hideSystemNavigation: Boolean, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    NumberEntryDialog(
        title = stringResource(R.string.download_retry_interval_dialog_title),
        message = stringResource(R.string.download_retry_interval_dialog_message),
        hint = stringResource(R.string.download_retry_interval_dialog_hint),
        initialValue = current,
        minValue = 1,
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
fun SpeedLimitDialog(
    currentAmount: Int,
    currentUnit: String,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onConfirm: (amount: Int, unit: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var amountText by remember { mutableStateOf(if (currentAmount > 0) currentAmount.toString() else "") }
    var unit by remember { mutableStateOf(currentUnit) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    ModaFoxDialog(
        title = stringResource(R.string.download_speed_limit_dialog_title),
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = colors.primary, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { onConfirm(amountText.toIntOrNull()?.coerceAtLeast(0) ?: 0, unit) }) {
                    Text(stringResource(R.string.action_ok), color = colors.primary, fontWeight = FontWeight.Medium)
                }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(
                stringResource(R.string.download_speed_limit_dialog_message),
                color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)
            )
            SettingsSection(colors.dialogSectionBackground) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModaFoxOutlinedTextField(
                        value = amountText,
                        onValueChange = { new -> if (new.all { it.isDigit() }) amountText = new },
                        label = { Text(stringResource(R.string.download_speed_limit_dialog_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.padding(start = 8.dp)) {
                        val unitLabel = stringResource(if (unit == SPEED_LIMIT_UNIT_MB) R.string.speed_limit_unit_mb else R.string.speed_limit_unit_kb)
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { unitMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(unitLabel, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Icon(
                                androidx.compose.material.icons.Icons.Filled.ArrowDownward, contentDescription = null,
                                tint = colors.iconTint, modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = unitMenuExpanded,
                            onDismissRequest = { unitMenuExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = colors.popupBackground
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.speed_limit_unit_kb)) },
                                onClick = { unit = SPEED_LIMIT_UNIT_KB; unitMenuExpanded = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.speed_limit_unit_mb)) },
                                onClick = { unit = SPEED_LIMIT_UNIT_MB; unitMenuExpanded = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
