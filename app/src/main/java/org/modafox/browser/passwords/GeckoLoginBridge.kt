package org.modafox.browser.passwords

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.util.runQuietly
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime

object GeckoLoginBridge : Autocomplete.StorageDelegate {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var appContext: Context? = null

    fun attach(context: Context, runtime: GeckoRuntime) {
        appContext = context.applicationContext
        runtime.autocompleteStorageDelegate = this
        applyGeckoPrefs(context.applicationContext, runtime)
    }

    fun applyGeckoPrefs(context: Context, runtime: GeckoRuntime) {
        val app = context.applicationContext
        appContext = app
        val remember = PasswordPrefs.shouldGeckoRememberLogins(app)
        val autoFillOnLoad = PasswordPrefs.shouldGeckoAutoFillOnLoad(app)
        val builtInActive = PasswordPrefs.effectiveBuiltInActive(app)
        val cardsEnabled = org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInCards(app)
        val addressesEnabled = org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInAddresses(app)
        runQuietly { runtime.settings.loginAutofillEnabled = autoFillOnLoad }
        runQuietly { runtime.settings.creditCardSecurityCodeEnabled = false }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "signon.rememberSignons",
                remember,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "signon.autofillForms",
                autoFillOnLoad,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "signon.autofillForms.http",
                false,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "signon.generation.enabled",
                builtInActive,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "extensions.formautofill.creditCards.supported",
                if (cardsEnabled) "on" else "off",
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "extensions.formautofill.creditCards.enabled",
                cardsEnabled,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "extensions.formautofill.addresses.supported",
                if (addressesEnabled) "on" else "off",
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "extensions.formautofill.addresses.enabled",
                addressesEnabled,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
        runQuietly {
            GeckoPreferenceController.setGeckoPref(
                "extensions.formautofill.addresses.capture.enabled",
                addressesEnabled,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
        }
    }

    /**
     * Resolves the owning profile ID for the active foreground WebView, returning null if
     * the foreground tab is Incognito or belongs to a temporary profile so credentials never
     * leak into private browsing or cross profile boundaries.
     */
    private fun resolveProfileIdForForeground(app: Context): String? {
        val fg = ModaFoxGecko.foregroundView?.get()
        if (fg != null && fg.isPrivate) return null
        val profileId = fg?.profileId?.takeIf { it.isNotBlank() } ?: ActiveProfile.id(app)
        if (PasswordRepository.isTemporaryProfile(app, profileId)) return null
        return profileId
    }

    override fun onLoginFetch(domain: String): GeckoResult<Array<Autocomplete.LoginEntry>> {
        val app = appContext ?: return GeckoResult.fromValue(emptyArray())
        if (!PasswordPrefs.shouldServeBuiltInLogins(app)) {
            return GeckoResult.fromValue(emptyArray())
        }
        val profileId = resolveProfileIdForForeground(app) ?: return GeckoResult.fromValue(emptyArray())
        val result = GeckoResult<Array<Autocomplete.LoginEntry>>()
        scope.launch {
            val logins = runCatching {
                PasswordRepository.getByBaseDomain(app, domain, profileId)
            }.getOrDefault(emptyList())
            result.complete(logins.map { it.toGeckoLoginEntry() }.toTypedArray())
        }
        return result
    }

    override fun onLoginFetch(): GeckoResult<Array<Autocomplete.LoginEntry>> {
        val app = appContext ?: return GeckoResult.fromValue(emptyArray())
        if (!PasswordPrefs.shouldServeBuiltInLogins(app)) {
            return GeckoResult.fromValue(emptyArray())
        }
        val profileId = resolveProfileIdForForeground(app) ?: return GeckoResult.fromValue(emptyArray())
        val result = GeckoResult<Array<Autocomplete.LoginEntry>>()
        scope.launch {
            val logins = runCatching {
                PasswordRepository.list(app, profileId)
            }.getOrDefault(emptyList())
            result.complete(logins.map { it.toGeckoLoginEntry() }.toTypedArray())
        }
        return result
    }

    override fun onLoginSave(login: Autocomplete.LoginEntry) {
        val app = appContext ?: return
        if (!PasswordPrefs.shouldGeckoRememberLogins(app)) return
        val profileId = resolveProfileIdForForeground(app) ?: return
        val origin = login.origin
        val password = login.password
        if (origin.isBlank() || password.isEmpty()) return
        if (PasswordRepository.isNeverSaveOrigin(app, origin, profileId)) return
        val draft = LoginDraft(
            origin = origin,
            username = login.username.orEmpty(),
            password = password,
            formActionOrigin = login.formActionOrigin ?: origin,
            httpRealm = login.httpRealm
        )
        scope.launch {
            val guid = login.guid?.takeIf { it.isNotBlank() }
            if (guid != null) {
                val updated = PasswordRepository.update(app, guid, draft, profileId)
                if (updated.isFailure) {
                    PasswordRepository.addOrUpdate(app, draft, profileId)
                }
            } else {
                PasswordRepository.addOrUpdate(app, draft, profileId)
            }
        }
    }

    override fun onLoginUsed(login: Autocomplete.LoginEntry, usedFields: Int) {
        val app = appContext ?: return
        val guid = login.guid?.takeIf { it.isNotBlank() } ?: return
        val profileId = resolveProfileIdForForeground(app) ?: return
        scope.launch {
            PasswordRepository.touch(app, guid, profileId)
        }
    }

    override fun onCreditCardFetch(): GeckoResult<Array<Autocomplete.CreditCard>> {
        val app = appContext ?: return GeckoResult.fromValue(emptyArray())
        if (!org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInCards(app)) {
            return GeckoResult.fromValue(emptyArray())
        }
        val profileId = resolveProfileIdForForeground(app) ?: return GeckoResult.fromValue(emptyArray())
        val result = GeckoResult<Array<Autocomplete.CreditCard>>()
        scope.launch {
            val cards = runCatching {
                org.modafox.browser.autofill.AutofillRepository.listCreditCards(app, profileId)
            }.getOrDefault(emptyList())
            result.complete(cards.map { it.toGeckoCreditCard() }.toTypedArray())
        }
        return result
    }

    override fun onCreditCardSave(creditCard: Autocomplete.CreditCard) {
        val app = appContext ?: return
        if (!org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInCards(app)) return
        val profileId = resolveProfileIdForForeground(app) ?: return
        val draft = org.modafox.browser.autofill.AutofillRepository.draftFromGecko(creditCard)
        scope.launch {
            val guid = creditCard.guid?.takeIf { it.isNotBlank() }
            if (guid != null) {
                val updated = org.modafox.browser.autofill.AutofillRepository.updateCreditCard(app, guid, draft, profileId)
                if (updated.isFailure) {
                    org.modafox.browser.autofill.AutofillRepository.addOrUpdateCreditCard(app, draft, profileId)
                }
            } else {
                org.modafox.browser.autofill.AutofillRepository.addOrUpdateCreditCard(app, draft, profileId)
            }
        }
    }

    override fun onAddressFetch(): GeckoResult<Array<Autocomplete.Address>> {
        val app = appContext ?: return GeckoResult.fromValue(emptyArray())
        if (!org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInAddresses(app)) {
            return GeckoResult.fromValue(emptyArray())
        }
        val profileId = resolveProfileIdForForeground(app) ?: return GeckoResult.fromValue(emptyArray())
        val result = GeckoResult<Array<Autocomplete.Address>>()
        scope.launch {
            val addresses = runCatching {
                org.modafox.browser.autofill.AutofillRepository.listAddresses(app, profileId)
            }.getOrDefault(emptyList())
            result.complete(addresses.map { it.toGeckoAddress() }.toTypedArray())
        }
        return result
    }

    override fun onAddressSave(address: Autocomplete.Address) {
        val app = appContext ?: return
        if (!org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInAddresses(app)) return
        val profileId = resolveProfileIdForForeground(app) ?: return
        val draft = org.modafox.browser.autofill.AutofillRepository.draftFromGecko(address)
        if (!draft.hasContent()) return
        scope.launch {
            val guid = address.guid?.takeIf { it.isNotBlank() }
            if (guid != null) {
                val updated = org.modafox.browser.autofill.AutofillRepository.updateAddress(app, guid, draft, profileId)
                if (updated.isFailure) {
                    org.modafox.browser.autofill.AutofillRepository.addOrUpdateAddress(app, draft, profileId)
                }
            } else {
                org.modafox.browser.autofill.AutofillRepository.addOrUpdateAddress(app, draft, profileId)
            }
        }
    }
}
