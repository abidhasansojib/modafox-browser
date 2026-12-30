package org.modafox.browser.browser.webview

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import org.modafox.browser.R
import org.modafox.browser.browser.dialogs.HttpAuthRequest
import org.modafox.browser.browser.dialogs.HttpsOnlyRequest
import org.modafox.browser.browser.dialogs.SslWarningRequest
import org.modafox.browser.extensions.ModaFoxExtensions
import org.modafox.browser.mediacapture.MediaCaptureDetector
import org.modafox.browser.mediacapture.MediaCaptureStore
import org.modafox.browser.settings.sitepermissions.SitePermissionActivity
import org.modafox.browser.settings.sitepermissions.SitePermissionDatabase
import org.modafox.browser.settings.sitepermissions.SitePermissionManager
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class ModaFoxWebViewClient(
    private val prefs: SharedPreferences,
    private val isActive: () -> Boolean = { true },
    private val onPageStartedCallback: (String) -> Unit = {},
    private val onPageFinishedCallback: (String) -> Unit = {},
    private val onTabUrlUpdatedCallback: (ModaFoxWebView, String) -> Unit = { _, _ -> },
    private val onNavigationStateChangedCallback: () -> Unit = {},
    private val getDesktopHeaders: () -> Map<String, String>? = { null },
    private val getTabId: () -> String = { "" },
    private val onHttpAuthRequest: (HttpAuthRequest) -> Unit = {},
    private val onSslWarning: (SslWarningRequest) -> Unit = {},
    private val isIncognito: () -> Boolean = { false },
    private val onHttpsOnlyBlocked: (HttpsOnlyRequest) -> Unit = {},
    private val onOverrideHttpUrl: ((String) -> Boolean)? = null,
    private val isCustomTab: Boolean = false,
    private val onExternalAppHandoff: ((packageName: String, isCallingApp: Boolean) -> Unit)? = null
) {

    @Volatile private var cachedPageUrl: String? = null
    @Volatile var externalCallerPackage: String? = null
        private set
    @Volatile private var initialExternalUrl: String? = null

    private val cooldownDomains = mutableMapOf<String, Long>()
    private val declinedTargets = mutableMapOf<String, Long>()
    private val allowedHttpHosts: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val upgradedHostOrigins = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val ipv4Regex = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")

    @Volatile private var exceptionCacheHost: String? = null
    @Volatile private var exceptionCacheValid: Boolean = false
    @Volatile private var exceptionCacheState: Boolean = false
    private val exceptionCacheLock = Any()

    companion object {
        private const val COOLDOWN_MS = 4000L
        private const val DECLINED_TARGET_COOLDOWN_MS = 15_000L
        private const val BROWSER_PACKAGES_TTL_MS = 60_000L
        private val internalSchemes = setOf("about", "data", "blob", "javascript", "file", "view-source", "moz-extension", "resource")
        @Volatile private var browserPackagesCache: Set<String>? = null
        @Volatile private var browserPackagesCachedAt = 0L

        fun isInternalScheme(scheme: String?): Boolean =
            scheme != null && scheme.lowercase() in internalSchemes
    }

    fun upgradeForHttpsOnly(url: String): String {
        val uri = Uri.parse(url)
        if (!uri.scheme.equals("http", ignoreCase = true)) return url
        if (!prefs.getBoolean("https_only", true)) return url
        val hostKey = uri.host?.lowercase() ?: return url
        if (hostKey in allowedHttpHosts || hostKey == "localhost" || hostKey.contains(':') || ipv4Regex.matches(hostKey)) return url
        val builder = uri.buildUpon().scheme("https")
        if (uri.port == 80) builder.encodedAuthority(uri.encodedAuthority?.removeSuffix(":80"))
        upgradedHostOrigins[hostKey] = url
        return builder.build().toString()
    }

    private fun registeredDomain(host: String): String =
        "https://$host".toHttpUrlOrNull()?.topPrivateDomain() ?: host

    private fun isInCooldown(host: String): Boolean {
        val domain = registeredDomain(host)
        val timestamp = cooldownDomains[domain] ?: return false
        if (System.currentTimeMillis() - timestamp >= COOLDOWN_MS) {
            cooldownDomains.remove(domain)
            return false
        }
        return true
    }

    private fun startCooldown(host: String) {
        cooldownDomains[registeredDomain(host)] = System.currentTimeMillis()
    }

    private fun isTargetDeclined(key: String): Boolean {
        val ts = declinedTargets[key] ?: return false
        if (System.currentTimeMillis() - ts >= DECLINED_TARGET_COOLDOWN_MS) {
            declinedTargets.remove(key)
            return false
        }
        return true
    }

    private fun markTargetDeclined(key: String) {
        declinedTargets[key] = System.currentTimeMillis()
    }

    fun setExternalCaller(packageName: String?, initialUrl: String?) {
        externalCallerPackage = packageName?.takeIf { it.isNotBlank() }
        initialExternalUrl = initialUrl?.takeIf { it.isNotBlank() }
        if (initialUrl != null) suppressInitialOpenInApp(initialUrl)
    }

    fun clearExternalCaller() {
        externalCallerPackage = null
        initialExternalUrl = null
    }

    private fun isSameInitialPath(initialUrl: String?, uri: Uri?): Boolean =
        ExternalLinkRoutingPolicy.isSameInitialPath(initialUrl, uri?.host, uri?.path)

    fun onPageStarted(view: ModaFoxWebView, url: String) {
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        if (initialExternalUrl != null && !isSameInitialPath(initialExternalUrl, parsed)) {
            initialExternalUrl = null
        }
        cachedPageUrl = url
        MediaCaptureStore.updatePageUrl(getTabId(), url)
        exceptionCacheValid = false
        MediaCaptureStore.clearForTab(getTabId())
        if (isActive()) onPageStartedCallback(url)
    }

    fun onPageFinished(view: ModaFoxWebView, url: String) {
        if (url.startsWith("https://", ignoreCase = true)) Uri.parse(url).host?.lowercase()?.let { upgradedHostOrigins.remove(it) }
        cachedPageUrl = url
        MediaCaptureStore.updatePageUrl(getTabId(), url)
        if (url.isNotEmpty()) onTabUrlUpdatedCallback(view, url)
        if (isActive()) onPageFinishedCallback(url) else if (!view.isMediaPlaying) view.evaluateJavascript(TabMediaControl.PAUSE_SCRIPT, null)
    }

    fun doUpdateVisitedHistory(view: ModaFoxWebView, url: String) {
        val changed = cachedPageUrl?.substringBefore('#') != url.substringBefore('#')
        cachedPageUrl = url
        MediaCaptureStore.updatePageUrl(getTabId(), url)
        if (changed) MediaCaptureStore.clearForTab(getTabId())
        onTabUrlUpdatedCallback(view, url)
    }

    fun onNavigationStateChanged(view: ModaFoxWebView) {
        if (isActive()) onNavigationStateChangedCallback()
    }

    fun suppressInitialOpenInApp(url: String) {
        val host = runCatching { Uri.parse(url).host }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return
        startCooldown(host)
    }

    fun shouldOverrideUrlLoading(
        view: ModaFoxWebView,
        uri: Uri,
        isRedirect: Boolean,
        hasUserGesture: Boolean = true,
        isDirectNavigation: Boolean = false
    ): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return true

        if (view.isLocalDocument) {
            if (view.isOwnLocalDocumentUri(uri.toString()) || uri.toString() == "about:blank") return false
            if (scheme != "http" && scheme != "https") return true
        }

        if (scheme == "content" && uri.toString() == view.allowedContentUri) return false

        if (scheme in internalSchemes) return false

        if (scheme == "intent") {
            return handleIntentScheme(view, uri.toString(), isRedirect, hasUserGesture)
        }

        if (scheme != "http" && scheme != "https") {
            return handleCustomScheme(view, uri, isRedirect, hasUserGesture)
        }

        if (onOverrideHttpUrl?.invoke(uri.toString()) == true) {
            return true
        }

        if (scheme == "http") {
            val original = uri.toString()
            val upgraded = upgradeForHttpsOnly(original)
            if (upgraded != original) {
                view.loadUrlDeferred(upgraded)
                return true
            }
        }

        if (!isRedirect && prefs.getBoolean(org.modafox.browser.privacy.PrivacyPrefs.STRIP_TRACKING_PARAMS, org.modafox.browser.privacy.PrivacyPrefs.DEFAULT_STRIP_TRACKING_PARAMS)) {
            val original = uri.toString()
            val cleaned = org.modafox.browser.privacy.TrackingParams.strip(original)
            if (cleaned != original) {
                view.loadUrlDeferred(cleaned)
                return true
            }
        }

        if (!view.isLocalDocument && tryOpenInApp(
                view = view,
                uri = uri,
                force = false,
                isRedirect = isRedirect,
                hasUserGesture = hasUserGesture,
                isDirectNavigation = isDirectNavigation
            )
        ) return true

        return false
    }

    private fun resolveOpenInAppMode(context: android.content.Context, host: String?): String {
        if (isIncognito()) return SitePermissionActivity.PREF_VALUE_ASK
        if (!host.isNullOrEmpty()) {
            val stored = SitePermissionManager.getState(context, host, SitePermissionDatabase.TYPE_OPEN_IN_APP)
            if (stored == SitePermissionDatabase.STATE_STAY || stored == SitePermissionDatabase.STATE_OPEN || stored == SitePermissionDatabase.STATE_ASK) return stored
        }
        return prefs.getString("site_perm_default_${SitePermissionDatabase.TYPE_OPEN_IN_APP}", SitePermissionActivity.PREF_VALUE_ASK)
            ?: SitePermissionActivity.PREF_VALUE_ASK
    }

    private fun rememberOpenInApp(context: android.content.Context, host: String?, state: String) {
        if (isIncognito() || host.isNullOrEmpty()) return
        SitePermissionManager.setStateAsync(context, host, SitePermissionDatabase.TYPE_OPEN_IN_APP, state)
    }

    private fun launchExternalIntent(
        activity: android.app.Activity,
        intent: Intent,
        packageName: String,
        isCallingApp: Boolean
    ) {
        val launched = try {
            activity.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (launched) onExternalAppHandoff?.invoke(packageName, isCallingApp)
    }

    private fun matchesPageHostApp(
        context: android.content.Context,
        pageHost: String?,
        matches: List<ResolveInfo>
    ): Boolean {
        if (pageHost.isNullOrBlank() || matches.isEmpty()) return false
        val pageUri = runCatching { Uri.parse("https://$pageHost/") }.getOrNull() ?: return false
        val pageAppPackages = resolveAppMatches(pageUri, context)
            .map { it.activityInfo.packageName.lowercase() }
            .toSet()
        if (pageAppPackages.isEmpty()) return false
        return matches.all { it.activityInfo.packageName.lowercase() in pageAppPackages }
    }

    private fun launchOrPromptExternalApps(
        view: ModaFoxWebView,
        activity: android.app.Activity,
        intentFactory: (packageName: String) -> Intent,
        matches: List<ResolveInfo>,
        sourceHost: String,
        pageHost: String?,
        forcePrompt: Boolean = false,
        declineKey: String? = null,
        onStayHereFallback: (() -> Unit)? = null
    ) {
        val storedMode = resolveOpenInAppMode(activity, pageHost)
        val effectiveMode = ExternalLinkRoutingPolicy.resolveExternalPromptMode(
            storedMode = storedMode,
            hasStayFallback = onStayHereFallback != null,
            matchesPageHostApp = storedMode == SitePermissionDatabase.STATE_STAY &&
                onStayHereFallback == null &&
                matchesPageHostApp(activity, pageHost, matches),
            forcePrompt = forcePrompt,
            matchCount = matches.size
        )
        when (effectiveMode) {
            SitePermissionDatabase.STATE_OPEN -> {
                val pkg = matches[0].activityInfo.packageName
                activity.runOnUiThread {
                    launchExternalIntent(activity, intentFactory(pkg), pkg, isCallingApp = false)
                }
            }
            SitePermissionDatabase.STATE_STAY -> activity.runOnUiThread { onStayHereFallback?.invoke() }
            else -> {
                val pm = activity.packageManager
                val dialogMatches = matches.map { ri ->
                    OpenInAppMatch(
                        label = ri.loadLabel(pm).toString(),
                        icon = runCatching { ri.loadIcon(pm) }.getOrNull(),
                        packageName = ri.activityInfo.packageName
                    )
                }
                val canRemember = !isIncognito() &&
                    !pageHost.isNullOrEmpty() &&
                    storedMode != SitePermissionDatabase.STATE_STAY &&
                    !forcePrompt
                activity.runOnUiThread {
                    view.pauseTimers()
                    val hostActivity = activity as? OpenInAppHostActivity
                    if (hostActivity != null) {
                        hostActivity.openInAppRequest?.onReplaced?.invoke()
                        hostActivity.openInAppRequest = OpenInAppRequest(
                            host = sourceHost,
                            matches = dialogMatches,
                            showRemember = canRemember,
                            onStayHere = { remember ->
                                view.resumeTimers()
                                if (declineKey != null) markTargetDeclined(declineKey)
                                if (remember) rememberOpenInApp(activity, pageHost, SitePermissionDatabase.STATE_STAY)
                                onStayHereFallback?.invoke()
                            },
                            onOpenApp = { pkg, remember ->
                                view.resumeTimers()
                                if (remember) rememberOpenInApp(activity, pageHost, SitePermissionDatabase.STATE_OPEN)
                                launchExternalIntent(activity, intentFactory(pkg), pkg, isCallingApp = false)
                            },
                            onReplaced = { view.resumeTimers() }
                        )
                    } else if (activity is org.modafox.browser.ui.ConfirmDialogHostActivity) {
                        val first = dialogMatches.first()
                        activity.confirmDialogConfig = org.modafox.browser.ui.listscreen.ConfirmDialogConfig(
                            title = activity.getString(R.string.open_in_app_dialog_title),
                            message = activity.getString(R.string.open_in_app_dialog_message, sourceHost, first.label),
                            positiveLabel = activity.getString(R.string.open_in_app_dialog_confirm),
                            negativeLabel = activity.getString(R.string.open_in_app_dialog_stay_here),
                            onPositive = {
                                view.resumeTimers()
                                launchExternalIntent(activity, intentFactory(first.packageName), first.packageName, isCallingApp = false)
                            },
                            onNegative = {
                                view.resumeTimers()
                                if (declineKey != null) markTargetDeclined(declineKey)
                                onStayHereFallback?.invoke()
                            },
                            cancelable = false
                        )
                    } else {
                        view.resumeTimers()
                        onStayHereFallback?.invoke()
                    }
                }
            }
        }
    }

    private fun extractHttpFallbackUrl(intent: Intent): String? =
        ExternalLinkRoutingPolicy.extractValidHttpFallbackUrl(intent.getStringExtra("browser_fallback_url"))

    private fun sanitizeExternalIntent(intent: Intent, ownPackage: String): Boolean {
        val action = intent.action
        if (action != null && action != Intent.ACTION_VIEW) return false
        intent.action = Intent.ACTION_VIEW
        intent.component = null
        intent.selector = null
        intent.clipData = null
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        val grantFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        intent.flags = (intent.flags and grantFlags.inv()) or Intent.FLAG_ACTIVITY_NEW_TASK
        if (intent.`package`?.equals(ownPackage, ignoreCase = true) == true) return false
        return true
    }

    private fun isSafeExternalResolve(
        context: android.content.Context,
        resolveInfo: ResolveInfo?,
        ownPackage: String
    ): Boolean {
        val info = resolveInfo?.activityInfo ?: return false
        if (!info.exported) return false
        if (info.packageName.equals(ownPackage, ignoreCase = true)) return false
        val requiredPerm = info.permission
        if (!requiredPerm.isNullOrEmpty() &&
            context.checkSelfPermission(requiredPerm) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return true
    }

    private fun resolveSafeExternalMatches(
        context: android.content.Context,
        pm: PackageManager,
        intent: Intent,
        ownPackage: String
    ): List<ResolveInfo> {
        val seen = HashSet<String>()
        return queryActivities(pm, intent, matchDefaultOnly = true).filter { ri ->
            isSafeExternalResolve(context, ri, ownPackage) &&
                seen.add(ri.activityInfo.packageName.lowercase())
        }
    }

    private fun handleIntentScheme(
        view: ModaFoxWebView,
        uriString: String,
        isRedirect: Boolean,
        hasUserGesture: Boolean
    ): Boolean {
        return try {
            if (!isActive()) return true
            val intent = Intent.parseUri(uriString, Intent.URI_INTENT_SCHEME)
            val fallbackUrl = extractHttpFallbackUrl(intent)
            val context = view.context
            val ownPackage = context.packageName
            if (!sanitizeExternalIntent(intent, ownPackage)) {
                if (fallbackUrl != null) {
                    suppressInitialOpenInApp(fallbackUrl)
                    view.loadUrlDeferred(fallbackUrl)
                }
                return true
            }
            val pm = context.packageManager
            val matches = resolveSafeExternalMatches(context, pm, intent, ownPackage)
            val activity = context as? android.app.Activity

            if (matches.isEmpty() || activity == null) {
                if (fallbackUrl != null) {
                    suppressInitialOpenInApp(fallbackUrl)
                    view.loadUrlDeferred(fallbackUrl)
                }
                return true
            }

            val pageHost = (view.url ?: cachedPageUrl)?.let { runCatching { Uri.parse(it).host }.getOrNull() }
            val callerPkg = externalCallerPackage
            val callerMatch = callerPkg?.let { pkg ->
                matches.firstOrNull { it.activityInfo.packageName.equals(pkg, ignoreCase = true) }
            }
            val declineKey = "intent|${pageHost.orEmpty().lowercase()}|${matches.first().activityInfo.packageName.lowercase()}"
            val callerMode = resolveOpenInAppMode(view.context, pageHost)
            if (callerMatch != null &&
                callerMode != SitePermissionDatabase.STATE_STAY &&
                ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                    hasUserGesture = hasUserGesture,
                    isRedirect = isRedirect,
                    isCustomTab = false,
                    hasRecentUserInteraction = view.hasRecentUserInteraction(),
                    isDeclined = isTargetDeclined(declineKey)
                )
            ) {
                val targetPkg = callerMatch.activityInfo.packageName
                val directIntent = Intent(intent).setPackage(targetPkg)
                activity.runOnUiThread {
                    launchExternalIntent(activity, directIntent, targetPkg, isCallingApp = true)
                }
                return true
            }

            if (!ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                    hasUserGesture = hasUserGesture,
                    isRedirect = isRedirect,
                    isCustomTab = false,
                    hasRecentUserInteraction = view.hasRecentUserInteraction(),
                    isDeclined = isTargetDeclined(declineKey)
                )
            ) {
                if (fallbackUrl != null) {
                    suppressInitialOpenInApp(fallbackUrl)
                    view.loadUrlDeferred(fallbackUrl)
                }
                return true
            }

            val sourceHost = pageHost ?: activity.getString(R.string.open_in_app_dialog_source_fallback)
            val onStayHereFallback: (() -> Unit)? = fallbackUrl?.let { fb ->
                {
                    suppressInitialOpenInApp(fb)
                    view.loadUrlDeferred(fb)
                }
            }
            launchOrPromptExternalApps(
                view = view,
                activity = activity,
                intentFactory = { pkg -> Intent(intent).setPackage(pkg) },
                matches = matches,
                sourceHost = sourceHost,
                pageHost = pageHost,
                forcePrompt = !hasUserGesture,
                declineKey = declineKey,
                onStayHereFallback = onStayHereFallback
            )
            true
        } catch (_: Exception) {
            true
        }
    }

    private fun handleCustomScheme(
        view: ModaFoxWebView,
        uri: Uri,
        isRedirect: Boolean,
        hasUserGesture: Boolean
    ): Boolean {
        if (!isActive()) return true
        val context = view.context
        val ownPackage = context.packageName
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val matches = resolveSafeExternalMatches(context, pm, probeIntent, ownPackage)
        val activity = context as? android.app.Activity
        if (matches.isEmpty() || activity == null) return true

        val pageHost = (view.url ?: cachedPageUrl)?.let { runCatching { Uri.parse(it).host }.getOrNull() }
        val declineKey = "scheme|${pageHost.orEmpty().lowercase()}|${uri.scheme.orEmpty().lowercase()}"
        val callerPkg = externalCallerPackage
        val callerMatch = callerPkg?.let { pkg ->
            matches.firstOrNull { it.activityInfo.packageName.equals(pkg, ignoreCase = true) }
        }
        val callerMode = resolveOpenInAppMode(view.context, pageHost)
        if (callerMatch != null &&
            callerMode != SitePermissionDatabase.STATE_STAY &&
            ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = hasUserGesture,
                isRedirect = isRedirect,
                isCustomTab = false,
                hasRecentUserInteraction = view.hasRecentUserInteraction(),
                isDeclined = isTargetDeclined(declineKey)
            )
        ) {
            val targetPkg = callerMatch.activityInfo.packageName
            val launchIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.runOnUiThread {
                launchExternalIntent(activity, launchIntent, targetPkg, isCallingApp = true)
            }
            return true
        }

        if (!ExternalLinkRoutingPolicy.shouldAllowExternalSchemeTrigger(
                hasUserGesture = hasUserGesture,
                isRedirect = isRedirect,
                isCustomTab = false,
                hasRecentUserInteraction = view.hasRecentUserInteraction(),
                isDeclined = isTargetDeclined(declineKey)
            )
        ) return true

        val sourceHost = pageHost
            ?: uri.scheme
            ?: activity.getString(R.string.open_in_app_dialog_source_fallback)
        launchOrPromptExternalApps(
            view = view,
            activity = activity,
            intentFactory = { pkg ->
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            },
            matches = matches,
            sourceHost = sourceHost,
            pageHost = pageHost,
            forcePrompt = !hasUserGesture,
            declineKey = declineKey
        )
        return true
    }

    @Suppress("DEPRECATION")
    private fun queryActivities(pm: PackageManager, intent: Intent, matchDefaultOnly: Boolean = false): List<ResolveInfo> {
        val flags = if (matchDefaultOnly) PackageManager.MATCH_DEFAULT_ONLY else 0
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        } else {
            pm.queryIntentActivities(intent, flags)
        }
    }

    private fun cachedBrowserPackages(pm: PackageManager): Set<String> {
        val now = android.os.SystemClock.elapsedRealtime()
        val cached = browserPackagesCache
        if (cached != null && now - browserPackagesCachedAt < BROWSER_PACKAGES_TTL_MS) return cached
        val packages = (
            queryActivities(pm, Intent(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                data = Uri.parse("http://example.com/")
            }) +
            queryActivities(pm, Intent(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                data = Uri.parse("https://example.com/")
            })
        ).map { it.activityInfo.packageName }.toSet()
        browserPackagesCache = packages
        browserPackagesCachedAt = now
        return packages
    }

    fun resolveAppMatches(uri: Uri, context: android.content.Context): List<ResolveInfo> {
        val pm = context.packageManager
        val browserPackages = cachedBrowserPackages(pm)
        val seen = HashSet<String>()

        return queryActivities(pm, Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addCategory(Intent.CATEGORY_DEFAULT)
        }).filter { ri ->
            val pkg = ri.activityInfo.packageName
            isSafeExternalResolve(context, ri, context.packageName) &&
                pkg !in browserPackages &&
                seen.add(pkg.lowercase())
        }
    }

    fun tryOpenInApp(
        view: ModaFoxWebView,
        uri: Uri,
        force: Boolean = false,
        isRedirect: Boolean = false,
        hasUserGesture: Boolean = true,
        isDirectNavigation: Boolean = false
    ): Boolean {
        val uriStr = uri.toString()
        val host = uri.host ?: uriStr

        if (!force && !isActive()) return false

        val context = view.context
        val appMatches = resolveAppMatches(uri, context)
        if (appMatches.isEmpty()) return false

        val activity = context as? android.app.Activity ?: return false
        val currentHost = (view.url ?: cachedPageUrl)?.let { runCatching { Uri.parse(it).host }.getOrNull() }
        val isSameSite = ExternalLinkRoutingPolicy.isSameSite(currentHost, uri.host)

        val callerPkg = externalCallerPackage
        val callerMatch = if (!force && callerPkg != null) {
            appMatches.firstOrNull { it.activityInfo.packageName.equals(callerPkg, ignoreCase = true) }
        } else null
        if (callerMatch != null) {
            val callerMode = resolveOpenInAppMode(view.context, currentHost)
            if (callerMode != SitePermissionDatabase.STATE_STAY &&
                (hasUserGesture || isRedirect || view.hasRecentUserInteraction()) &&
                ExternalLinkRoutingPolicy.shouldReturnHttpAppLinkToCaller(
                    currentHost = currentHost,
                    targetHost = uri.host,
                    initialExternalUrl = initialExternalUrl,
                    targetPath = uri.path,
                    isRedirect = isRedirect,
                    hasRecentUserInteraction = view.hasRecentUserInteraction()
                )
            ) {
                val targetPkg = callerMatch.activityInfo.packageName
                val directIntent = Intent(Intent.ACTION_VIEW, uri)
                    .addCategory(Intent.CATEGORY_BROWSABLE)
                    .setPackage(targetPkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                activity.runOnUiThread {
                    launchExternalIntent(activity, directIntent, targetPkg, isCallingApp = true)
                }
                return true
            }
        }

        if (!ExternalLinkRoutingPolicy.shouldAllowHttpAppLinkNavigation(
                force = force,
                hasUserGesture = hasUserGesture,
                isDirectNavigation = isDirectNavigation,
                hasRecentUserInteraction = view.hasRecentUserInteraction(),
                isSameSite = isSameSite,
                inCooldown = isInCooldown(host)
            )
        ) return false

        val mode = if (force) SitePermissionActivity.PREF_VALUE_ASK else resolveOpenInAppMode(context, uri.host)
        if (mode == SitePermissionDatabase.STATE_STAY) return false

        val canAutoOpen = ExternalLinkRoutingPolicy.canAutoOpenHttpAppLink(
            mode = mode,
            matchCount = appMatches.size,
            hasUserGesture = hasUserGesture,
            isDirectNavigation = isDirectNavigation
        )
        if (canAutoOpen) {
            val targetPkg = appMatches[0].activityInfo.packageName
            val directIntent = Intent(Intent.ACTION_VIEW, uri)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(targetPkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            activity.runOnUiThread {
                launchExternalIntent(activity, directIntent, targetPkg, isCallingApp = false)
            }
            return true
        }

        val pm = context.packageManager
        val canRemember = !force && !isIncognito() && mode == SitePermissionDatabase.STATE_ASK && !uri.host.isNullOrEmpty()
        val hostActivity = activity as? OpenInAppHostActivity
        val matches = appMatches.map { ri ->
            OpenInAppMatch(
                label = ri.loadLabel(pm).toString(),
                icon = runCatching { ri.loadIcon(pm) }.getOrNull(),
                packageName = ri.activityInfo.packageName
            )
        }

        if (hostActivity != null) {
            activity.runOnUiThread {
                hostActivity.openInAppRequest?.onReplaced?.invoke()
                hostActivity.openInAppRequest = OpenInAppRequest(
                    host = host,
                    matches = matches,
                    showRemember = canRemember,
                    onStayHere = { remember ->
                        if (remember) rememberOpenInApp(context, uri.host, SitePermissionDatabase.STATE_STAY)
                        startCooldown(host)
                        view.loadUrlDeferred(uriStr)
                    },
                    onOpenApp = { packageName, remember ->
                        if (remember) rememberOpenInApp(context, uri.host, SitePermissionDatabase.STATE_OPEN)
                        val specificIntent = Intent(Intent.ACTION_VIEW, uri)
                            .addCategory(Intent.CATEGORY_BROWSABLE)
                            .setPackage(packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        launchExternalIntent(activity, specificIntent, packageName, isCallingApp = false)
                    }
                )
            }
            return true
        }
        return false
    }

    fun isMediaCaptureEnabled(): Boolean =
        prefs.getBoolean(org.modafox.browser.mediacapture.MEDIA_CAPTURE_ENABLED_PREF, true)

    fun onMediaObserved(request: ModaFoxRequest, pageUrl: String?) {
        if (isMediaCaptureEnabled()) {
            MediaCaptureDetector.onRequestObserved(getTabId(), pageUrl ?: cachedPageUrl, request)
        }
    }

    fun onPageMediaFound(message: org.json.JSONObject) {
        if (!isMediaCaptureEnabled()) return
        val items = message.optJSONArray("items") ?: return
        val candidates = (0 until minOf(items.length(), 200)).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val url = item.optString("u").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            org.modafox.browser.mediacapture.PageMediaCandidate(
                url = url,
                label = item.optString("l").takeIf { it.isNotBlank() },
                language = item.optString("g").takeIf { it.isNotBlank() }
            )
        }
        if (candidates.isEmpty()) return
        MediaCaptureDetector.onPageMediaFound(
            getTabId(),
            MediaCaptureStore.pageUrlFor(getTabId()) ?: cachedPageUrl,
            message.optString("f").takeIf { it.isNotBlank() },
            message.optString("ua").takeIf { it.isNotBlank() },
            candidates
        )
    }

    fun onAuthRequest(
        view: ModaFoxWebView,
        host: String,
        realm: String?,
        onSignIn: (String, String) -> Unit,
        onCancel: () -> Unit
    ) {
        if (!isActive()) {
            onCancel()
            return
        }
        val isSecure = view.url?.startsWith("http://", ignoreCase = true) != true
        onHttpAuthRequest(
            HttpAuthRequest(
                host = host,
                realm = realm.orEmpty(),
                isSecure = isSecure,
                onSignIn = onSignIn,
                onCancel = onCancel
            )
        )
    }

    fun onReceivedError(view: ModaFoxWebView, uri: Uri, isHostLookup: Boolean): Boolean {
        val hostKey = uri.host?.lowercase() ?: return false
        val origin = upgradedHostOrigins.remove(hostKey) ?: return false
        if (isHostLookup) return false
        onHttpsOnlyBlocked(
            HttpsOnlyRequest(
                host = hostKey,
                onProceed = {
                    allowedHttpHosts.add(hostKey)
                    suppressInitialOpenInApp(origin)
                    view.loadUrlDeferred(origin)
                },
                onCancel = {}
            )
        )
        return true
    }
}
