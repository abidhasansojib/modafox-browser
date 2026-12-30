package org.modafox.browser.autofill

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import mozilla.appservices.autofill.Address
import mozilla.appservices.autofill.CreditCard
import mozilla.appservices.autofill.Store
import mozilla.appservices.autofill.UpdatableAddressFields
import mozilla.appservices.autofill.UpdatableCreditCardFields
import mozilla.appservices.autofill.createAutofillStoreWithStaticKeyManager
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.profiles.ProfileRepository
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.sync.SyncViaductClient
import org.modafox.browser.util.runQuietly
import org.mozilla.geckoview.Autocomplete
import java.util.LinkedHashMap

@Immutable
data class SavedCreditCard(
    val guid: String,
    val billingName: String,
    val cardNumber: String,
    val last4: String,
    val expMonth: Long,
    val expYear: Long,
    val cardType: String,
    val timeCreated: Long,
    val timeLastUsed: Long,
    val timeLastModified: Long,
    val timesUsed: Long
) {
    val networkLabel: String
        get() = AutofillVaultStorage.cardNetworkDisplayName(
            cardType.ifBlank { AutofillVaultStorage.detectCardType(cardNumber) }
        )

    val maskedNumber: String
        get() = AutofillVaultStorage.maskCardLast4(last4.ifBlank { cardNumber.takeLast(4) })

    val formattedExpiry: String
        get() = AutofillVaultStorage.formatExpiry(expMonth, expYear)

    fun toGeckoCreditCard(): Autocomplete.CreditCard =
        Autocomplete.CreditCard.Builder()
            .guid(guid)
            .name(billingName)
            .number(cardNumber)
            .expirationMonth(expMonth.takeIf { it in 1..12 }?.toString().orEmpty())
            .expirationYear(expYear.takeIf { it > 0L }?.let { AutofillVaultStorage.normalizeExpiryYear(it).toString() }.orEmpty())
            .securityCode("")
            .build()
}

data class CreditCardDraft(
    val billingName: String,
    val cardNumber: String,
    val expMonth: Long,
    val expYear: Long,
    val cardType: String = ""
)

@Immutable
data class SavedAddress(
    val guid: String,
    val name: String,
    val organization: String,
    val streetAddress: String,
    val addressLevel3: String,
    val addressLevel2: String,
    val addressLevel1: String,
    val postalCode: String,
    val country: String,
    val tel: String,
    val email: String,
    val timeCreated: Long,
    val timeLastUsed: Long,
    val timeLastModified: Long,
    val timesUsed: Long
) {
    val displayTitle: String
        get() = name.ifBlank { streetAddress.lines().firstOrNull().orEmpty() }.ifBlank { email }.ifBlank { tel }

    val displaySummary: String
        get() = listOf(
            streetAddress.replace("\n", ", ").trim(),
            addressLevel2.trim(),
            addressLevel1.trim(),
            postalCode.trim(),
            country.trim()
        ).filter { it.isNotBlank() }.joinToString(", ")

    val formattedForCopy: String
        get() = buildList {
            if (name.isNotBlank()) add(name.trim())
            if (organization.isNotBlank()) add(organization.trim())
            if (streetAddress.isNotBlank()) add(streetAddress.trim())
            val locality = listOf(addressLevel2.trim(), addressLevel1.trim(), postalCode.trim())
                .filter { it.isNotBlank() }
                .joinToString(", ")
            if (locality.isNotBlank()) add(locality)
            if (country.isNotBlank()) add(country.trim())
            if (tel.isNotBlank()) add(tel.trim())
            if (email.isNotBlank()) add(email.trim())
        }.joinToString("\n")

    fun toGeckoAddress(): Autocomplete.Address {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val given = parts.firstOrNull().orEmpty()
        val family = if (parts.size >= 2) parts.last() else ""
        val additional = if (parts.size > 2) parts.subList(1, parts.lastIndex).joinToString(" ") else ""
        return Autocomplete.Address.Builder()
            .guid(guid)
            .name(name)
            .givenName(given)
            .additionalName(additional)
            .familyName(family)
            .organization(organization)
            .streetAddress(streetAddress)
            .addressLevel1(addressLevel1)
            .addressLevel2(addressLevel2)
            .addressLevel3(addressLevel3)
            .postalCode(postalCode)
            .country(country)
            .tel(tel)
            .email(email)
            .build()
    }
}

