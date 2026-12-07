package org.modafox.browser.browser.delegates

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import org.modafox.browser.R
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.webview.ModaFoxWebView
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.translation.ModaFoxTranslations
import org.modafox.browser.translation.PREF_TRANSLATION_OFFER
import org.modafox.browser.translation.PREF_TRANSLATION_SHOW_BUTTON
import org.modafox.browser.translation.PageTranslationState
import org.modafox.browser.translation.TranslateBarRequest
import org.modafox.browser.translation.TranslationLanguageSetting
import org.modafox.browser.ui.showModaFoxSnackbar
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val SETTINGS_DESTINATION_TRANSLATIONS = "translations"

internal fun MainActivity.setupTranslations() {
    uiState.showTranslateButton = prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, true)
    ModaFoxTranslations.offerHandler = { view -> runOnUiThread { onTranslationOffered(view) } }
    ModaFoxTranslations.stateChangeHandler = { view, state -> runOnUiThread { onTranslationStateUpdated(view, state) } }
}

internal fun MainActivity.teardownTranslations() {
    ModaFoxTranslations.offerHandler = null
    ModaFoxTranslations.stateChangeHandler = null
}

private fun MainActivity.onTranslationStateUpdated(view: ModaFoxWebView, state: PageTranslationState) {
    if (isFinishing || isDestroyed) return
    val autoTranslate = ModaFoxTranslations.isAutoTranslateEnabled(this)
    val offerPopup = ModaFoxTranslations.isOfferPopupEnabled(prefs)
    if (!autoTranslate && (offerPopup || !uiState.showTranslateButton)) return
    val docLang = state.docLanguage?.takeIf { it.isNotBlank() } ?: return
    if (!state.isDocLanguageSupported || state.isRequested || state.error != null) return
    if (autoTranslate && view.translator.wasAutoTranslated(docLang)) return
    if (!autoTranslate && view.translator.wasQuietOfferShown(docLang)) return
    val tab = tabManager.activeTab ?: return
    if (tab.webView !== view) return
    val url = view.url ?: return
    if (!url.startsWith("http://") && !url.startsWith("https://")) return

    lifecycleScope.launch {
        val savedTarget = ModaFoxTranslations.savedTarget(this@onTranslationStateUpdated)
        val locale = ModaFoxTranslations.appLocale(this@onTranslationStateUpdated)
        val (preferred, support, neverSite) = coroutineScope {
            val preferredJob = async { ModaFoxTranslations.preferredLanguages() }
            val supportJob = async { ModaFoxTranslations.supportedLanguages(locale) }
            val neverSiteJob = if (!tab.isIncognito) async { view.translator.isNeverTranslateSite() } else null
            Triple(preferredJob.await(), supportJob.await(), neverSiteJob?.await() == true)
        }
        if (neverSite) return@launch
        val skipPreferred = (!autoTranslate || savedTarget == null) &&
            preferred.any { ModaFoxTranslations.sameLanguage(it, docLang) }
        if (skipPreferred) return@launch

        val loadedSupport = support ?: return@launch
        val fromCode = ModaFoxTranslations.findCompatible(docLang, loadedSupport.fromLanguages)?.code ?: return@launch
        val targetCandidates = buildList {
            add(savedTarget)
            add(state.userLanguage)
            addAll(preferred)
            add(locale.toLanguageTag())
        }
        val toCode = targetCandidates.firstNotNullOfOrNull { candidate ->
            ModaFoxTranslations.findCompatible(candidate, loadedSupport.toLanguages)
                ?.takeIf { !ModaFoxTranslations.sameLanguage(it.code, fromCode) }
        }?.code ?: return@launch

        if (ModaFoxTranslations.languageSetting(fromCode) == TranslationLanguageSetting.NEVER) return@launch

        if (isFinishing || isDestroyed) return@launch
        val latest = view.translator.state.value
        if (latest.isRequested || latest.error != null) return@launch

        if (!autoTranslate) {
            if (tabManager.activeTab?.webView === view && !ModaFoxTranslations.isOfferPopupEnabled(prefs)) {
                view.translator.markQuietOffer(docLang)
            }
            return@launch
        }

        if (view.translator.wasAutoTranslated(docLang)) return@launch

        if (ModaFoxTranslations.isMeteredNetwork(this@onTranslationStateUpdated)) {
            val downloadBytes = ModaFoxTranslations.downloadSize(fromCode, toCode) ?: 0L
            if (downloadBytes > 0L) {
                view.translator.markAutoTranslated(docLang)
                if (tabManager.activeTab?.webView === view) {
                    if (ModaFoxTranslations.isOfferPopupEnabled(prefs)) {
                        if (uiState.translateBarRequest == null) {
                            uiState.translateBarRequest = TranslateBarRequest(view, tab.id, allowSiteSetting = !tab.isIncognito, offered = true)
                        }
                    } else {
                        view.translator.markQuietOffer(docLang)
                    }
                }
                return@launch
            }
        }

        view.translator.markAutoTranslated(docLang)
        view.translator.translate(fromCode, toCode)
    }
}

