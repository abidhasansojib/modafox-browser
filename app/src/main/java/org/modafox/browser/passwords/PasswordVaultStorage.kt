package org.modafox.browser.passwords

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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.modafox.browser.browser.home.MODAFOX_HOME_HOST
import org.modafox.browser.browser.home.isModaFoxHomeUrl
import org.modafox.browser.util.runQuietly
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class VaultKeyResult(
    val key: String,
    val regenerated: Boolean
)

internal object PasswordVaultStorage {

    private const val TAG = "ModaFoxPasswords"
    private const val PREFS_NAME = "modafox_passwords_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "modafox_passwords_master_key_v1"
    private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
    private const val GCM_IV_LEN_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val ENC_PREFIX = "v1:"
    private const val CANARY_TEXT = "modafox-logins-canary-v1"

    private sealed interface DecryptOutcome {
        data class Ok(val plaintext: String) : DecryptOutcome
        data object PermanentlyCorrupt : DecryptOutcome
        data object TransientError : DecryptOutcome
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyDbSecret(profileId: String) = "vault_key_$profileId"
    private fun keyDbCanary(profileId: String) = "vault_canary_$profileId"
    private fun keyNeverSave(profileId: String) = "never_save_$profileId"

    fun loginsDbFile(context: Context, profileId: String): File {
        val dir = File(context.applicationContext.filesDir, "passwords").apply { mkdirs() }
        val safeId = profileId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "logins_$safeId.sqlite")
    }

    fun deleteLoginsDbFiles(context: Context, profileId: String) {
        val base = loginsDbFile(context, profileId)
        listOf(base, File("${base.path}-wal"), File("${base.path}-shm")).forEach { file ->
            runQuietly { if (file.exists()) file.delete() }
        }
    }

