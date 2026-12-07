package org.modafox.browser.settings.translations

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsIconTile
import org.modafox.browser.settings.common.SettingsPickerOptionBottomSpacing
import org.modafox.browser.settings.common.SettingsPickerOptionContentPadding
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.setup.SelectableCard
import org.modafox.browser.translation.ModaFoxTranslations
import org.modafox.browser.translation.PREF_TRANSLATION_OFFER
import org.modafox.browser.translation.PREF_TRANSLATION_SHOW_BUTTON
import org.modafox.browser.translation.TranslationLanguage
import org.modafox.browser.translation.TranslationLanguageSetting
import org.modafox.browser.translation.TranslationModel
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxDialogActionFooter
import org.modafox.browser.ui.ModaFoxRadioButton
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.scrollToSelection
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.util.formatFileSize
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private sealed interface TranslationsSettingsDialog {
    data object TargetLanguage : TranslationsSettingsDialog
    data object LanguagePreferences : TranslationsSettingsDialog
    data class LanguageSetting(val language: TranslationLanguage) : TranslationsSettingsDialog
    data object NeverSites : TranslationsSettingsDialog
    data object DeleteAll : TranslationsSettingsDialog
}

@Composable
fun TranslationsSettingsPane(activity: SettingsActivity) {
    val colors = LocalModaFoxColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    val hideStatusBar = remember { prefs.getBoolean("hide_status_bar", false) }
    val hideSystemNavigation = remember { prefs.getBoolean("hide_system_navigation", false) }
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { ModaFoxTranslations.appLocale(activity) }
    val scope = rememberCoroutineScope()

    var offerEnabled by remember { mutableStateOf(ModaFoxTranslations.isOfferPopupEnabled(prefs)) }
    var showButton by remember { mutableStateOf(prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, true)) }
    var autoTranslate by remember { mutableStateOf(ModaFoxTranslations.isAutoTranslateEnabled(activity)) }
    var targetCode by remember { mutableStateOf(ModaFoxTranslations.savedTarget(activity)) }
    var loading by remember { mutableStateOf(true) }
    var engineSupported by remember { mutableStateOf(true) }
    var models by remember { mutableStateOf<List<TranslationModel>?>(null) }
    var busyLanguages by remember { mutableStateOf(emptySet<String>()) }
    var deletingAll by remember { mutableStateOf(false) }
    var clearingCache by remember { mutableStateOf(false) }
    var supportedLanguages by remember { mutableStateOf<List<TranslationLanguage>>(emptyList()) }
    var targetLanguages by remember { mutableStateOf<List<TranslationLanguage>>(emptyList()) }
    var languageSettings by remember { mutableStateOf<Map<String, TranslationLanguageSetting>>(emptyMap()) }
    var neverSites by remember { mutableStateOf<List<String>>(emptyList()) }
    var dialog by remember { mutableStateOf<TranslationsSettingsDialog?>(null) }

    LaunchedEffect(Unit) {
        ModaFoxGecko.init(activity)
        engineSupported = ModaFoxTranslations.isEngineSupported()
        if (engineSupported) {
            coroutineScope {
                val modelsJob = async { ModaFoxTranslations.models(locale) }
                val supportJob = async { ModaFoxTranslations.supportedLanguages(locale) }
                val settingsJob = async { ModaFoxTranslations.languageSettings().orEmpty() }
                val sitesJob = async { ModaFoxTranslations.neverTranslateSites().orEmpty() }
                models = modelsJob.await()
                val support = supportJob.await()
                supportedLanguages = support?.fromLanguages.orEmpty()
                targetLanguages = support?.toLanguages.orEmpty()
                languageSettings = settingsJob.await()
                neverSites = sitesJob.await()
            }
        }
        loading = false
    }

    val preferenceLanguages = remember(supportedLanguages, languageSettings, locale) {
        val codes = (supportedLanguages.map { it.code } + languageSettings.keys).distinct()
        codes.map { code ->
            supportedLanguages.firstOrNull { it.code == code } ?: TranslationLanguage(code, ModaFoxTranslations.displayName(code, locale))
        }.sortedBy { it.name.lowercase(locale) }
    }

    fun showFailure() {
        Toast.makeText(activity, R.string.translation_operation_failed, Toast.LENGTH_SHORT).show()
    }

    fun toggleModel(model: TranslationModel) {
        val code = model.language.code
        if (code in busyLanguages || deletingAll) return
        busyLanguages = busyLanguages + code
        scope.launch {
            val success = if (model.isDownloaded) ModaFoxTranslations.deleteLanguage(code) else ModaFoxTranslations.downloadLanguage(code)
            if (!success) showFailure()
            ModaFoxTranslations.models(locale)?.let { models = it }
            busyLanguages = busyLanguages - code
        }
    }

    fun deleteAll() {
        if (deletingAll) return
        deletingAll = true
        scope.launch {
            if (!ModaFoxTranslations.deleteAllLanguages()) showFailure()
            ModaFoxTranslations.models(locale)?.let { models = it }
            deletingAll = false
        }
    }

    fun clearCache() {
        if (clearingCache || deletingAll) return
        clearingCache = true
        scope.launch {
            if (ModaFoxTranslations.clearCache()) {
                Toast.makeText(activity, R.string.translation_cache_cleared, Toast.LENGTH_SHORT).show()
            } else {
                showFailure()
            }
            ModaFoxTranslations.models(locale)?.let { models = it }
            clearingCache = false
        }
    }

    val controlsEnabled = !loading && engineSupported

    SettingsScreenScaffold(
        overlay = {
            when (val current = dialog) {
                TranslationsSettingsDialog.TargetLanguage -> TargetLanguageDialog(
                    languages = targetLanguages,
                    selectedCode = targetCode,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onSelect = { code ->
                        if (code == null) ModaFoxTranslations.clearTarget(activity) else ModaFoxTranslations.saveTarget(activity, code)
                        targetCode = code
                        dialog = null
                    },
                    onDismiss = { dialog = null }
                )
                TranslationsSettingsDialog.LanguagePreferences -> LanguagePreferencesDialog(
                    languages = preferenceLanguages,
                    settings = languageSettings,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onLanguageClick = { dialog = TranslationsSettingsDialog.LanguageSetting(it) },
                    onDismiss = { dialog = null }
                )
                is TranslationsSettingsDialog.LanguageSetting -> LanguageSettingDialog(
                    language = current.language,
                    current = languageSettings[current.language.code] ?: TranslationLanguageSetting.OFFER,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onSelect = { setting ->
                        val code = current.language.code
                        dialog = TranslationsSettingsDialog.LanguagePreferences
                        scope.launch {
                            if (ModaFoxTranslations.setLanguageSetting(code, setting)) {
                                languageSettings = languageSettings + (code to setting)
                            } else {
                                showFailure()
                            }
                        }
                    },
                    onDismiss = { dialog = TranslationsSettingsDialog.LanguagePreferences }
                )
                TranslationsSettingsDialog.NeverSites -> NeverTranslateSitesDialog(
                    sites = neverSites,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onRemove = { site ->
                        scope.launch {
                            if (ModaFoxTranslations.removeNeverTranslateSite(site)) {
                                neverSites = neverSites - site
                            } else {
                                showFailure()
                            }
                        }
                    },
                    onDismiss = { dialog = null }
                )
                TranslationsSettingsDialog.DeleteAll -> ModaFoxDialog(
                    title = stringResource(R.string.translation_delete_all_confirm_title),
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    onDismiss = { dialog = null },
                    footer = {
                        ModaFoxDialogActionFooter(
                            onCancel = { dialog = null },
                            positiveLabel = stringResource(R.string.action_delete),
                            onPositive = {
                                dialog = null
                                deleteAll()
                            }
                        )
                    }
                ) {
                    Text(
                        stringResource(R.string.translation_delete_all_confirm_message),
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                null -> Unit
            }
        }
    ) {
        SettingsSection(colors.cardBackground) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                SettingsIconTile(Icons.Filled.PrivacyTip, colors)
                Text(
                    stringResource(R.string.translation_settings_privacy),
                    color = colors.secondaryText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f).padding(start = 16.dp)
                )
            }
        }

        SettingsSectionLabel(stringResource(R.string.translation_section_general))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Translate,
                title = stringResource(R.string.translation_offer_title),
                summary = stringResource(R.string.translation_offer_summary),
                colors = colors,
                onClick = {
                    offerEnabled = !offerEnabled
                    prefs.edit().putBoolean(PREF_TRANSLATION_OFFER, offerEnabled).apply()
                    ModaFoxTranslations.applyPrefs(activity)
                },
                trailing = { ModaFoxSwitch(checked = offerEnabled) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.SmartButton,
                title = stringResource(R.string.translation_button_title),
                summary = stringResource(R.string.translation_button_summary),
                colors = colors,
                onClick = {
                    showButton = !showButton
                    prefs.edit().putBoolean(PREF_TRANSLATION_SHOW_BUTTON, showButton).apply()
                },
                trailing = { ModaFoxSwitch(checked = showButton) }
            )
        }

        if (!loading && !engineSupported) {
            SettingsSection(colors.cardBackground) {
                Text(
                    stringResource(R.string.translation_engine_unsupported),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            val targetDisplayName = targetCode?.let { code ->
                targetLanguages.firstOrNull { it.code == code }?.name ?: ModaFoxTranslations.displayName(code, locale)
            }
            TranslationsManagementSections(
                loading = loading,
                controlsEnabled = controlsEnabled,
                hasTargetLanguages = targetLanguages.isNotEmpty(),
                targetDisplayName = targetDisplayName,
                autoTranslate = autoTranslate,
                onTargetLanguageClick = { dialog = TranslationsSettingsDialog.TargetLanguage },
                onAutoTranslateToggle = {
                    autoTranslate = !autoTranslate
                    ModaFoxTranslations.setAutoTranslateEnabled(activity, autoTranslate)
                },
                hasPreferenceLanguages = preferenceLanguages.isNotEmpty(),
                neverSiteCount = neverSites.size,
                models = models,
                busyLanguages = busyLanguages,
                deletingAll = deletingAll,
                clearingCache = clearingCache,
                onLanguagePreferencesClick = { dialog = TranslationsSettingsDialog.LanguagePreferences },
                onNeverSitesClick = { dialog = TranslationsSettingsDialog.NeverSites },
                onModelClick = { toggleModel(it) },
                onClearCacheClick = { clearCache() },
                onDeleteAllClick = { dialog = TranslationsSettingsDialog.DeleteAll }
            )
        }
    }
}

