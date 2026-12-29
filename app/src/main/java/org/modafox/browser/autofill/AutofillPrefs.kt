package org.modafox.browser.autofill

import android.content.Context
import androidx.preference.PreferenceManager
import org.modafox.browser.passwords.PasswordPrefs

object AutofillPrefs {

    const val PREF_SAVE_AUTOFILL_CARDS = "autofill_save_credit_cards"
    const val PREF_SAVE_AUTOFILL_ADDRESSES = "autofill_save_addresses"

    fun isSaveAutofillCardsEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .getBoolean(PREF_SAVE_AUTOFILL_CARDS, true)

    fun setSaveAutofillCardsEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(PREF_SAVE_AUTOFILL_CARDS, enabled)
            .apply()
    }

    fun isSaveAutofillAddressesEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .getBoolean(PREF_SAVE_AUTOFILL_ADDRESSES, true)

    fun setSaveAutofillAddressesEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(PREF_SAVE_AUTOFILL_ADDRESSES, enabled)
            .apply()
    }

    fun shouldEnableBuiltInCards(context: Context): Boolean =
        PasswordPrefs.effectiveBuiltInActive(context) && isSaveAutofillCardsEnabled(context)

    fun shouldEnableBuiltInAddresses(context: Context): Boolean =
        PasswordPrefs.effectiveBuiltInActive(context) && isSaveAutofillAddressesEnabled(context)
}
