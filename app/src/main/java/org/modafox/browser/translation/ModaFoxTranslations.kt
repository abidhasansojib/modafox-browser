package org.modafox.browser.translation

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.preference.PreferenceManager
import org.modafox.browser.browser.webview.ModaFoxWebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.TranslationsController.RuntimeTranslation
import org.mozilla.geckoview.TranslationsController.SessionTranslation
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

const val PREF_TRANSLATION_OFFER = "translation_offer"
const val DEFAULT_TRANSLATION_OFFER = false
const val PREF_TRANSLATION_SHOW_BUTTON = "translation_show_button"
const val PREF_TRANSLATION_TARGET = "translation_target_language"
const val PREF_TRANSLATION_AUTO = "translation_auto_translate"

enum class TranslationLanguageSetting(val geckoValue: String) {
    OFFER(RuntimeTranslation.OFFER),
    ALWAYS(RuntimeTranslation.ALWAYS),
    NEVER(RuntimeTranslation.NEVER);

    companion object {
        fun fromGecko(value: String?): TranslationLanguageSetting =
            entries.firstOrNull { it.geckoValue.equals(value, ignoreCase = true) } ?: OFFER
    }
}

data class TranslationLanguage(val code: String, val name: String)

data class TranslationLanguageSupport(
    val fromLanguages: List<TranslationLanguage>,
    val toLanguages: List<TranslationLanguage>
)

data class TranslationModel(
    val language: TranslationLanguage,
    val isDownloaded: Boolean,
    val size: Long
)

data class PageTranslationState(
    val docLanguage: String? = null,
    val userLanguage: String? = null,
    val isDocLanguageSupported: Boolean = false,
    val requestedFrom: String? = null,
    val requestedTo: String? = null,
    val isEngineReady: Boolean = false,
    val error: String? = null,
    val hasQuietOffer: Boolean = false,
    val isStarting: Boolean = false
) {
    val isRequested: Boolean get() = requestedTo != null || isStarting
    val isTranslating: Boolean get() = isRequested && error == null && !isEngineReady
    val isTranslated: Boolean get() = requestedTo != null && error == null && isEngineReady
    val canTranslate: Boolean
        get() = isDocLanguageSupported && !docLanguage.isNullOrEmpty() && !userLanguage.isNullOrEmpty() &&
            !ModaFoxTranslations.sameLanguage(docLanguage, userLanguage)
}

val EmptyPageTranslationState: StateFlow<PageTranslationState> = MutableStateFlow(PageTranslationState())

internal suspend fun <T> GeckoResult<T>.awaitResult(): Result<T?> = suspendCancellableCoroutine { cont ->
    accept(
        { value -> if (cont.isActive) cont.resume(Result.success(value)) },
        { error -> if (cont.isActive) cont.resume(Result.failure(error ?: IllegalStateException())) }
    )
}

