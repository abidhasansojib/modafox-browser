package org.modafox.browser.sync

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import mozilla.appservices.sync15.DeviceType
import org.json.JSONArray
import org.json.JSONObject
import org.modafox.browser.util.runQuietly
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object SyncStorage {

    private const val PREFS_NAME = "modafox_sync_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "modafox_sync_state_key_v1"
    private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val ENC_PREFIX = "v1:"
    private const val MAX_PENDING_HISTORY_DELETES = 2000

    private val summaryCache = ConcurrentHashMap<String, SyncProfileSummary>()
    private val syncPrefsCache = ConcurrentHashMap<String, SyncPreferences>()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyState(profileId: String) = "fxa_state_$profileId"
    private fun keyMeta(profileId: String) = "fxa_meta_$profileId"
    private fun keyServer(profileId: String) = "fxa_server_$profileId"
    private fun keyDeviceName(profileId: String) = "fxa_device_name_$profileId"
    private fun keySyncPrefs(profileId: String) = "fxa_sync_prefs_$profileId"
    private fun keySyncManagerState(profileId: String) = "fxa_sm_state_$profileId"
    private fun keyLastSyncAt(profileId: String) = "fxa_last_sync_$profileId"
    private fun keyLastHistoryPush(profileId: String) = "fxa_hist_push_$profileId"
    private fun keyDeletedHistoryUrls(profileId: String) = "fxa_hist_del_$profileId"
    private fun keyCachedRemoteTabs(profileId: String) = "fxa_remote_tabs_$profileId"

    fun defaultDeviceName(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return if (model.isNotEmpty()) "ModaFox on $model" else "ModaFox"
    }

    fun getDeviceName(context: Context, profileId: String): String =
        prefs(context).getString(keyDeviceName(profileId), null)?.takeIf { it.isNotBlank() }
            ?: defaultDeviceName()

    fun setDeviceName(context: Context, profileId: String, name: String) {
        prefs(context).edit().putString(keyDeviceName(profileId), name.trim()).apply()
    }

    fun placesDbFile(context: Context, profileId: String): File {
        val dir = File(context.applicationContext.filesDir, "sync").apply { mkdirs() }
        val safeId = profileId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "places_$safeId.sqlite")
    }

    fun deletePlacesDbFiles(context: Context, profileId: String) {
        val base = placesDbFile(context, profileId)
        listOf(base, File("${base.path}-wal"), File("${base.path}-shm")).forEach { file ->
            runQuietly { if (file.exists()) file.delete() }
        }
    }

    fun tabsDbFile(context: Context, profileId: String): File {
        val dir = File(context.applicationContext.filesDir, "sync").apply { mkdirs() }
        val safeId = profileId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "tabs_$safeId.sqlite")
    }

    fun deleteTabsDbFiles(context: Context, profileId: String) {
        val base = tabsDbFile(context, profileId)
        listOf(base, File("${base.path}-wal"), File("${base.path}-shm")).forEach { file ->
            runQuietly { if (file.exists()) file.delete() }
        }
    }

    fun avatarCacheFile(context: Context, url: String): File {
        val dir = File(context.applicationContext.cacheDir, "sync_avatars").apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$digest.img")
    }

    fun saveCachedRemoteTabs(context: Context, profileId: String, devices: List<SyncedDeviceTabs>) {
        val arr = JSONArray()
        for (device in devices) {
            val tabsArr = JSONArray()
            for (tab in device.tabs) {
                tabsArr.put(
                    JSONObject()
                        .put("title", tab.title)
                        .put("url", tab.url)
                        .put("iconUrl", tab.iconUrl ?: JSONObject.NULL)
                        .put("lastUsedMs", tab.lastUsedMs)
                )
            }
            arr.put(
                JSONObject()
                    .put("clientId", device.clientId)
                    .put("clientName", device.clientName)
                    .put("deviceType", device.deviceType.name)
                    .put("lastModifiedMs", device.lastModifiedMs)
                    .put("tabs", tabsArr)
            )
        }
        prefs(context).edit().putString(keyCachedRemoteTabs(profileId), arr.toString()).apply()
    }

    fun loadCachedRemoteTabs(context: Context, profileId: String): List<SyncedDeviceTabs> {
        val raw = prefs(context).getString(keyCachedRemoteTabs(profileId), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tabsArr = obj.optJSONArray("tabs") ?: JSONArray()
                    val tabs = buildList(tabsArr.length()) {
                        for (j in 0 until tabsArr.length()) {
                            val t = tabsArr.optJSONObject(j) ?: continue
                            val url = t.optString("url", "")
                            if (!isSyncableWebUrl(url)) continue
                            add(
                                SyncedTabItem(
                                    title = t.optString("title", url).ifBlank { url },
                                    url = url,
                                    iconUrl = t.optString("iconUrl", "").takeIf { it.isNotBlank() && it != "null" },
                                    lastUsedMs = t.optLong("lastUsedMs", 0L)
                                )
                            )
                        }
                    }
                    if (tabs.isEmpty()) continue
                    val typeName = obj.optString("deviceType", DeviceType.UNKNOWN.name)
                    val deviceType = DeviceType.entries.firstOrNull { it.name == typeName } ?: DeviceType.UNKNOWN
                    add(
                        SyncedDeviceTabs(
                            clientId = obj.optString("clientId", ""),
                            clientName = obj.optString("clientName", ""),
                            deviceType = deviceType,
                            lastModifiedMs = obj.optLong("lastModifiedMs", 0L),
                            tabs = tabs
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadFxaJson(context: Context, profileId: String): String? {
        val stored = prefs(context).getString(keyState(profileId), null) ?: return null
        if (stored.isBlank()) return null
        return decrypt(stored)
    }

    fun saveFxaJson(context: Context, profileId: String, json: String) {
        val encoded = encrypt(json) ?: return
        prefs(context).edit().putString(keyState(profileId), encoded).apply()
        summaryCache.remove(profileId)
    }

    fun clearFxaJson(context: Context, profileId: String) {
        prefs(context).edit()
            .remove(keyState(profileId))
            .remove(keyMeta(profileId))
            .remove(keySyncManagerState(profileId))
            .remove(keyLastSyncAt(profileId))
            .remove(keyLastHistoryPush(profileId))
            .remove(keyDeletedHistoryUrls(profileId))
            .remove(keyCachedRemoteTabs(profileId))
            .apply()
        summaryCache.remove(profileId)
    }

    fun loadSyncManagerState(context: Context, profileId: String): String? {
        val stored = prefs(context).getString(keySyncManagerState(profileId), null) ?: return null
        if (stored.isBlank()) return null
        return decrypt(stored)
    }

    fun saveSyncManagerState(context: Context, profileId: String, state: String?) {
        val editor = prefs(context).edit()
        if (state.isNullOrBlank()) {
            editor.remove(keySyncManagerState(profileId))
        } else {
            val encoded = encrypt(state) ?: return
            editor.putString(keySyncManagerState(profileId), encoded)
        }
        editor.apply()
    }

    fun loadSyncPreferences(context: Context, profileId: String): SyncPreferences {
        syncPrefsCache[profileId]?.let { return it }
        val raw = prefs(context).getString(keySyncPrefs(profileId), null)
        val parsed = if (raw == null) {
            SyncPreferences()
        } else {
            runCatching {
                val obj = JSONObject(raw)
                SyncPreferences(
                    bookmarksEnabled = obj.optBoolean("bookmarks", true),
                    historyEnabled = obj.optBoolean("history", true),
                    tabsEnabled = obj.optBoolean("tabs", true),
                    passwordsEnabled = obj.optBoolean("passwords", true),
                    creditCardsEnabled = obj.optBoolean("creditcards", true),
                    addressesEnabled = obj.optBoolean("addresses", true),
                    sendTabEnabled = obj.optBoolean("sendTab", true),
                    frequency = SyncFrequency.fromName(obj.optString("frequency", SyncFrequency.HOURS_1.name)),
                    wifiOnly = obj.optBoolean("wifiOnly", false)
                )
            }.getOrDefault(SyncPreferences())
        }
        syncPrefsCache[profileId] = parsed
        return parsed
    }

    fun saveSyncPreferences(context: Context, profileId: String, syncPrefs: SyncPreferences) {
        syncPrefsCache[profileId] = syncPrefs
        val obj = JSONObject()
            .put("bookmarks", syncPrefs.bookmarksEnabled)
            .put("history", syncPrefs.historyEnabled)
            .put("tabs", syncPrefs.tabsEnabled)
            .put("passwords", syncPrefs.passwordsEnabled)
            .put("creditcards", syncPrefs.creditCardsEnabled)
            .put("addresses", syncPrefs.addressesEnabled)
            .put("sendTab", syncPrefs.sendTabEnabled)
            .put("frequency", syncPrefs.frequency.name)
            .put("wifiOnly", syncPrefs.wifiOnly)
        prefs(context).edit().putString(keySyncPrefs(profileId), obj.toString()).apply()
    }

    fun getLastSyncedAt(context: Context, profileId: String): Long =
        prefs(context).getLong(keyLastSyncAt(profileId), 0L)

    fun setLastSyncedAt(context: Context, profileId: String, timestampMs: Long) {
        prefs(context).edit().putLong(keyLastSyncAt(profileId), timestampMs).apply()
        summaryCache.computeIfPresent(profileId) { _, prev -> prev.copy(lastSyncedAtMs = timestampMs) }
    }

    fun getLastHistoryPushAt(context: Context, profileId: String): Long =
        prefs(context).getLong(keyLastHistoryPush(profileId), 0L)

    fun setLastHistoryPushAt(context: Context, profileId: String, timestampMs: Long) {
        prefs(context).edit().putLong(keyLastHistoryPush(profileId), timestampMs).apply()
    }

    fun recordDeletedHistoryUrl(context: Context, profileId: String, url: String) {
        recordDeletedHistoryUrls(context, profileId, listOf(url))
    }

    fun recordDeletedHistoryUrls(context: Context, profileId: String, urls: Collection<String>) {
        val p = prefs(context)
        if (p.getString(keyState(profileId), null).isNullOrBlank()) return
        if (!loadSyncPreferences(context, profileId).historyEnabled) return
        val httpUrls = urls.asSequence()
            .map { it.trim() }
            .filter { isSyncableWebUrl(it) }
            .toList()
        if (httpUrls.isEmpty()) return
        synchronized(this) {
            val existing = loadDeletedHistoryUrlsInternal(p, profileId).toMutableSet()
            existing.addAll(httpUrls)
            val capped = if (existing.size > MAX_PENDING_HISTORY_DELETES) {
                existing.toList().takeLast(MAX_PENDING_HISTORY_DELETES)
            } else {
                existing.toList()
            }
            p.edit().putString(keyDeletedHistoryUrls(profileId), JSONArray(capped).toString()).apply()
        }
    }

    fun consumeDeletedHistoryUrls(context: Context, profileId: String): List<String> = synchronized(this) {
        val p = prefs(context)
        val urls = loadDeletedHistoryUrlsInternal(p, profileId)
        if (urls.isNotEmpty()) {
            p.edit().remove(keyDeletedHistoryUrls(profileId)).apply()
        }
        urls
    }

    private fun loadDeletedHistoryUrlsInternal(p: SharedPreferences, profileId: String): List<String> {
        val raw = p.getString(keyDeletedHistoryUrls(profileId), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    arr.optString(i, "").takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadServerConfig(context: Context, profileId: String): SyncServerConfig {
        val raw = prefs(context).getString(keyServer(profileId), null) ?: return SyncServerConfig()
        return runCatching {
            val obj = JSONObject(raw)
            SyncServerConfig(
                customFxaUrl = obj.optString("fxaUrl", ""),
                customTokenServerUrl = obj.optString("tokenServerUrl", "")
            )
        }.getOrDefault(SyncServerConfig())
    }

    fun saveServerConfig(context: Context, profileId: String, config: SyncServerConfig) {
        val obj = JSONObject()
            .put("fxaUrl", config.customFxaUrl.trim())
            .put("tokenServerUrl", config.customTokenServerUrl.trim())
        prefs(context).edit().putString(keyServer(profileId), obj.toString()).apply()
    }

    fun saveProfileCache(
        context: Context,
        profileId: String,
        profile: SyncAccountProfile?,
        hasAuthIssues: Boolean,
        refreshedAtMs: Long
    ) {
        val obj = JSONObject()
            .put("signedIn", true)
            .put("authIssues", hasAuthIssues)
            .put("refreshedAtMs", refreshedAtMs)
        if (profile != null) {
            obj.put("uid", profile.uid)
                .put("email", profile.email)
                .put("displayName", profile.displayName ?: JSONObject.NULL)
                .put("avatarUrl", profile.avatarUrl ?: JSONObject.NULL)
                .put("isDefaultAvatar", profile.isDefaultAvatar)
        }
        prefs(context).edit().putString(keyMeta(profileId), obj.toString()).apply()
        summaryCache.remove(profileId)
    }

    fun loadCachedProfile(context: Context, profileId: String): SyncAccountProfile? {
        val raw = prefs(context).getString(keyMeta(profileId), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val uid = obj.optString("uid", "")
            val email = obj.optString("email", "")
            if (uid.isBlank() && email.isBlank()) return null
            SyncAccountProfile(
                uid = uid,
                email = email,
                displayName = obj.optString("displayName", "").takeIf { it.isNotBlank() && it != "null" },
                avatarUrl = obj.optString("avatarUrl", "").takeIf { it.isNotBlank() && it != "null" },
                isDefaultAvatar = obj.optBoolean("isDefaultAvatar", false)
            )
        }.getOrNull()
    }

    fun loadProfileSummary(context: Context, profileId: String): SyncProfileSummary {
        summaryCache[profileId]?.let { return it }
        val p = prefs(context)
        val hasState = !p.getString(keyState(profileId), null).isNullOrBlank()
        val raw = p.getString(keyMeta(profileId), null)
        val lastSynced = p.getLong(keyLastSyncAt(profileId), 0L)
        val loaded = if (!hasState || raw == null) {
            SyncProfileSummary(
                profileId = profileId,
                isSignedIn = false,
                hasAuthIssues = false,
                email = null,
                displayName = null,
                avatarUrl = null,
                lastRefreshedAtMs = 0L,
                lastSyncedAtMs = 0L
            )
        } else {
            runCatching {
                val obj = JSONObject(raw)
                SyncProfileSummary(
                    profileId = profileId,
                    isSignedIn = obj.optBoolean("signedIn", true),
                    hasAuthIssues = obj.optBoolean("authIssues", false),
                    email = obj.optString("email", "").takeIf { it.isNotBlank() && it != "null" },
                    displayName = obj.optString("displayName", "").takeIf { it.isNotBlank() && it != "null" },
                    avatarUrl = obj.optString("avatarUrl", "").takeIf { it.isNotBlank() && it != "null" },
                    lastRefreshedAtMs = obj.optLong("refreshedAtMs", 0L),
                    lastSyncedAtMs = lastSynced,
                    isDefaultAvatar = obj.optBoolean("isDefaultAvatar", false)
                )
            }.getOrElse {
                SyncProfileSummary(profileId, hasState, false, null, null, null, 0L, lastSynced)
            }
        }
        summaryCache[profileId] = loaded
        return loaded
    }

    fun clearProfile(context: Context, profileId: String) {
        summaryCache.remove(profileId)
        syncPrefsCache.remove(profileId)
        prefs(context).edit()
            .remove(keyState(profileId))
            .remove(keyMeta(profileId))
            .remove(keyServer(profileId))
            .remove(keyDeviceName(profileId))
            .remove(keySyncPrefs(profileId))
            .remove(keySyncManagerState(profileId))
            .remove(keyLastSyncAt(profileId))
            .remove(keyLastHistoryPush(profileId))
            .remove(keyDeletedHistoryUrls(profileId))
            .remove(keyCachedRemoteTabs(profileId))
            .apply()
        deletePlacesDbFiles(context, profileId)
        deleteTabsDbFiles(context, profileId)
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return@runCatching it }
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(spec)
        generator.generateKey()
    }.getOrNull()

    private fun encrypt(plaintext: String): String? = runCatching {
        val key = getOrCreateKey() ?: return null
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        if (!encoded.startsWith(ENC_PREFIX)) return null
        val key = getOrCreateKey() ?: return null
        val raw = Base64.decode(encoded.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
        if (raw.size < 2) return null
        val ivLen = raw[0].toInt() and 0xFF
        if (raw.size <= 1 + ivLen) return null
        val iv = raw.copyOfRange(1, 1 + ivLen)
        val ciphertext = raw.copyOfRange(1 + ivLen, raw.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()
}
