package org.modafox.browser.passwords

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import org.modafox.browser.browser.webview.ModaFoxAutofill

enum class PasswordAutofillMode(val key: String) {
    AUTO("auto"),
    BUILT_IN("built_in"),
    EXTERNAL("external"),
    BOTH("both"),
    OFF("off");

    companion object {
        fun fromKey(key: String?): PasswordAutofillMode? =
            entries.firstOrNull { it.key == key }
    }
}

object PasswordPrefs {

    const val PREF_AUTOFILL_MODE = "password_autofill_mode"
    const val PREF_SAVE_PASSWORDS = "password_save_enabled"
    const val PREF_AUTOFILL_PASSWORDS = "password_autofill_forms"
    const val PREF_REQUIRE_AUTH_TO_AUTOFILL = "password_require_auth_autofill"

    const val DEFAULT_SAVE_PASSWORDS = true
    const val DEFAULT_AUTOFILL_PASSWORDS = true
    const val DEFAULT_REQUIRE_AUTH_TO_AUTOFILL = false

    private fun prefs(context: Context): SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)

    fun mode(context: Context): PasswordAutofillMode {
        val p = prefs(context)
        PasswordAutofillMode.fromKey(p.getString(PREF_AUTOFILL_MODE, null))?.let { return it }
        val legacyAutofill = p.getBoolean(
            ModaFoxAutofill.PREF_AUTOFILL_ENABLED,
            ModaFoxAutofill.DEFAULT_AUTOFILL_ENABLED
        )
        return if (legacyAutofill) PasswordAutofillMode.AUTO else PasswordAutofillMode.OFF
    }

    fun setMode(context: Context, mode: PasswordAutofillMode) {
        val p = prefs(context)
        val externalAllowed = when (mode) {
            PasswordAutofillMode.EXTERNAL, PasswordAutofillMode.BOTH -> true
            PasswordAutofillMode.AUTO -> ModaFoxAutofill.hasService(context)
            PasswordAutofillMode.BUILT_IN, PasswordAutofillMode.OFF -> false
        }
        p.edit()
            .putString(PREF_AUTOFILL_MODE, mode.key)
            .putBoolean(ModaFoxAutofill.PREF_AUTOFILL_ENABLED, externalAllowed)
            .apply()
    }

    /**
     * Resolves what [PasswordAutofillMode.AUTO] currently routes to based on whether
     * Android has an active external Autofill / Credential Provider service.
     */
    fun effectiveBuiltInActive(context: Context): Boolean = when (mode(context)) {
        PasswordAutofillMode.BUILT_IN, PasswordAutofillMode.BOTH -> true
        PasswordAutofillMode.AUTO -> !ModaFoxAutofill.hasService(context)
        PasswordAutofillMode.EXTERNAL, PasswordAutofillMode.OFF -> false
    }

    fun effectiveExternalActive(context: Context): Boolean {
        if (!ModaFoxAutofill.isSupported(context)) return false
        return when (mode(context)) {
            PasswordAutofillMode.EXTERNAL, PasswordAutofillMode.BOTH -> true
            PasswordAutofillMode.AUTO -> ModaFoxAutofill.hasService(context)
            PasswordAutofillMode.BUILT_IN, PasswordAutofillMode.OFF -> false
        }
    }

    fun isSavePasswordsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(PREF_SAVE_PASSWORDS, DEFAULT_SAVE_PASSWORDS)

    fun setSavePasswordsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF_SAVE_PASSWORDS, enabled).apply()
    }

    fun isAutofillPasswordsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(PREF_AUTOFILL_PASSWORDS, DEFAULT_AUTOFILL_PASSWORDS)

    fun setAutofillPasswordsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF_AUTOFILL_PASSWORDS, enabled).apply()
    }

    fun isRequireAuthToAutofill(context: Context): Boolean =
        prefs(context).getBoolean(PREF_REQUIRE_AUTH_TO_AUTOFILL, DEFAULT_REQUIRE_AUTH_TO_AUTOFILL)

    fun setRequireAuthToAutofill(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF_REQUIRE_AUTH_TO_AUTOFILL, enabled).apply()
    }

    fun shouldGeckoRememberLogins(context: Context): Boolean =
        effectiveBuiltInActive(context) && isSavePasswordsEnabled(context)

    /**
     * Controls silent form auto-fill on page load (`signon.autofillForms`).
     * Disabled when BOTH external and built-in are enabled so ModaFox never races
     * Bitwarden/1Password on page load; the user can still tap a field to pick a login.
     */
    fun shouldGeckoAutoFillOnLoad(context: Context): Boolean =
        effectiveBuiltInActive(context) &&
            isAutofillPasswordsEnabled(context) &&
            !isRequireAuthToAutofill(context) &&
            mode(context) != PasswordAutofillMode.BOTH

    fun shouldServeBuiltInLogins(context: Context): Boolean =
        effectiveBuiltInActive(context) && isAutofillPasswordsEnabled(context)

    fun isPasswordPrefKey(key: String?): Boolean = key == PREF_AUTOFILL_MODE ||
        key == PREF_SAVE_PASSWORDS ||
        key == PREF_AUTOFILL_PASSWORDS ||
        key == PREF_REQUIRE_AUTH_TO_AUTOFILL ||
        key == ModaFoxAutofill.PREF_AUTOFILL_ENABLED
}