class PageTranslator(
    private val session: GeckoSession,
    private val onOffer: () -> Unit,
    private val onStateChanged: (PageTranslationState) -> Unit = {}
) {

    private val mutableState = MutableStateFlow(PageTranslationState())
    val state: StateFlow<PageTranslationState> = mutableState.asStateFlow()
    @Volatile private var pendingRestorePair: Pair<String, String>? = null
    @Volatile private var autoTranslatedDoc: String? = null
    @Volatile private var quietOfferDoc: String? = null
    @Volatile private var quietOfferDismissedDoc: String? = null
    @Volatile private var quietOfferPulsed: Boolean = false
    @Volatile private var pendingTranslate: Boolean = false

    val delegate = object : SessionTranslation.Delegate {
        override fun onOfferTranslate(session: GeckoSession) {
            onOffer()
        }

        override fun onTranslationStateChange(session: GeckoSession, translationState: SessionTranslation.TranslationState?) {
            if (translationState == null) {
                pendingTranslate = false
                mutableState.value = PageTranslationState()
                return
            }
            val detected = translationState.detectedLanguages
            val pair = translationState.requestedTranslationPair
            if (pair?.toLanguage != null || translationState.error != null) {
                pendingTranslate = false
            }
            val base = PageTranslationState(
                docLanguage = detected?.docLangTag,
                userLanguage = detected?.userLangTag,
                isDocLanguageSupported = detected?.isDocLangTagSupported == true,
                requestedFrom = pair?.fromLanguage,
                requestedTo = pair?.toLanguage,
                isEngineReady = translationState.isEngineReady == true,
                error = translationState.error,
                isStarting = pendingTranslate && pair?.toLanguage == null && translationState.error == null
            )
            val keepQuietOffer = quietOfferDoc != null &&
                !base.isRequested &&
                base.error == null &&
                base.canTranslate &&
                ModaFoxTranslations.sameLanguage(quietOfferDoc, base.docLanguage) &&
                !ModaFoxTranslations.sameLanguage(quietOfferDismissedDoc, base.docLanguage)
            val next = if (keepQuietOffer) base.copy(hasQuietOffer = true) else base
            val prev = mutableState.value
            mutableState.value = next
            val restore = pendingRestorePair
            if (restore != null && !next.isRequested && next.docLanguage != null) {
                pendingRestorePair = null
                val options = SessionTranslation.TranslationOptions.Builder().downloadModel(false).build()
                runCatching { session.sessionTranslation?.translate(restore.first, restore.second, options) }
                return
            }
            if (next != prev) {
                onStateChanged(next)
            }
        }
    }

    fun wasAutoTranslated(docLang: String): Boolean =
        autoTranslatedDoc != null && ModaFoxTranslations.sameLanguage(autoTranslatedDoc, docLang)

    fun markAutoTranslated(docLang: String) {
        autoTranslatedDoc = docLang
    }

    fun wasQuietOfferShown(docLang: String): Boolean =
        ModaFoxTranslations.sameLanguage(quietOfferDoc, docLang) ||
            ModaFoxTranslations.sameLanguage(quietOfferDismissedDoc, docLang)

    fun markQuietOffer(docLang: String) {
        if (wasQuietOfferShown(docLang)) return
        val current = mutableState.value
        if (current.isRequested || current.error != null || !current.canTranslate) return
        quietOfferDoc = docLang
        quietOfferPulsed = false
        mutableState.value = current.copy(hasQuietOffer = true)
    }

    fun acknowledgeQuietOffer() {
        quietOfferDismissedDoc = mutableState.value.docLanguage ?: quietOfferDoc ?: quietOfferDismissedDoc
        quietOfferDoc = null
        quietOfferPulsed = false
        val current = mutableState.value
        if (current.hasQuietOffer) {
            mutableState.value = current.copy(hasQuietOffer = false)
        }
    }

    fun consumeQuietOfferPulse(): Boolean {
        val current = mutableState.value
        if (!current.hasQuietOffer || quietOfferPulsed) return false
        quietOfferPulsed = true
        return true
    }

    fun captureForSuspend() {
        val current = mutableState.value
        val from = current.requestedFrom
        val to = current.requestedTo
        if (current.isTranslated && !from.isNullOrBlank() && !to.isNullOrBlank()) {
            pendingRestorePair = from to to
        }
    }

    fun reset() {
        autoTranslatedDoc = null
        quietOfferDoc = null
        quietOfferDismissedDoc = null
        quietOfferPulsed = false
        pendingTranslate = false
        mutableState.value = PageTranslationState()
    }

    suspend fun translate(from: String, to: String): Boolean {
        val translation = session.sessionTranslation ?: return false
        pendingTranslate = true
        val current = mutableState.value
        if (!current.isRequested || current.error != null) {
            mutableState.value = current.copy(isStarting = true, error = null, hasQuietOffer = false)
        }
        return try {
            val options = SessionTranslation.TranslationOptions.Builder().downloadModel(true).build()
            runCatching { translation.translate(from, to, options) }.getOrNull()?.awaitResult()?.isSuccess == true
        } finally {
            pendingTranslate = false
            val latest = mutableState.value
            if (latest.isStarting && latest.requestedTo == null) {
                mutableState.value = latest.copy(isStarting = false)
            }
        }
    }

    suspend fun restoreOriginal(): Boolean {
        val translation = session.sessionTranslation ?: return false
        return runCatching { translation.restoreOriginalPage() }.getOrNull()?.awaitResult()?.isSuccess == true
    }

    suspend fun isNeverTranslateSite(): Boolean {
        val translation = session.sessionTranslation ?: return false
        return runCatching { translation.getNeverTranslateSiteSetting() }.getOrNull()?.awaitResult()?.getOrNull() == true
    }

    suspend fun setNeverTranslateSite(never: Boolean): Boolean {
        val translation = session.sessionTranslation ?: return false
        return runCatching { translation.setNeverTranslateSiteSetting(never) }.getOrNull()?.awaitResult()?.isSuccess == true
    }
}

