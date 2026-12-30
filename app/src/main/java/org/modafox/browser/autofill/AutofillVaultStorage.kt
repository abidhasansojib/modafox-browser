package org.modafox.browser.autofill

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import mozilla.appservices.db_crypto.checkCanary
import mozilla.appservices.db_crypto.createCanary
import mozilla.appservices.db_crypto.createKey
import org.modafox.browser.util.runQuietly
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Calendar
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class AutofillKeyResult(
    val key: String,
    val regenerated: Boolean
)

object AutofillVaultStorage {

    private const val TAG = "ModaFoxAutofillVault"
    private const val PREFS_NAME = "modafox_autofill_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "modafox_autofill_master_key_v1"
    private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
    private const val GCM_IV_LEN_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val ENC_PREFIX = "v1:"
    private const val CANARY_TEXT = "modafox-autofill-canary-v1"

    private sealed interface DecryptOutcome {
        data class Ok(val plaintext: String) : DecryptOutcome
        data object PermanentlyCorrupt : DecryptOutcome
        data object TransientError : DecryptOutcome
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyDbSecret(profileId: String) = "autofill_key_$profileId"
    private fun keyDbCanary(profileId: String) = "autofill_canary_$profileId"

    fun autofillDbFile(context: Context, profileId: String): File {
        val dir = File(context.applicationContext.filesDir, "autofill").apply { mkdirs() }
        val safeId = profileId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "autofill_$safeId.sqlite")
    }

    fun deleteAutofillDbFiles(context: Context, profileId: String) {
        val base = autofillDbFile(context, profileId)
        listOf(base, File("${base.path}-wal"), File("${base.path}-shm")).forEach { file ->
            runQuietly { if (file.exists()) file.delete() }
        }
    }

    /**
     * Loads or creates the Keystore-wrapped database key for [profileId].
     * Fails closed (returns null) on transient Android Keystore errors so an existing
     * encrypted store is never wiped on a temporary Keystore IPC hiccup.
     */
    @Synchronized
    internal fun getOrCreateVaultKey(context: Context, profileId: String): AutofillKeyResult? {
        val p = prefs(context)
        val encryptedKey = p.getString(keyDbSecret(profileId), null)
        val storedCanary = p.getString(keyDbCanary(profileId), null)

        if (!encryptedKey.isNullOrBlank()) {
            when (val outcome = decrypt(encryptedKey)) {
                is DecryptOutcome.Ok -> {
                    val decrypted = outcome.plaintext
                    if (decrypted.isNotBlank()) {
                        val canaryValid = if (storedCanary.isNullOrBlank()) {
                            true
                        } else {
                            runCatching { checkCanary(storedCanary, CANARY_TEXT, decrypted) }.getOrDefault(false)
                        }
                        if (canaryValid) {
                            if (storedCanary.isNullOrBlank()) {
                                runCatching { createCanary(CANARY_TEXT, decrypted) }.getOrNull()?.let { c ->
                                    p.edit().putString(keyDbCanary(profileId), c).commit()
                                }
                            }
                            return AutofillKeyResult(key = decrypted, regenerated = false)
                        }
                    }
                    Log.w(TAG, "Stored autofill key failed canary validation; regenerating key for profile")
                }
                DecryptOutcome.TransientError -> {
                    Log.w(TAG, "Transient Android Keystore error while unlocking autofill store; failing closed")
                    return null
                }
                DecryptOutcome.PermanentlyCorrupt -> {
                    Log.w(TAG, "Autofill key permanently invalid or corrupted; regenerating key for profile")
                }
            }
        }

        val hadPriorVault = !encryptedKey.isNullOrBlank() || autofillDbFile(context, profileId).exists()
        val freshKey = runCatching { createKey() }.getOrNull() ?: return null
        val freshCanary = runCatching { createCanary(CANARY_TEXT, freshKey) }.getOrNull()
        val wrapped = encrypt(freshKey) ?: run {
            Log.e(TAG, "Failed to wrap new autofill key with Android Keystore; failing closed")
            return null
        }
        val persisted = p.edit()
            .putString(keyDbSecret(profileId), wrapped)
            .apply {
                if (freshCanary != null) putString(keyDbCanary(profileId), freshCanary)
                else remove(keyDbCanary(profileId))
            }
            .commit()
        if (!persisted) {
            Log.e(TAG, "Failed to commit wrapped autofill key to disk; failing closed")
            return null
        }
        return AutofillKeyResult(key = freshKey, regenerated = hadPriorVault)
    }

    fun wipeProfileMetadata(context: Context, profileId: String) {
        prefs(context).edit()
            .remove(keyDbSecret(profileId))
            .remove(keyDbCanary(profileId))
            .commit()
    }

    fun normalizeCardNumber(raw: String): String = raw.filter { it.isDigit() }

