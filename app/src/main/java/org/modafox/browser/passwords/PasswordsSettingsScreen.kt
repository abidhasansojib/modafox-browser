package org.modafox.browser.passwords

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.autofill.AddressesActivity
import org.modafox.browser.autofill.AutofillPrefs
import org.modafox.browser.autofill.AutofillRepository
import org.modafox.browser.autofill.PaymentMethodsActivity
import org.modafox.browser.browser.webview.ModaFoxAutofill
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.modafox.browser.privacy.DeviceAuthGate
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsPickerOptionBottomSpacing
import org.modafox.browser.settings.common.SettingsPickerOptionContentPadding
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.setup.DefaultChip
import org.modafox.browser.setup.SelectableCard
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxRadioButton
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun PasswordsSettingsPane(activity: SettingsActivity) {
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val hideStatusBar = remember { prefs.getBoolean("hide_status_bar", false) }
    val hideSystemNavigation = remember { prefs.getBoolean("hide_system_navigation", false) }
    val autofillSupported = remember { ModaFoxAutofill.isSupported(activity) }
    val deviceAuthAvailable = remember { DeviceAuthGate.isAuthenticationAvailable(activity) }

    var passwordAutofillMode by remember { mutableStateOf(PasswordPrefs.mode(activity)) }
    var savePasswords by remember { mutableStateOf(PasswordPrefs.isSavePasswordsEnabled(activity)) }
    var autofillPasswords by remember { mutableStateOf(PasswordPrefs.isAutofillPasswordsEnabled(activity)) }
    var requireAuthToAutofill by remember { mutableStateOf(PasswordPrefs.isRequireAuthToAutofill(activity)) }
    var saveAutofillCards by remember { mutableStateOf(AutofillPrefs.isSaveAutofillCardsEnabled(activity)) }
    var saveAutofillAddresses by remember { mutableStateOf(AutofillPrefs.isSaveAutofillAddressesEnabled(activity)) }
    var autofillServiceActive by remember { mutableStateOf(ModaFoxAutofill.hasService(activity)) }
    var modeDialogOpen by remember { mutableStateOf(false) }

    var savedPasswordsCount by remember { mutableIntStateOf(0) }
    var savedCardsCount by remember { mutableIntStateOf(0) }
    var savedAddressesCount by remember { mutableIntStateOf(0) }
    var resumeTick by remember { mutableIntStateOf(0) }

    val passwordsRev by PasswordRepository.revision.collectAsState()
    val cardsRev by AutofillRepository.cardsRevision.collectAsState()
    val addressesRev by AutofillRepository.addressesRevision.collectAsState()

    LaunchedEffect(passwordsRev, resumeTick) {
        savedPasswordsCount = runCatching { PasswordRepository.count(activity) }.getOrDefault(0)
    }
    LaunchedEffect(cardsRev, resumeTick) {
        savedCardsCount = runCatching { AutofillRepository.countCreditCards(activity) }.getOrDefault(0)
    }
    LaunchedEffect(addressesRev, resumeTick) {
        savedAddressesCount = runCatching { AutofillRepository.countAddresses(activity) }.getOrDefault(0)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        autofillServiceActive = ModaFoxAutofill.hasService(activity)
        passwordAutofillMode = PasswordPrefs.mode(activity)
        savePasswords = PasswordPrefs.isSavePasswordsEnabled(activity)
        autofillPasswords = PasswordPrefs.isAutofillPasswordsEnabled(activity)
        requireAuthToAutofill = PasswordPrefs.isRequireAuthToAutofill(activity)
        saveAutofillCards = AutofillPrefs.isSaveAutofillCardsEnabled(activity)
        saveAutofillAddresses = AutofillPrefs.isSaveAutofillAddressesEnabled(activity)
        resumeTick++
    }

    val colors = LocalModaFoxColors.current
    val builtInActive = when (passwordAutofillMode) {
        PasswordAutofillMode.BUILT_IN,
        PasswordAutofillMode.BOTH -> true
        PasswordAutofillMode.AUTO -> !autofillServiceActive
        PasswordAutofillMode.EXTERNAL,
        PasswordAutofillMode.OFF -> false
    }
    val externalActive = autofillSupported && when (passwordAutofillMode) {
        PasswordAutofillMode.EXTERNAL,
        PasswordAutofillMode.BOTH -> true
        PasswordAutofillMode.AUTO -> autofillServiceActive
        PasswordAutofillMode.BUILT_IN,
        PasswordAutofillMode.OFF -> false
    }

    SettingsScreenScaffold {
        SettingsSectionLabel(stringResource(R.string.passwords_title))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Key,
                title = stringResource(R.string.passwords_title),
                summary = if (savedPasswordsCount > 0) {
                    stringResource(R.string.autofill_saved_count, savedPasswordsCount)
                } else {
                    stringResource(R.string.passwords_settings_summary)
                },
                colors = colors,
                showChevron = true,
                onClick = {
                    activity.startActivity(Intent(activity, PasswordsActivity::class.java))
                }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.CreditCard,
                title = stringResource(R.string.autofill_cards_title),
                summary = if (savedCardsCount > 0) {
                    stringResource(R.string.autofill_saved_count, savedCardsCount)
                } else {
                    stringResource(R.string.autofill_cards_settings_summary)
                },
                colors = colors,
                showChevron = true,
                onClick = {
                    activity.startActivity(Intent(activity, PaymentMethodsActivity::class.java))
                }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Home,
                title = stringResource(R.string.autofill_addresses_title),
                summary = if (savedAddressesCount > 0) {
                    stringResource(R.string.autofill_saved_count, savedAddressesCount)
                } else {
                    stringResource(R.string.autofill_addresses_settings_summary)
                },
                colors = colors,
                showChevron = true,
                onClick = {
                    activity.startActivity(Intent(activity, AddressesActivity::class.java))
                }
            )
        }

        SettingsSectionLabel(stringResource(R.string.password_autofill_mode_title))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Password,
                title = stringResource(R.string.password_autofill_mode_title),
                summary = stringResource(passwordAutofillModeLabel(passwordAutofillMode, autofillServiceActive)),
                colors = colors,
                onClick = { modeDialogOpen = true }
            )
            if (builtInActive) {
                RowDivider(colors.divider)
                SettingsRow(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.passwords_save_toggle_title),
                    summary = stringResource(R.string.passwords_save_toggle_summary),
                    colors = colors,
                    onClick = {
                        val next = !savePasswords
                        PasswordPrefs.setSavePasswordsEnabled(activity, next)
                        savePasswords = next
                        ModaFoxGecko.applyPasswordPrefs(activity)
                    },
                    trailing = { ModaFoxSwitch(checked = savePasswords) }
                )
                RowDivider(colors.divider)
                SettingsRow(
                    icon = Icons.Filled.VerifiedUser,
                    title = stringResource(R.string.passwords_autofill_toggle_title),
                    summary = stringResource(R.string.passwords_autofill_toggle_summary),
                    colors = colors,
                    onClick = {
                        val next = !autofillPasswords
                        PasswordPrefs.setAutofillPasswordsEnabled(activity, next)
                        autofillPasswords = next
                        ModaFoxGecko.applyPasswordPrefs(activity)
                    },
                    trailing = { ModaFoxSwitch(checked = autofillPasswords) }
                )
                if (deviceAuthAvailable) {
                    RowDivider(colors.divider)
                    SettingsRow(
                        icon = Icons.Filled.Fingerprint,
                        title = stringResource(R.string.passwords_require_auth_title),
                        summary = stringResource(R.string.passwords_require_auth_summary),
                        colors = colors,
                        onClick = {
                            val next = !requireAuthToAutofill
                            PasswordPrefs.setRequireAuthToAutofill(activity, next)
                            requireAuthToAutofill = next
                            ModaFoxGecko.applyPasswordPrefs(activity)
                        },
                        trailing = { ModaFoxSwitch(checked = requireAuthToAutofill) }
                    )
                }
                RowDivider(colors.divider)
                SettingsRow(
                    icon = Icons.Filled.CreditCard,
                    title = stringResource(R.string.autofill_cards_toggle_title),
                    summary = stringResource(R.string.autofill_cards_toggle_summary),
                    colors = colors,
                    onClick = {
                        val next = !saveAutofillCards
                        AutofillPrefs.setSaveAutofillCardsEnabled(activity, next)
                        saveAutofillCards = next
                        ModaFoxGecko.applyPasswordPrefs(activity)
                    },
                    trailing = { ModaFoxSwitch(checked = saveAutofillCards) }
                )
                RowDivider(colors.divider)
                SettingsRow(
                    icon = Icons.Filled.Home,
                    title = stringResource(R.string.autofill_addresses_toggle_title),
                    summary = stringResource(R.string.autofill_addresses_toggle_summary),
                    colors = colors,
                    onClick = {
                        val next = !saveAutofillAddresses
                        AutofillPrefs.setSaveAutofillAddressesEnabled(activity, next)
                        saveAutofillAddresses = next
                        ModaFoxGecko.applyPasswordPrefs(activity)
                    },
                    trailing = { ModaFoxSwitch(checked = saveAutofillAddresses) }
                )
            }
            if (externalActive) {
                RowDivider(colors.divider)
                SettingsRow(
                    icon = Icons.Filled.ManageAccounts,
                    title = stringResource(R.string.autofill_service_title),
                    summary = stringResource(
                        if (autofillServiceActive) R.string.autofill_service_summary_active
                        else R.string.autofill_service_summary_none
                    ),
                    colors = colors,
                    showChevron = true,
                    onClick = {
                        if (!ModaFoxAutofill.openServicePicker(activity)) {
                            Toast.makeText(activity, R.string.autofill_service_open_failed, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }

        if (modeDialogOpen) {
            PasswordAutofillModeDialog(
                current = passwordAutofillMode,
                autofillSupported = autofillSupported,
                hideStatusBar = hideStatusBar,
                hideSystemNavigation = hideSystemNavigation,
                onConfirm = { newMode ->
                    PasswordPrefs.setMode(activity, newMode)
                    passwordAutofillMode = newMode
                    modeDialogOpen = false
                    ModaFoxGecko.applyPasswordPrefs(activity)
                },
                onDismiss = { modeDialogOpen = false }
            )
        }
    }
}

private fun passwordAutofillModeLabel(
    mode: PasswordAutofillMode,
    externalServiceActive: Boolean
): Int = when (mode) {
    PasswordAutofillMode.AUTO ->
        if (externalServiceActive) R.string.password_autofill_mode_auto_external
        else R.string.password_autofill_mode_auto_builtin
    PasswordAutofillMode.BUILT_IN -> R.string.password_autofill_mode_builtin
    PasswordAutofillMode.EXTERNAL -> R.string.password_autofill_mode_external
    PasswordAutofillMode.BOTH -> R.string.password_autofill_mode_both
    PasswordAutofillMode.OFF -> R.string.password_autofill_mode_off
}

private data class AutofillModeOption(val mode: PasswordAutofillMode, val titleRes: Int, val descRes: Int)

@Composable
private fun PasswordAutofillModeDialog(
    current: PasswordAutofillMode,
    autofillSupported: Boolean,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onConfirm: (PasswordAutofillMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var selected by remember(current) { mutableStateOf(current) }
    val options = remember(autofillSupported) {
        buildList {
            add(AutofillModeOption(PasswordAutofillMode.AUTO, R.string.password_autofill_mode_auto, R.string.password_autofill_mode_auto_desc))
            add(AutofillModeOption(PasswordAutofillMode.BUILT_IN, R.string.password_autofill_mode_builtin, R.string.password_autofill_mode_builtin_desc))
            if (autofillSupported) {
                add(AutofillModeOption(PasswordAutofillMode.EXTERNAL, R.string.password_autofill_mode_external, R.string.password_autofill_mode_external_desc))
                add(AutofillModeOption(PasswordAutofillMode.BOTH, R.string.password_autofill_mode_both, R.string.password_autofill_mode_both_desc))
            }
            add(AutofillModeOption(PasswordAutofillMode.OFF, R.string.password_autofill_mode_off, R.string.password_autofill_mode_off_desc))
        }
    }

    ModaFoxDialog(
        title = stringResource(R.string.password_autofill_mode_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel), color = colors.primary, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { onConfirm(selected) }) {
                    Text(stringResource(android.R.string.ok), color = colors.primary, fontWeight = FontWeight.Medium)
                }
            }
        }
    ) {
        options.forEach { option ->
            val isSelected = selected == option.mode
            SelectableCard(
                selected = isSelected,
                onClick = { selected = option.mode },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding,
                bottomSpacing = SettingsPickerOptionBottomSpacing
            ) {
                ModaFoxRadioButton(selected = isSelected)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(stringResource(option.titleRes), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(option.descRes), color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (option.mode == PasswordAutofillMode.AUTO) {
                    DefaultChip(stringResource(R.string.default_label), colors.primary)
                }
            }
        }
    }
}