@Composable
private fun TranslationsManagementSections(
    loading: Boolean,
    controlsEnabled: Boolean,
    hasTargetLanguages: Boolean,
    targetDisplayName: String?,
    autoTranslate: Boolean,
    onTargetLanguageClick: () -> Unit,
    onAutoTranslateToggle: () -> Unit,
    hasPreferenceLanguages: Boolean,
    neverSiteCount: Int,
    models: List<TranslationModel>?,
    busyLanguages: Set<String>,
    deletingAll: Boolean,
    clearingCache: Boolean,
    onLanguagePreferencesClick: () -> Unit,
    onNeverSitesClick: () -> Unit,
    onModelClick: (TranslationModel) -> Unit,
    onClearCacheClick: () -> Unit,
    onDeleteAllClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val resolvedTargetLabel = targetDisplayName ?: stringResource(R.string.translation_target_language_auto)
    Column(Modifier.fillMaxWidth()) {
        SettingsSectionLabel(stringResource(R.string.translation_section_automatic))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Language,
                title = stringResource(R.string.translation_target_language_title),
                summary = resolvedTargetLabel,
                colors = colors,
                enabled = controlsEnabled && hasTargetLanguages,
                onClick = { if (controlsEnabled && hasTargetLanguages) onTargetLanguageClick() }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Translate,
                title = stringResource(R.string.translation_auto_translate_title),
                summary = stringResource(R.string.translation_auto_translate_summary, resolvedTargetLabel),
                colors = colors,
                enabled = controlsEnabled,
                onClick = { if (controlsEnabled) onAutoTranslateToggle() },
                trailing = { ModaFoxSwitch(checked = autoTranslate) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Tune,
                title = stringResource(R.string.translation_language_preferences_title),
                summary = stringResource(R.string.translation_language_preferences_summary),
                colors = colors,
                enabled = controlsEnabled && hasPreferenceLanguages,
                onClick = {
                    if (controlsEnabled && hasPreferenceLanguages) onLanguagePreferencesClick()
                }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Block,
                title = stringResource(R.string.translation_never_sites_title),
                summary = if (neverSiteCount == 0) {
                    stringResource(R.string.translation_never_sites_summary_none)
                } else {
                    pluralStringResource(R.plurals.translation_never_sites_count, neverSiteCount, neverSiteCount)
                },
                colors = colors,
                enabled = controlsEnabled,
                onClick = { if (controlsEnabled) onNeverSitesClick() }
            )
        }

        SettingsSectionLabel(stringResource(R.string.translation_section_languages))
        SettingsSection(colors.cardBackground) {
            val currentModels = models
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                }
                currentModels == null -> Text(
                    stringResource(R.string.translation_languages_unavailable),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(16.dp)
                )
                else -> {
                    val downloadedModels = currentModels.filter { it.isDownloaded }
                    val downloadedBytes = downloadedModels.sumOf { it.size.coerceAtLeast(0L) }
                    Text(
                        if (downloadedModels.isNotEmpty()) {
                            pluralStringResource(
                                R.plurals.translation_storage_summary,
                                downloadedModels.size,
                                downloadedModels.size,
                                formatFileSize(downloadedBytes)
                            )
                        } else {
                            stringResource(R.string.translation_languages_hint)
                        },
                        color = if (downloadedModels.isNotEmpty()) colors.primary else colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = if (downloadedModels.isNotEmpty()) FontWeight.Medium else FontWeight.Normal,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
                    )
                    currentModels.forEach { model ->
                        RowDivider(colors.divider)
                        TranslationModelRow(
                            model = model,
                            busy = deletingAll || clearingCache || model.language.code in busyLanguages,
                            onClick = { onModelClick(model) }
                        )
                    }
                    RowDivider(colors.divider)
                    SettingsRow(
                        icon = Icons.Filled.CleaningServices,
                        title = stringResource(R.string.translation_clear_cache_title),
                        summary = stringResource(R.string.translation_clear_cache_summary),
                        colors = colors,
                        enabled = !clearingCache && !deletingAll,
                        onClick = { if (!clearingCache && !deletingAll) onClearCacheClick() }
                    )
                    if (downloadedModels.isNotEmpty()) {
                        RowDivider(colors.divider)
                        SettingsRow(
                            icon = Icons.Filled.DeleteSweep,
                            title = stringResource(R.string.translation_delete_all_title),
                            summary = stringResource(R.string.translation_delete_all_summary),
                            colors = colors,
                            enabled = !deletingAll && !clearingCache,
                            onClick = { if (!deletingAll && !clearingCache) onDeleteAllClick() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TranslationModelRow(model: TranslationModel, busy: Boolean, onClick: () -> Unit) {
    val colors = LocalModaFoxColors.current
    val name = model.language.name
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                name,
                color = colors.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                stringResource(
                    if (model.isDownloaded) R.string.translation_model_downloaded else R.string.translation_model_not_downloaded,
                    formatFileSize(model.size)
                ),
                color = colors.secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (busy) {
                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else {
                IconButton(onClick = onClick) {
                    Icon(
                        imageVector = if (model.isDownloaded) Icons.Filled.Delete else Icons.Filled.Download,
                        contentDescription = stringResource(
                            if (model.isDownloaded) R.string.translation_model_delete else R.string.translation_model_download,
                            name
                        ),
                        tint = if (model.isDownloaded) colors.iconTint else colors.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TranslationsCloseFooter(onDismiss: () -> Unit) {
    val colors = LocalModaFoxColors.current
    Row(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_close), color = colors.primary, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun languageSettingLabel(setting: TranslationLanguageSetting): String = stringResource(
    when (setting) {
        TranslationLanguageSetting.OFFER -> R.string.translation_language_offer
        TranslationLanguageSetting.ALWAYS -> R.string.translation_language_always
        TranslationLanguageSetting.NEVER -> R.string.translation_language_never
    }
)

@Composable
private fun LanguagePreferencesDialog(
    languages: List<TranslationLanguage>,
    settings: Map<String, TranslationLanguageSetting>,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onLanguageClick: (TranslationLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.translation_language_preferences_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = { TranslationsCloseFooter(onDismiss) }
    ) {
        languages.forEach { language ->
            val setting = settings[language.code] ?: TranslationLanguageSetting.OFFER
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { onLanguageClick(language) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(language.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    languageSettingLabel(setting),
                    color = if (setting == TranslationLanguageSetting.OFFER) colors.secondaryText else colors.primary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun LanguageSettingDialog(
    language: TranslationLanguage,
    current: TranslationLanguageSetting,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onSelect: (TranslationLanguageSetting) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val scrollState = rememberScrollState()
    ModaFoxDialog(
        title = language.name,
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        scrollState = scrollState
    ) {
        TranslationLanguageSetting.entries.forEach { setting ->
            val selected = setting == current
            SelectableCard(
                selected = selected,
                onClick = { onSelect(setting) },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding,
                bottomSpacing = SettingsPickerOptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                ModaFoxRadioButton(selected = selected)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(languageSettingLabel(setting), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        stringResource(
                            when (setting) {
                                TranslationLanguageSetting.OFFER -> R.string.translation_language_offer_desc
                                TranslationLanguageSetting.ALWAYS -> R.string.translation_language_always_desc
                                TranslationLanguageSetting.NEVER -> R.string.translation_language_never_desc
                            }
                        ),
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NeverTranslateSitesDialog(
    sites: List<String>,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.translation_never_sites_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = { TranslationsCloseFooter(onDismiss) }
    ) {
        if (sites.isEmpty()) {
            Text(
                stringResource(R.string.translation_never_sites_empty),
                color = colors.secondaryText,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        sites.forEach { site ->
            val label = site.substringAfter("://")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp)
            ) {
                Text(
                    label,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                IconButton(onClick = { onRemove(site) }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.translation_remove_site, label),
                        tint = colors.iconTint
                    )
                }
            }
        }
    }
}

@Composable
private fun TargetLanguageDialog(
    languages: List<TranslationLanguage>,
    selectedCode: String?,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    val scrollState = rememberScrollState()
    ModaFoxDialog(
        title = stringResource(R.string.translation_target_language_title),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        scrollState = scrollState,
        footer = { TranslationsCloseFooter(onDismiss) }
    ) {
        val autoSelected = selectedCode == null
        SelectableCard(
            selected = autoSelected,
            onClick = { onSelect(null) },
            cardBackground = colors.surfaceVariant,
            primary = colors.primary,
            contentPadding = SettingsPickerOptionContentPadding,
            bottomSpacing = SettingsPickerOptionBottomSpacing,
            modifier = Modifier.scrollToSelection(scrollState, autoSelected)
        ) {
            ModaFoxRadioButton(selected = autoSelected)
            Text(
                stringResource(R.string.translation_target_language_auto),
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
            )
        }
        languages.forEach { language ->
            val selected = selectedCode != null && ModaFoxTranslations.sameLanguage(selectedCode, language.code)
            SelectableCard(
                selected = selected,
                onClick = { onSelect(language.code) },
                cardBackground = colors.surfaceVariant,
                primary = colors.primary,
                contentPadding = SettingsPickerOptionContentPadding,
                bottomSpacing = SettingsPickerOptionBottomSpacing,
                modifier = Modifier.scrollToSelection(scrollState, selected)
            ) {
                ModaFoxRadioButton(selected = selected)
                Text(
                    language.name,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
                )
            }
        }
    }
}