    fun isValidLuhn(raw: String): Boolean {
        val digits = normalizeCardNumber(raw)
        if (digits.length !in 12..19) return false
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    /**
     * Detects the Firefox/Mozilla canonical credit card network identifier (`ccType`) from digits.
     */
    fun detectCardType(raw: String): String {
        val d = normalizeCardNumber(raw)
        if (d.isEmpty()) return ""
        val first2 = d.take(2).toIntOrNull() ?: -1
        val first3 = d.take(3).toIntOrNull() ?: -1
        val first4 = d.take(4).toIntOrNull() ?: -1
        val first6 = d.take(6).toIntOrNull() ?: -1
        return when {
            d.startsWith("4") -> "visa"
            first2 in 51..55 || first4 in 2221..2720 -> "mastercard"
            first2 == 34 || first2 == 37 -> "amex"
            first4 == 6011 || first2 == 65 || first3 in 644..649 || first6 in 622126..622925 -> "discover"
            first4 in 3528..3589 -> "jcb"
            first2 == 36 || first2 == 38 || first2 == 39 || first3 in 300..305 -> "diners"
            d.startsWith("62") -> "unionpay"
            first4 in 2200..2204 -> "mir"
            else -> ""
        }
    }

    fun cardNetworkDisplayName(ccType: String): String = when (ccType.lowercase()) {
        "visa" -> "Visa"
        "mastercard" -> "Mastercard"
        "amex" -> "American Express"
        "discover" -> "Discover"
        "jcb" -> "JCB"
        "diners" -> "Diners Club"
        "unionpay" -> "UnionPay"
        "mir" -> "Mir"
        "cartebancaire" -> "Cartes Bancaires"
        else -> ""
    }

    fun formatCardNumberSpaced(raw: String): String {
        val d = normalizeCardNumber(raw)
        if (d.isEmpty()) return ""
        val type = detectCardType(d)
        if (type == "amex" && d.length <= 15) {
            return buildString {
                d.forEachIndexed { i, c ->
                    if (i == 4 || i == 10) append(' ')
                    append(c)
                }
            }
        }
        return d.chunked(4).joinToString(" ")
    }

    fun maskCardLast4(last4: String): String {
        val clean = last4.filter { it.isDigit() }.takeLast(4)
        return if (clean.isEmpty()) "••••" else "•••• $clean"
    }

    fun normalizeExpiryYear(rawYear: Long): Long = when {
        rawYear in 1..99 -> 2000L + rawYear
        else -> rawYear
    }

    fun isValidExpiry(month: Long, year: Long): Boolean {
        val normalizedYear = normalizeExpiryYear(year)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR).toLong()
        return month in 1..12 && normalizedYear in (currentYear - 1)..(currentYear + 50)
    }

    fun formatExpiry(month: Long, year: Long): String {
        if (month !in 1..12 || year <= 0L) return ""
        val normalizedYear = normalizeExpiryYear(year)
        val m = month.toString().padStart(2, '0')
        val y = (normalizedYear % 100L).toString().padStart(2, '0')
        return "$m/$y"
    }

    private fun getExistingMasterKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateMasterKey(recreateIfInvalid: Boolean = false): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (recreateIfInvalid && ks.containsAlias(KEY_ALIAS)) {
                runCatching { ks.deleteEntry(KEY_ALIAS) }
            }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
            gen.init(spec)
            gen.generateKey()
        } catch (t: Throwable) {
            Log.w(TAG, "Keystore autofill master key unavailable", t)
            null
        }
    }

    private fun encrypt(plaintext: String): String? {
        fun tryEncrypt(key: SecretKey): String {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }
        return try {
            val key = getOrCreateMasterKey() ?: return null
            tryEncrypt(key)
        } catch (_: KeyPermanentlyInvalidatedException) {
            runCatching {
                val fresh = getOrCreateMasterKey(recreateIfInvalid = true) ?: return null
                tryEncrypt(fresh)
            }.onFailure { t -> Log.w(TAG, "Autofill key re-encryption failed", t) }.getOrNull()
        } catch (t: Throwable) {
            Log.w(TAG, "Autofill key encryption failed", t)
            null
        }
    }

    private fun decrypt(encoded: String): DecryptOutcome {
        if (!encoded.startsWith(ENC_PREFIX)) return DecryptOutcome.PermanentlyCorrupt
        val combined = try {
            Base64.decode(encoded.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            return DecryptOutcome.PermanentlyCorrupt
        }
        if (combined.size <= GCM_IV_LEN_BYTES) return DecryptOutcome.PermanentlyCorrupt
        val key = try {
            getExistingMasterKey() ?: return DecryptOutcome.PermanentlyCorrupt
        } catch (e: KeyPermanentlyInvalidatedException) {
            Log.w(TAG, "Keystore autofill master key permanently invalidated", e)
            return DecryptOutcome.PermanentlyCorrupt
        } catch (t: Throwable) {
            Log.w(TAG, "Transient error loading autofill master key", t)
            return DecryptOutcome.TransientError
        }
        return try {
            val iv = combined.copyOfRange(0, GCM_IV_LEN_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_LEN_BYTES, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            DecryptOutcome.Ok(String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8))
        } catch (e: KeyPermanentlyInvalidatedException) {
            Log.w(TAG, "Keystore autofill master key permanently invalidated", e)
            DecryptOutcome.PermanentlyCorrupt
        } catch (e: AEADBadTagException) {
            Log.w(TAG, "Autofill key ciphertext authentication failed", e)
            DecryptOutcome.PermanentlyCorrupt
        } catch (e: BadPaddingException) {
            Log.w(TAG, "Autofill key ciphertext padding invalid", e)
            DecryptOutcome.PermanentlyCorrupt
        } catch (e: IllegalBlockSizeException) {
            Log.w(TAG, "Autofill key ciphertext block size invalid", e)
            DecryptOutcome.PermanentlyCorrupt
        } catch (t: Throwable) {
            Log.w(TAG, "Transient error decrypting autofill key", t)
            DecryptOutcome.TransientError
        }
    }
}