object ModaFoxTranslations {

    private const val SUPPORT_CACHE_TTL_MS = 10 * 60_000L

    private data class CachedSupport(
        val localeTag: String,
        val support: TranslationLanguageSupport,
        val fetchedAtMs: Long
    )

    @Volatile var offerHandler: ((ModaFoxWebView) -> Unit)? = null
    @Volatile var stateChangeHandler: ((ModaFoxWebView, PageTranslationState) -> Unit)? = null
    @Volatile private var cachedEngineSupported: Boolean? = null
    @Volatile private var cachedSupport: CachedSupport? = null
    @Volatile private var cachedPreferred: List<String>? = null
    @Volatile private var cachedLanguageSettings: Map<String, TranslationLanguageSetting>? = null
    @Volatile private var warmedUp = false
    private val cachedLanguageSettingByCode = ConcurrentHashMap<String, TranslationLanguageSetting>()
    private val supportMutex = Mutex()
    private val languageSettingsMutex = Mutex()
    private val warmupScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun cachedEngineSupported(): Boolean? = cachedEngineSupported

    fun cachedSupportedLanguages(locale: Locale): TranslationLanguageSupport? =
        cachedSupport?.takeIf { it.localeTag == locale.toLanguageTag() }?.support

    fun cachedPreferredLanguages(): List<String>? = cachedPreferred

    fun warmup(context: Context) {
        if (warmedUp) return
        warmedUp = true
        val appContext = context.applicationContext
        warmupScope.launch {
            if (isEngineSupported()) {
                val locale = appLocale(appContext)
                launch { supportedLanguages(locale) }
                launch { preferredLanguages() }
            }
        }
    }

    fun isOfferPopupEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(PREF_TRANSLATION_OFFER, DEFAULT_TRANSLATION_OFFER)

    fun applyPrefs(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        runCatching {
            GeckoPreferenceController.setGeckoPref("browser.translations.enable", true, GeckoPreferenceController.PREF_BRANCH_USER)
        }
        runCatching {
            GeckoPreferenceController.setGeckoPref(
                "browser.translations.automaticallyPopup",
                isOfferPopupEnabled(prefs),
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
    }

    fun sameLanguage(first: String?, second: String?): Boolean {
        if (first.isNullOrEmpty() || second.isNullOrEmpty()) return false
        return Locale.forLanguageTag(first).language.equals(Locale.forLanguageTag(second).language, ignoreCase = true)
    }

    fun displayName(code: String, locale: Locale, fallback: String? = null, capitalize: Boolean = true): String {
        val name = runCatching { Locale.forLanguageTag(code).getDisplayName(locale) }.getOrNull()
        val resolved = if (name.isNullOrBlank() || name.equals(code, ignoreCase = true)) fallback?.takeIf { it.isNotBlank() } ?: code else name
        if (!capitalize) return resolved
        return resolved.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    fun appLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (locales.size() > 0) locales.get(0) else Locale.getDefault()
    }

    fun findCompatible(code: String?, languages: List<TranslationLanguage>): TranslationLanguage? {
        if (code.isNullOrEmpty()) return null
        return languages.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: languages.firstOrNull { sameLanguage(it.code, code) }
    }

    fun savedTarget(context: Context): String? =
        PreferenceManager.getDefaultSharedPreferences(context).getString(PREF_TRANSLATION_TARGET, null)?.takeIf { it.isNotBlank() }

    fun saveTarget(context: Context, code: String) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString(PREF_TRANSLATION_TARGET, code).apply()
    }

    fun clearTarget(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().remove(PREF_TRANSLATION_TARGET).apply()
    }

    fun isAutoTranslateEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_TRANSLATION_AUTO, false)