data class AddressDraft(
    val name: String,
    val organization: String = "",
    val streetAddress: String = "",
    val addressLevel3: String = "",
    val addressLevel2: String = "",
    val addressLevel1: String = "",
    val postalCode: String = "",
    val country: String = "",
    val tel: String = "",
    val email: String = ""
) {
    fun hasContent(): Boolean = listOf(
        name, organization, streetAddress, addressLevel3, addressLevel2,
        addressLevel1, postalCode, country, tel, email
    ).any { it.isNotBlank() }
}

object AutofillRepository {

    private const val TAG = "ModaFoxAutofillRepo"
    private const val MAX_OPEN_STORES = 3

    private val storeLock = Any()
    private val stores = object : LinkedHashMap<String, Store>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Store>?): Boolean {
            if (size <= MAX_OPEN_STORES || eldest == null) return false
            if ((pinnedSyncCounts[eldest.key] ?: 0) > 0) return false
            runQuietly { eldest.value.close() }
            return true
        }
    }
    private val pinnedSyncCounts = HashMap<String, Int>()
    private val pendingWipeApps = HashMap<String, Context>()

    private val _cardsRevision = MutableStateFlow(0L)
    val cardsRevision: StateFlow<Long> = _cardsRevision.asStateFlow()

    private val _addressesRevision = MutableStateFlow(0L)
    val addressesRevision: StateFlow<Long> = _addressesRevision.asStateFlow()

    private fun bumpCardsRevision() {
        _cardsRevision.value = _cardsRevision.value + 1L
    }

    private fun bumpAddressesRevision() {
        _addressesRevision.value = _addressesRevision.value + 1L
    }

    fun isTemporaryProfile(context: Context, profileId: String = ActiveProfile.id(context)): Boolean =
        ProfileRepository.get(context, profileId)?.temporary == true

    private fun openStoreLocked(context: Context, profileId: String): Store? {
        if (isTemporaryProfile(context, profileId)) return null
        stores[profileId]?.let { return it }
        SyncViaductClient.ensureInitialized()
        val app = context.applicationContext
        val keyResult = AutofillVaultStorage.getOrCreateVaultKey(app, profileId) ?: return null
        val dbPath = AutofillVaultStorage.autofillDbFile(app, profileId).absolutePath
        val store = runCatching {
            createAutofillStoreWithStaticKeyManager(dbPath, keyResult.key)
        }.getOrElse { err ->
            Log.e(TAG, "Failed to open autofill store for $profileId", err)
            return null
        }
        if (keyResult.regenerated) {
            runQuietly { store.scrubUndecryptableCreditCardDataForRemoteReplacement() }
        }
        stores[profileId] = store
        return store
    }

    private fun <T> withStore(context: Context, profileId: String, block: (Store) -> T): T? {
        synchronized(storeLock) {
            val store = openStoreLocked(context, profileId) ?: return null
            return runCatching { block(store) }.onFailure { err ->
                Log.w(TAG, "Autofill store operation failed for $profileId", err)
            }.getOrNull()
        }
    }

    /**
     * Opens, pins, and registers the profile's autofill [Store] with Mozilla's SyncManager
     * for both `"creditcards"` and `"addresses"`. Must be paired with [endSync].
     */
    fun beginSync(context: Context, profileId: String): Boolean {
        if (isTemporaryProfile(context, profileId)) return false
        synchronized(storeLock) {
            val store = openStoreLocked(context, profileId) ?: return false
            val registered = runCatching {
                store.registerWithSyncManager()
                true
            }.onFailure { err ->
                Log.w(TAG, "Failed to register autofill store with SyncManager", err)
            }.getOrDefault(false)
            if (registered) {
                pinnedSyncCounts[profileId] = (pinnedSyncCounts[profileId] ?: 0) + 1
            }
            return registered
        }
    }

    fun endSync(profileId: String) {
        var wiped = false
        synchronized(storeLock) {
            val next = (pinnedSyncCounts[profileId] ?: 0) - 1
            if (next <= 0) {
                pinnedSyncCounts.remove(profileId)
                pendingWipeApps.remove(profileId)?.let { app ->
                    stores.remove(profileId)?.let { store -> runQuietly { store.close() } }
                    AutofillVaultStorage.deleteAutofillDbFiles(app, profileId)
                    AutofillVaultStorage.wipeProfileMetadata(app, profileId)
                    wiped = true
                }
            } else {
                pinnedSyncCounts[profileId] = next
            }
        }
        if (wiped) {
            bumpCardsRevision()
            bumpAddressesRevision()
        }
    }

    fun notifySynced(syncedCards: Boolean, syncedAddresses: Boolean) {
        if (syncedCards) bumpCardsRevision()
        if (syncedAddresses) bumpAddressesRevision()
    }

    // ── Credit Cards ───────────────────────────────────────────────────────────────────────────

    suspend fun countCreditCards(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): Int = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.countAllCreditCards().toInt()
        } ?: 0
    }

    suspend fun listCreditCards(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): List<SavedCreditCard> = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.getAllCreditCards().map { it.toSavedCreditCard() }
        }.orEmpty()
    }

    suspend fun getCreditCard(
        context: Context,
        guid: String,
        profileId: String = ActiveProfile.id(context)
    ): SavedCreditCard? = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.getCreditCard(guid).toSavedCreditCard()
        }
    }

    suspend fun addCreditCard(
        context: Context,
        draft: CreditCardDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedCreditCard> = withContext(Dispatchers.IO) {
        val fields = draft.toUpdatable()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid credit card"))
        val saved = withStore(context, profileId) { store ->
            store.addCreditCard(fields).toSavedCreditCard()
        } ?: return@withContext Result.failure(IllegalStateException("Credit card vault unavailable"))
        bumpCardsRevision()
        SyncAccountManager.scheduleDebouncedSync(context, "creditcards")
        Result.success(saved)
    }

    suspend fun updateCreditCard(
        context: Context,
        guid: String,
        draft: CreditCardDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedCreditCard> = withContext(Dispatchers.IO) {
        val fields = draft.toUpdatable()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid credit card"))
        val updated = withStore(context, profileId) { store ->
            store.updateCreditCard(guid, fields)
            store.getCreditCard(guid).toSavedCreditCard()
        } ?: return@withContext Result.failure(IllegalStateException("Unable to update credit card"))
        bumpCardsRevision()
        SyncAccountManager.scheduleDebouncedSync(context, "creditcards")
        Result.success(updated)
    }

    suspend fun addOrUpdateCreditCard(
        context: Context,
        draft: CreditCardDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedCreditCard> = withContext(Dispatchers.IO) {
        val normalizedNumber = AutofillVaultStorage.normalizeCardNumber(draft.cardNumber)
        if (normalizedNumber.length < 12) {
            return@withContext Result.failure(IllegalArgumentException("Invalid card number"))
        }
        if (!AutofillVaultStorage.isValidExpiry(draft.expMonth, draft.expYear)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid expiry date"))
        }
        val fields = draft.toUpdatable()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid credit card fields"))
        val saved = withStore(context, profileId) { store ->
            val existing = store.getAllCreditCards().firstOrNull {
                AutofillVaultStorage.normalizeCardNumber(it.ccNumber) == normalizedNumber
            }
            if (existing != null) {
                store.updateCreditCard(existing.guid, fields)
                store.getCreditCard(existing.guid).toSavedCreditCard()
            } else {
                store.addCreditCard(fields).toSavedCreditCard()
            }
        } ?: return@withContext Result.failure(IllegalStateException("Credit card store unavailable"))
        bumpCardsRevision()
        SyncAccountManager.scheduleDebouncedSync(context, "creditcards")
        Result.success(saved)
    }

    suspend fun deleteCreditCard(
        context: Context,
        guid: String,
        profileId: String = ActiveProfile.id(context)
    ): Boolean = withContext(Dispatchers.IO) {
        val deleted = withStore(context, profileId) { store ->
            store.deleteCreditCard(guid)
        } ?: false
        if (deleted) {
            bumpCardsRevision()
            SyncAccountManager.scheduleDebouncedSync(context, "creditcards")
        }
        deleted
    }

    suspend fun touchCreditCard(
        context: Context,
        guid: String,
        profileId: String = ActiveProfile.id(context)
    ) = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.touchCreditCard(guid)
        }
    }

    // ── Addresses ──────────────────────────────────────────────────────────────────────────────

    suspend fun countAddresses(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): Int = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.countAllAddresses().toInt()
        } ?: 0
    }

    suspend fun listAddresses(
        context: Context,
        profileId: String = ActiveProfile.id(context)
    ): List<SavedAddress> = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.getAllAddresses().map { it.toSavedAddress() }
        }.orEmpty()
    }

    suspend fun addAddress(
        context: Context,
        draft: AddressDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedAddress> = withContext(Dispatchers.IO) {
        if (!draft.hasContent()) {
            return@withContext Result.failure(IllegalArgumentException("Address is empty"))
        }
        val saved = withStore(context, profileId) { store ->
            store.addAddress(draft.toUpdatable()).toSavedAddress()
        } ?: return@withContext Result.failure(IllegalStateException("Address store unavailable"))
        bumpAddressesRevision()
        SyncAccountManager.scheduleDebouncedSync(context, "addresses")
        Result.success(saved)
    }

    suspend fun updateAddress(
        context: Context,
        guid: String,
        draft: AddressDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedAddress> = withContext(Dispatchers.IO) {
        if (!draft.hasContent()) {
            return@withContext Result.failure(IllegalArgumentException("Address is empty"))
        }
        val updated = withStore(context, profileId) { store ->
            store.updateAddress(guid, draft.toUpdatable())
            store.getAddress(guid).toSavedAddress()
        } ?: return@withContext Result.failure(IllegalStateException("Unable to update address"))
        bumpAddressesRevision()
        SyncAccountManager.scheduleDebouncedSync(context, "addresses")
        Result.success(updated)
    }

    suspend fun addOrUpdateAddress(
        context: Context,
        draft: AddressDraft,
        profileId: String = ActiveProfile.id(context)
    ): Result<SavedAddress> = withContext(Dispatchers.IO) {
        if (!draft.hasContent()) {
            return@withContext Result.failure(IllegalArgumentException("Address is empty"))
        }
        val normStreet = draft.streetAddress.trim().lowercase()
        val normPostal = draft.postalCode.trim().lowercase()
        val fields = draft.toUpdatable()
        val saved = withStore(context, profileId) { store ->
            val existing = if (normStreet.isNotBlank()) {
                store.getAllAddresses().firstOrNull {
                    it.streetAddress.trim().lowercase() == normStreet &&
                        (normPostal.isBlank() || it.postalCode.trim().lowercase() == normPostal)
                }
            } else {
                null
            }
            if (existing != null) {
                store.updateAddress(existing.guid, fields)
                store.getAddress(existing.guid).toSavedAddress()
            } else {
                store.addAddress(fields).toSavedAddress()
            }
        } ?: return@withContext Result.failure(IllegalStateException("Address store unavailable"))
        bumpAddressesRevision()
        SyncAccountManager.scheduleDebouncedSync(context, "addresses")
        Result.success(saved)
    }

    suspend fun deleteAddress(
        context: Context,
        guid: String,
        profileId: String = ActiveProfile.id(context)
    ): Boolean = withContext(Dispatchers.IO) {
        val deleted = withStore(context, profileId) { store ->
            store.deleteAddress(guid)
        } ?: false
        if (deleted) {
            bumpAddressesRevision()
            SyncAccountManager.scheduleDebouncedSync(context, "addresses")
        }
        deleted
    }

    suspend fun touchAddress(
        context: Context,
        guid: String,
        profileId: String = ActiveProfile.id(context)
    ) = withContext(Dispatchers.IO) {
        withStore(context, profileId) { store ->
            store.touchAddress(guid)
        }
    }

    fun wipeProfile(context: Context, profileId: String) {
        val app = context.applicationContext
        var wiped = false
        synchronized(storeLock) {
            if ((pinnedSyncCounts[profileId] ?: 0) > 0) {
                pendingWipeApps[profileId] = app
            } else {
                pendingWipeApps.remove(profileId)
                stores.remove(profileId)?.let { store -> runQuietly { store.close() } }
                AutofillVaultStorage.deleteAutofillDbFiles(app, profileId)
                AutofillVaultStorage.wipeProfileMetadata(app, profileId)
                wiped = true
            }
        }
        if (wiped) {
            bumpCardsRevision()
            bumpAddressesRevision()
        }
    }

    fun trimMemory() {
        synchronized(storeLock) {
            val iter = stores.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                if ((pinnedSyncCounts[entry.key] ?: 0) > 0) continue
                runQuietly { entry.value.close() }
                iter.remove()
            }
        }
    }

    private fun CreditCard.toSavedCreditCard(): SavedCreditCard = SavedCreditCard(
        guid = guid,
        billingName = ccName,
        cardNumber = ccNumber,
        last4 = ccNumberLast4,
        expMonth = ccExpMonth,
        expYear = ccExpYear,
        cardType = ccType,
        timeCreated = timeCreated,
        timeLastUsed = timeLastUsed ?: 0L,
        timeLastModified = timeLastModified,
        timesUsed = timesUsed
    )

    private fun CreditCardDraft.toUpdatable(): UpdatableCreditCardFields? {
        val digits = AutofillVaultStorage.normalizeCardNumber(cardNumber)
        if (digits.length !in 12..19) return null
        val normalizedYear = AutofillVaultStorage.normalizeExpiryYear(expYear)
        if (!AutofillVaultStorage.isValidExpiry(expMonth, normalizedYear)) return null
        val detectedType = cardType.ifBlank { AutofillVaultStorage.detectCardType(digits) }
        return UpdatableCreditCardFields(
            ccName = billingName.trim(),
            ccNumber = digits,
            ccCvv = "",
            ccExpMonth = expMonth,
            ccExpYear = normalizedYear,
            ccType = detectedType
        )
    }

    private fun Address.toSavedAddress(): SavedAddress = SavedAddress(
        guid = guid,
        name = name,
        organization = organization,
        streetAddress = streetAddress,
        addressLevel3 = addressLevel3,
        addressLevel2 = addressLevel2,
        addressLevel1 = addressLevel1,
        postalCode = postalCode,
        country = country,
        tel = tel,
        email = email,
        timeCreated = timeCreated,
        timeLastUsed = timeLastUsed ?: 0L,
        timeLastModified = timeLastModified,
        timesUsed = timesUsed
    )

    private fun AddressDraft.toUpdatable(): UpdatableAddressFields = UpdatableAddressFields(
        name = name.trim(),
        organization = organization.trim(),
        streetAddress = streetAddress.trim(),
        addressLevel3 = addressLevel3.trim(),
        addressLevel2 = addressLevel2.trim(),
        addressLevel1 = addressLevel1.trim(),
        postalCode = postalCode.trim(),
        country = country.trim(),
        tel = tel.trim(),
        email = email.trim()
    )

    fun draftFromGecko(card: Autocomplete.CreditCard): CreditCardDraft = CreditCardDraft(
        billingName = card.name.orEmpty().trim(),
        cardNumber = AutofillVaultStorage.normalizeCardNumber(card.number.orEmpty()),
        expMonth = card.expirationMonth.orEmpty().trim().toLongOrNull() ?: 0L,
        expYear = card.expirationYear.orEmpty().trim().toLongOrNull()?.let {
            AutofillVaultStorage.normalizeExpiryYear(it)
        } ?: 0L,
        cardType = AutofillVaultStorage.detectCardType(card.number.orEmpty())
    )

    fun draftFromGecko(address: Autocomplete.Address): AddressDraft {
        val fullName = address.name.orEmpty().trim().ifBlank {
            listOf(address.givenName, address.additionalName, address.familyName)
                .mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
                .joinToString(" ")
        }
        return AddressDraft(
            name = fullName,
            organization = address.organization.orEmpty().trim(),
            streetAddress = address.streetAddress.orEmpty().trim(),
            addressLevel3 = address.addressLevel3.orEmpty().trim(),
            addressLevel2 = address.addressLevel2.orEmpty().trim(),
            addressLevel1 = address.addressLevel1.orEmpty().trim(),
            postalCode = address.postalCode.orEmpty().trim(),
            country = address.country.orEmpty().trim(),
            tel = address.tel.orEmpty().trim(),
            email = address.email.orEmpty().trim()
        )
    }
}