internal fun MainActivity.onTranslationPrefChanged(key: String?) {
    when (key) {
        PREF_TRANSLATION_SHOW_BUTTON -> uiState.showTranslateButton = prefs.getBoolean(PREF_TRANSLATION_SHOW_BUTTON, true)
        PREF_TRANSLATION_OFFER -> ModaFoxTranslations.applyPrefs(this)
    }
}

private fun MainActivity.onTranslationOffered(view: ModaFoxWebView) {
    if (isFinishing || isDestroyed) return
    val tab = tabManager.activeTab ?: return
    if (tab.webView !== view) return
    if (!ModaFoxTranslations.isOfferPopupEnabled(prefs)) return
    if (uiState.translateBarRequest != null) return
    val state = view.translator.state.value
    if (!state.canTranslate || state.isRequested) return
    val docLang = state.docLanguage
    lifecycleScope.launch {
        val preferred = ModaFoxTranslations.preferredLanguages()
        if (docLang != null && preferred.any { ModaFoxTranslations.sameLanguage(it, docLang) }) return@launch
        if (isFinishing || isDestroyed) return@launch
        val activeTab = tabManager.activeTab ?: return@launch
        if (activeTab.webView !== view || uiState.translateBarRequest != null) return@launch
        val latest = view.translator.state.value
        if (!latest.canTranslate || latest.isRequested) return@launch
        uiState.translateBarRequest = TranslateBarRequest(view, activeTab.id, allowSiteSetting = !activeTab.isIncognito, offered = true)
    }
}

internal fun MainActivity.openTranslatePage() {
    val tab = tabManager.activeTab ?: return
    val url = tab.webView.url ?: return
    if (!url.startsWith("http://") && !url.startsWith("https://")) return
    tab.webView.translator.acknowledgeQuietOffer()
    if (uiState.translateBarRequest?.webView === tab.webView) {
        uiState.translateBarRequest = null
        return
    }
    uiState.translateBarRequest = TranslateBarRequest(tab.webView, tab.id, allowSiteSetting = !tab.isIncognito, offered = false)
}

internal fun MainActivity.translatePage(view: ModaFoxWebView, from: String, to: String) {
    ModaFoxTranslations.saveTarget(this, to)
    lifecycleScope.launch {
        val translated = view.translator.translate(from, to)
        val barShowsError = uiState.translateBarRequest?.webView === view && view.translator.state.value.error != null
        if (!translated && !isFinishing && !barShowsError) {
            showModaFoxSnackbar(getString(R.string.translation_failed))
        }
    }
}

internal fun MainActivity.restoreTranslatedPage(view: ModaFoxWebView) {
    lifecycleScope.launch {
        if (!view.translator.restoreOriginal() && !isFinishing) {
            showModaFoxSnackbar(getString(R.string.translation_restore_failed))
        }
    }
}

internal fun MainActivity.openTranslationSettings() {
    startActivity(
        Intent(this, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_OPEN_FRAGMENT, SETTINGS_DESTINATION_TRANSLATIONS)
    )
}