    fun setAutoTranslateEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(PREF_TRANSLATION_AUTO, enabled).apply()
    }

    fun defaultTarget(context: Context, state: PageTranslationState): String? {
        val saved = savedTarget(context)
        if (saved != null && !sameLanguage(saved, state.docLanguage)) return saved
        return state.userLanguage?.takeIf { !sameLanguage(it, state.docLanguage) }
    }

    suspend fun isEngineSupported(): Boolean {
        cachedEngineSupported?.let { return it }
        val result = withContext(Dispatchers.Main.immediate) {
            runCatching { RuntimeTranslation.isTranslationsEngineSupported() }.getOrNull()?.awaitResult()
        } ?: return false
        val supported = result.getOrNull() ?: return false
        if (result.isSuccess) cachedEngineSupported = supported
        return supported
    }

    suspend fun preferredLanguages(): List<String> {
        val result = withContext(Dispatchers.Main.immediate) {
            runCatching { RuntimeTranslation.preferredLanguages() }.getOrNull()?.awaitResult()
        }
        val list = result?.getOrNull()
        if (list != null) {
            cachedPreferred = list
            return list
        }
        return cachedPreferred.orEmpty()
    }

    fun isMeteredNetwork(context: Context): Boolean {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        return cm.isActiveNetworkMetered
    }

    suspend fun supportedLanguages(locale: Locale): TranslationLanguageSupport? {
        val tag = locale.toLanguageTag()
        val now = SystemClock.elapsedRealtime()
        cachedSupport?.let { cached ->
            if (cached.localeTag == tag && now - cached.fetchedAtMs < SUPPORT_CACHE_TTL_MS) {
                return cached.support
            }
        }
        return supportMutex.withLock {
            val latestNow = SystemClock.elapsedRealtime()
            cachedSupport?.let { cached ->
                if (cached.localeTag == tag && latestNow - cached.fetchedAtMs < SUPPORT_CACHE_TTL_MS) {
                    return@withLock cached.support
                }
            }
            val support = withContext(Dispatchers.Main.immediate) {
                runCatching { RuntimeTranslation.listSupportedLanguages() }.getOrNull()?.awaitResult()?.getOrNull()
            } ?: return@withLock cachedSupport?.takeIf { it.localeTag == tag }?.support
            val mapped = withContext(Dispatchers.Default) {
                fun map(list: List<org.mozilla.geckoview.TranslationsController.Language>?): List<TranslationLanguage> =
                    list.orEmpty()
                        .map { TranslationLanguage(it.code, displayName(it.code, locale, it.localizedDisplayName)) }
                        .distinctBy { it.code }
                        .sortedBy { it.name.lowercase(locale) }
                TranslationLanguageSupport(map(support.fromLanguages), map(support.toLanguages))
            }
            if (mapped.fromLanguages.isNotEmpty() && mapped.toLanguages.isNotEmpty()) {
                cachedSupport = CachedSupport(tag, mapped, SystemClock.elapsedRealtime())
            }
            mapped
        }
    }

    suspend fun models(locale: Locale): List<TranslationModel>? {
        val models = withContext(Dispatchers.Main.immediate) {
            runCatching { RuntimeTranslation.listModelDownloadStates() }.getOrNull()?.awaitResult()?.getOrNull()
        } ?: return null
        return withContext(Dispatchers.Default) {
            models
                .mapNotNull { model ->
                    val language = model.language ?: return@mapNotNull null
                    TranslationModel(
                        language = TranslationLanguage(language.code, displayName(language.code, locale, language.localizedDisplayName)),
                        isDownloaded = model.isDownloaded == true,
                        size = model.size
                    )
                }
                .sortedBy { it.language.name.lowercase(locale) }
        }
    }

    private suspend fun manage(operation: String, level: String, code: String?): Boolean {
        val builder = RuntimeTranslation.ModelManagementOptions.Builder()
            .operation(operation)
            .operationLevel(level)
        if (code != null) builder.languageToManage(code)
        return runCatching { RuntimeTranslation.manageLanguageModel(builder.build()) }.getOrNull()?.awaitResult()?.isSuccess == true
    }

    suspend fun downloadLanguage(code: String): Boolean = manage(RuntimeTranslation.DOWNLOAD, RuntimeTranslation.LANGUAGE, code)

    suspend fun deleteLanguage(code: String): Boolean = manage(RuntimeTranslation.DELETE, RuntimeTranslation.LANGUAGE, code)

    suspend fun deleteAllLanguages(): Boolean = manage(RuntimeTranslation.DELETE, RuntimeTranslation.ALL, null)

    suspend fun clearCache(): Boolean = manage(RuntimeTranslation.DELETE, RuntimeTranslation.CACHE, null)

    suspend fun downloadSize(from: String, to: String): Long? =
        runCatching { RuntimeTranslation.checkPairDownloadSize(from, to) }.getOrNull()?.awaitResult()?.getOrNull()

    suspend fun languageSetting(code: String): TranslationLanguageSetting? {
        cachedLanguageSettingByCode[code]?.let { return it }
        cachedLanguageSettings?.get(code)?.let {
            cachedLanguageSettingByCode[code] = it
            return it
        }
        val value = withContext(Dispatchers.Main.immediate) {
            runCatching { RuntimeTranslation.getLanguageSetting(code) }.getOrNull()?.awaitResult()?.getOrNull()
        } ?: return null
        return TranslationLanguageSetting.fromGecko(value).also {
            cachedLanguageSettingByCode[code] = it
        }
    }

    suspend fun languageSettings(): Map<String, TranslationLanguageSetting>? {
        cachedLanguageSettings?.let { return it }
        return languageSettingsMutex.withLock {
            cachedLanguageSettings?.let { return@withLock it }
            val settings = withContext(Dispatchers.Main.immediate) {
                runCatching { RuntimeTranslation.getLanguageSettings() }.getOrNull()?.awaitResult()?.getOrNull()
            } ?: return@withLock null
            val mapped = withContext(Dispatchers.Default) {
                settings.mapValues { TranslationLanguageSetting.fromGecko(it.value) }
            }
            cachedLanguageSettingByCode.putAll(mapped)
            cachedLanguageSettings = mapped
            mapped
        }
    }

    suspend fun setLanguageSetting(code: String, setting: TranslationLanguageSetting): Boolean {
        val success = withContext(Dispatchers.Main.immediate) {
            runCatching { RuntimeTranslation.setLanguageSettings(code, setting.geckoValue) }.getOrNull()?.awaitResult()?.isSuccess == true
        }
        if (success) {
            cachedLanguageSettingByCode[code] = setting
            cachedLanguageSettings = cachedLanguageSettings?.let { it + (code to setting) }
        }
        return success
    }

    suspend fun neverTranslateSites(): List<String>? =
        runCatching { RuntimeTranslation.getNeverTranslateSiteList() }.getOrNull()?.awaitResult()?.getOrNull()

    suspend fun removeNeverTranslateSite(origin: String): Boolean =
        runCatching { RuntimeTranslation.setNeverTranslateSpecifiedSite(false, origin) }.getOrNull()?.awaitResult()?.isSuccess == true
}