    /**
     * Loads or creates the Keystore-wrapped database key for [profileId].
     *
     * Fails closed (returns null) on transient Android Keystore errors so an existing
     * encrypted vault is never wiped on a temporary IPC/Direct-Boot hiccup, and never
     * returns an ephemeral key that failed to persist to disk.
     */
    @Synchronized
    fun getOrCreateVaultKey(context: Context, profileId: String): VaultKeyResult? {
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
                            return VaultKeyResult(key = decrypted, regenerated = false)
                        }
                    }
                    Log.w(TAG, "Stored vault key failed canary validation; regenerating key for profile")
                }
                DecryptOutcome.TransientError -> {
                    Log.w(TAG, "Transient Android Keystore error while unlocking vault; refusing to regenerate key")
                    return null
                }
                DecryptOutcome.PermanentlyCorrupt -> {
                    Log.w(TAG, "Vault key permanently invalid or corrupted; regenerating key for profile")
                }
            }
        }

        val hadPriorVault = !encryptedKey.isNullOrBlank() || loginsDbFile(context, profileId).exists()
        val freshKey = runCatching { createKey() }.getOrNull() ?: return null
        val freshCanary = runCatching { createCanary(CANARY_TEXT, freshKey) }.getOrNull()
        val wrapped = encrypt(freshKey) ?: run {
            Log.e(TAG, "Failed to wrap new vault key with Android Keystore; failing closed")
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
            Log.e(TAG, "Failed to commit wrapped vault key to disk; failing closed")
            return null
        }
        return VaultKeyResult(key = freshKey, regenerated = hadPriorVault)
    }

    fun loadNeverSaveOrigins(context: Context, profileId: String): Set<String> =
        prefs(context).getStringSet(keyNeverSave(profileId), null)?.toSet().orEmpty()

    fun addNeverSaveOrigin(context: Context, profileId: String, rawOrigin: String): Boolean {
        val normalized = normalizeOrigin(rawOrigin) ?: return false
        val p = prefs(context)
        val updated = p.getStringSet(keyNeverSave(profileId), null)?.toMutableSet() ?: mutableSetOf()
        val added = updated.add(normalized)
        if (added) {
            p.edit().putStringSet(keyNeverSave(profileId), updated).apply()
        }
        return added
    }

    fun removeNeverSaveOrigin(context: Context, profileId: String, rawOrigin: String) {
        val normalized = normalizeOrigin(rawOrigin) ?: rawOrigin.trim().lowercase()
        val p = prefs(context)
        val existing = p.getStringSet(keyNeverSave(profileId), null)?.toMutableSet() ?: return
        if (existing.remove(normalized) || existing.remove(rawOrigin)) {
            p.edit().putStringSet(keyNeverSave(profileId), existing).apply()
        }
    }

    fun clearNeverSaveOrigins(context: Context, profileId: String) {
        prefs(context).edit().remove(keyNeverSave(profileId)).apply()
    }

    fun clearProfile(context: Context, profileId: String) {
        prefs(context).edit()
            .remove(keyDbSecret(profileId))
            .remove(keyDbCanary(profileId))
            .remove(keyNeverSave(profileId))
            .commit()
        deleteLoginsDbFiles(context, profileId)
    }

    fun normalizeOrigin(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val candidate = if ("://" in trimmed) trimmed else "https://$trimmed"
        val parsed = candidate.toHttpUrlOrNull() ?: return null
        val scheme = parsed.scheme.lowercase()
        if (scheme != "http" && scheme != "https") return null
        val host = parsed.host.lowercase()
        if (host.isEmpty() || host == MODAFOX_HOME_HOST || isModaFoxHomeUrl(candidate)) return null
        val isDefaultPort = (scheme == "https" && parsed.port == 443) || (scheme == "http" && parsed.port == 80)
        return if (isDefaultPort) "$scheme://$host" else "$scheme://$host:${parsed.port}"
    }

    fun displayHost(origin: String): String {
        val parsed = origin.toHttpUrlOrNull()
        return parsed?.host?.removePrefix("www.")?.ifBlank { origin } ?: origin
    }

    private fun getExistingKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(recreateIfInvalid: Boolean = false): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (!recreateIfInvalid) {
            (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return@runCatching it }
        } else {
            runQuietly { if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS) }
        }
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setKeySize(256)
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(spec)
        generator.generateKey()
    }.getOrNull()

    private fun encrypt(plaintext: String): String? {
        fun tryEncrypt(key: SecretKey): String {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ciphertext.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
            return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }
        return try {
            val key = getOrCreateKey() ?: return null
            tryEncrypt(key)
        } catch (_: KeyPermanentlyInvalidatedException) {
            runCatching {
                val fresh = getOrCreateKey(recreateIfInvalid = true) ?: return null
                tryEncrypt(fresh)
            }.getOrNull()
        } catch (_: Throwable) {
            null
        }
    }

    private fun decrypt(encoded: String): DecryptOutcome {
        if (!encoded.startsWith(ENC_PREFIX)) return DecryptOutcome.PermanentlyCorrupt
        val raw = runCatching { Base64.decode(encoded.removePrefix(ENC_PREFIX), Base64.NO_WRAP) }
            .getOrNull() ?: return DecryptOutcome.PermanentlyCorrupt
        if (raw.size < 2) return DecryptOutcome.PermanentlyCorrupt
        val ivLen = raw[0].toInt() and 0xFF
        if (ivLen != GCM_IV_LEN_BYTES || raw.size <= 1 + ivLen + (GCM_TAG_BITS / 8)) {
            return DecryptOutcome.PermanentlyCorrupt
        }
        val iv = raw.copyOfRange(1, 1 + ivLen)
        val ciphertext = raw.copyOfRange(1 + ivLen, raw.size)

        val key = try {
            getExistingKey() ?: return DecryptOutcome.PermanentlyCorrupt
        } catch (_: KeyPermanentlyInvalidatedException) {
            return DecryptOutcome.PermanentlyCorrupt
        } catch (_: Throwable) {
            return DecryptOutcome.TransientError
        }

        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            DecryptOutcome.Ok(String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8))
        } catch (_: KeyPermanentlyInvalidatedException) {
            DecryptOutcome.PermanentlyCorrupt
        } catch (_: AEADBadTagException) {
            DecryptOutcome.PermanentlyCorrupt
        } catch (_: BadPaddingException) {
            DecryptOutcome.PermanentlyCorrupt
        } catch (_: IllegalBlockSizeException) {
            DecryptOutcome.PermanentlyCorrupt
        } catch (_: Throwable) {
            DecryptOutcome.TransientError
        }
    }
}
