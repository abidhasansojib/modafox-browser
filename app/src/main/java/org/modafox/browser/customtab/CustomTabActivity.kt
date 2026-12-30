package org.modafox.browser.customtab

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.launch
import org.modafox.browser.R
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.delegates.DownloadFolderPickerHost
import org.modafox.browser.browser.delegates.applyWebDarkMode
import org.modafox.browser.browser.delegates.downloadFolderPickerIntent
import org.modafox.browser.browser.delegates.showPopupWindowPrompt
import org.modafox.browser.browser.dialogs.HttpsOnlyDialog
import org.modafox.browser.browser.dialogs.HttpsOnlyRequest
import org.modafox.browser.browser.dialogs.JsDialog
import org.modafox.browser.browser.dialogs.JsDialogRequest
import org.modafox.browser.browser.webview.CustomViewCallback
import org.modafox.browser.browser.webview.FileChooserParams
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.modafox.browser.browser.webview.ModaFoxWebChromeClient
import org.modafox.browser.browser.webview.ModaFoxWebView
import org.modafox.browser.browser.webview.ModaFoxWebViewClient
import org.modafox.browser.browser.webview.OpenInAppDialog
import org.modafox.browser.browser.webview.OpenInAppHostActivity
import org.modafox.browser.browser.webview.OpenInAppRequest
import org.modafox.browser.settings.desktopmode.DesktopModeActivity
import org.modafox.browser.settings.sitepermissions.SitePermissionDatabase
import org.modafox.browser.browser.video.applyFullscreenVideoOrientation
import org.modafox.browser.settings.sitepermissions.SitePermissionManager
import org.modafox.browser.ui.ConfirmDialogHostActivity
import org.modafox.browser.ui.ModaFoxSnackbarHost
import org.modafox.browser.ui.OverlayHostActivity
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.listscreen.ListMenuItem
import org.modafox.browser.ui.listscreen.PopupShape
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.util.runQuietly

class CustomTabActivity : ModaFoxActivity(), OverlayHostActivity, SnackbarHostActivity, ConfirmDialogHostActivity, OpenInAppHostActivity, DownloadFolderPickerHost {

    override var overlayContent by mutableStateOf<(@Composable () -> Unit)?>(null)
    override val snackbarHostState = SnackbarHostState()
    override var confirmDialogConfig by mutableStateOf<ConfirmDialogConfig?>(null)
    override var openInAppRequest by mutableStateOf<OpenInAppRequest?>(null)

    private var webView: ModaFoxWebView? = null
    private var callerPackage: String? = null
    private var previousActiveExtSession: org.mozilla.geckoview.GeckoSession? = null
    private var pageTitle by mutableStateOf("")
    private var pageUrl by mutableStateOf("")
    private var pageProgress by mutableIntStateOf(0)
    private var isDesktopMode by mutableStateOf(false)
    private var preDesktopUrl: String? = null
    private var desktopReloadHost: String? = null
    private var jsDialogRequest by mutableStateOf<JsDialogRequest?>(null)
    private var httpsOnlyRequest by mutableStateOf<HttpsOnlyRequest?>(null)
    private var loginSaveRequest by mutableStateOf<org.modafox.browser.passwords.LoginSavePromptRequest?>(null)
    private var loginSelectRequest by mutableStateOf<org.modafox.browser.passwords.LoginSelectPromptRequest?>(null)
    private var creditCardSaveRequest by mutableStateOf<org.modafox.browser.autofill.CreditCardSavePromptRequest?>(null)
    private var creditCardSelectRequest by mutableStateOf<org.modafox.browser.autofill.CreditCardSelectPromptRequest?>(null)
    private var addressSaveRequest by mutableStateOf<org.modafox.browser.autofill.AddressSavePromptRequest?>(null)
    private var addressSelectRequest by mutableStateOf<org.modafox.browser.autofill.AddressSelectPromptRequest?>(null)
    private var isFullscreen by mutableStateOf(false)
    private var fullscreenCallback: CustomViewCallback? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var folderPickerCallback: ((Uri) -> Unit)? = null

    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        filePathCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        filePathCallback = null
    }

    private val folderPickerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.takeIf { result.resultCode == RESULT_OK }?.let { folderPickerCallback?.invoke(it) }
        folderPickerCallback = null
    }

    override fun pickDownloadFolder(onPicked: (Uri) -> Unit) {
        folderPickerCallback = onPicked
        folderPickerLauncher.launch(downloadFolderPickerIntent())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent.data
        val scheme = data?.scheme?.lowercase()
        val startUrl = data?.toString()?.takeIf { scheme == "http" || scheme == "https" }
        if (startUrl == null) {
            finish()
            return
        }
        pageUrl = startUrl
        callerPackage = if (MainActivity.isTrustedInternalIntent(intent)) {
            intent.getStringExtra(MainActivity.EXTRA_CALLING_PACKAGE)?.takeIf { it.isNotBlank() }
        } else null
        ModaFoxGecko.init(this)
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)

        val view = ModaFoxWebView(this)
        view.settings.javaScriptEnabled = prefs.getBoolean("javascript_enabled", true)
        org.modafox.browser.browser.webview.ModaFoxAutofill.apply(
            view,
            isIncognito = false,
            enabled = org.modafox.browser.passwords.PasswordPrefs.effectiveExternalActive(this)
        )
        bindLoginPrompts(view)
        settleDesktopModeForUrl(startUrl, reloadIfChanged = false, view = view)
        applyWebDarkMode(view)
        bindDownloads(view)
        val webClient = ModaFoxWebViewClient(
            prefs = prefs,
            onPageStartedCallback = { url -> settleDesktopModeForUrl(url, reloadIfChanged = true, view = view) },
            onTabUrlUpdatedCallback = { _, url -> pageUrl = url },
            getTabId = { "custom_tab" },
            onHttpsOnlyBlocked = { req ->
                runOnUiThread {
                    httpsOnlyRequest?.cancel()
                    httpsOnlyRequest = req
                }
            },
            isCustomTab = true,
            onExternalAppHandoff = { _, isCallingApp ->
                if (isCallingApp && !isFinishing) finish()
            }
        )
        webClient.setExternalCaller(callerPackage, startUrl)
        view.webViewClient = webClient
        view.webChromeClient = ModaFoxWebChromeClient(
            onTitleChanged = { pageTitle = it },
            onProgressChanged = { pageProgress = it },
            onUrlChanged = { if (it.isNotEmpty()) pageUrl = it },
            onNewWindowRequest = { view.loadUrl(it) },
            onPopupWindowRequest = { popup ->
                if (isFullscreen) {
                    popup.decline()
                } else {
                    showPopupWindowPrompt(popup, view.url) {
                        val uri = Uri.parse(popup.url)
                        val scheme = uri.scheme?.lowercase()
                        val client = view.webViewClient
                        popup.decline()
                        if (scheme == "http" || scheme == "https") {
                            if (client == null || !client.tryOpenInApp(view, uri)) {
                                view.loadUrl(popup.url)
                            }
                        } else if (scheme != null &&
                            scheme !in setOf("javascript", "data", "file", "content", "about", "vbscript", "moz-extension", "modafox") &&
                            client != null
                        ) {
                            client.shouldOverrideUrlLoading(view, uri, isRedirect = false, hasUserGesture = true)
                        }
                    }
                }
            },
            onCloseWindowRequest = { if (!isFinishing) finish() },
            onFullscreenShow = { _, callback -> enterFullscreen(callback) },
            onFullscreenHide = { leaveFullscreen() },
            isFullscreenActive = { isFullscreen },
            onFileChooser = { callback, params -> launchFileChooser(callback, params) },
            onJsDialog = { jsDialogRequest?.cancel(); jsDialogRequest = it }
        )
        webView = view
        view.loadUrl(startUrl)

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val colors = LocalModaFoxColors.current
                BackHandler {
                    when {
                        isFullscreen -> fullscreenCallback?.onCustomViewHidden()
                        view.canGoBack() -> view.goBack()
                        else -> finish()
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(colors.background)
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .then(if (isFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                    ) {
                        if (!isFullscreen) {
                            CustomTabBar(
                                title = pageTitle,
                                url = pageUrl,
                                isDesktopMode = isDesktopMode,
                                onClose = { finish() },
                                onShare = { shareCurrent() },
                                onCopy = { copyCurrent() },
                                onDesktopMode = { toggleDesktopMode() },
                                onOpenInModaFox = { openInModaFox() }
                            )
                            if (pageProgress in 1..99) {
                                LinearProgressIndicator(
                                    progress = { pageProgress / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.primary,
                                    trackColor = colors.divider
                                )
                            }
                        }
                        AndroidView(
                            factory = { view },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                    overlayContent?.invoke()
                    jsDialogRequest?.let { request ->
                        JsDialog(request, hideStatusBar, hideSystemNavigation) { jsDialogRequest = null }
                    }
                    httpsOnlyRequest?.let { req ->
                        HttpsOnlyDialog(req, hideStatusBar, hideSystemNavigation) { httpsOnlyRequest = null }
                    }
                    loginSaveRequest?.let { req ->
                        org.modafox.browser.passwords.SaveLoginPromptSheet(
                            request = req,
                            hideStatusBar = hideStatusBar,
                            hideSystemNavigation = hideSystemNavigation,
                            onDismiss = { if (loginSaveRequest === req) loginSaveRequest = null }
                        )
                    }
                    loginSelectRequest?.let { req ->
                        org.modafox.browser.passwords.SelectLoginPromptSheet(
                            request = req,
                            hideStatusBar = hideStatusBar,
                            hideSystemNavigation = hideSystemNavigation,
                            onDismiss = { if (loginSelectRequest === req) loginSelectRequest = null }
                        )
                    }
                    creditCardSaveRequest?.let { req ->
                        org.modafox.browser.autofill.SaveCreditCardPromptSheet(
                            request = req,
                            hideStatusBar = hideStatusBar,
                            hideSystemNavigation = hideSystemNavigation,
                            onDismiss = { if (creditCardSaveRequest === req) creditCardSaveRequest = null }
                        )
                    }
                    creditCardSelectRequest?.let { req ->
                        org.modafox.browser.autofill.SelectCreditCardPromptSheet(
                            request = req,
                            hideStatusBar = hideStatusBar,
                            hideSystemNavigation = hideSystemNavigation,
                            onDismiss = { if (creditCardSelectRequest === req) creditCardSelectRequest = null }
                        )
                    }
                    addressSaveRequest?.let { req ->
                        org.modafox.browser.autofill.SaveAddressPromptSheet(
                            request = req,
                            hideStatusBar = hideStatusBar,
                            hideSystemNavigation = hideSystemNavigation,
                            onDismiss = { if (addressSaveRequest === req) addressSaveRequest = null }
                        )
                    }
                    addressSelectRequest?.let { req ->
                        org.modafox.browser.autofill.SelectAddressPromptSheet(
                            request = req,
                            hideStatusBar = hideStatusBar,
                            hideSystemNavigation = hideSystemNavigation,
                            onDismiss = { if (addressSelectRequest === req) addressSelectRequest = null }
                        )
                    }
                    openInAppRequest?.let { req ->
                        OpenInAppDialog(req, hideStatusBar, hideSystemNavigation) { openInAppRequest = null }
                    }
                    ConfirmDialogHost(confirmDialogConfig, hideStatusBar, hideSystemNavigation) { confirmDialogConfig = null }
                    ModaFoxSnackbarHost(snackbarHostState)
                }
            }
        }
    }

    private fun isSaveDesktopStateEnabled(): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        return prefs.getString(DesktopModeActivity.PREF_DESKTOP_MODE_SAVE_STATE, DesktopModeActivity.VALUE_SAVE_STATE) ==
            DesktopModeActivity.VALUE_SAVE_STATE
    }

    private fun defaultDesktopMode(): Boolean =
        DesktopModeActivity.isAutoLargeScreenEnabled(this, PreferenceManager.getDefaultSharedPreferences(this))

    private fun settleDesktopModeForUrl(url: String, reloadIfChanged: Boolean, view: ModaFoxWebView) {
        val host = runCatching { Uri.parse(url).host }.getOrNull()?.takeIf { it.isNotEmpty() && url.startsWith("http") }
            ?: run {
                view.settings.desktopMode = isDesktopMode
                return
            }
        val pendingHost = desktopReloadHost
        if (pendingHost != null && org.modafox.browser.util.registeredDomain(pendingHost) == org.modafox.browser.util.registeredDomain(host)) {
            desktopReloadHost = null
            return
        }
        val defaultDesktop = defaultDesktopMode()
        val savedState = if (isSaveDesktopStateEnabled()) {
            SitePermissionManager.getState(this, host, SitePermissionDatabase.TYPE_DESKTOP_MODE)
        } else null
        val targetDesktop = when (savedState) {
            SitePermissionDatabase.STATE_ALLOW -> true
            SitePermissionDatabase.STATE_DENY -> false
            else -> defaultDesktop
        }
        val changed = targetDesktop != isDesktopMode
        if (changed) isDesktopMode = targetDesktop
        view.settings.desktopMode = isDesktopMode
        if (reloadIfChanged && changed) {
            val targetUrl = if (isDesktopMode) {
                preDesktopUrl = url
                org.modafox.browser.util.stripMobileSubdomain(url)
            } else {
                val saved = preDesktopUrl
                preDesktopUrl = null
                if (saved != null && org.modafox.browser.util.matchesPreDesktopUrl(saved, url)) saved else url
            }
            desktopReloadHost = runCatching { Uri.parse(targetUrl).host }.getOrNull() ?: host
            view.stopLoading()
            view.loadUrl(targetUrl, bypassCache = true)
        }
    }

    private fun toggleDesktopMode() {
        val view = webView ?: return
        isDesktopMode = !isDesktopMode
        val currentUrl = view.url.orEmpty()
        val savedPreDesktopUrl = preDesktopUrl
        val targetUrl = when {
            isDesktopMode -> {
                preDesktopUrl = currentUrl
                org.modafox.browser.util.stripMobileSubdomain(currentUrl)
            }
            savedPreDesktopUrl != null &&
                org.modafox.browser.util.matchesPreDesktopUrl(savedPreDesktopUrl, currentUrl) -> {
                preDesktopUrl = null
                savedPreDesktopUrl
            }
            else -> {
                preDesktopUrl = null
                currentUrl
            }
        }
        val host = runCatching { Uri.parse(targetUrl).host }.getOrNull()?.takeIf { it.isNotEmpty() && targetUrl.startsWith("http") }
            ?: runCatching { Uri.parse(currentUrl).host }.getOrNull()?.takeIf { it.isNotEmpty() && currentUrl.startsWith("http") }
        if (host != null && isSaveDesktopStateEnabled()) {
            val defaultDesktop = defaultDesktopMode()
            if (isDesktopMode == defaultDesktop) {
                SitePermissionManager.deleteEntryAsync(this, host, SitePermissionDatabase.TYPE_DESKTOP_MODE)
            } else {
                val state = if (isDesktopMode) SitePermissionDatabase.STATE_ALLOW else SitePermissionDatabase.STATE_DENY
                SitePermissionManager.setStateAsync(this, host, SitePermissionDatabase.TYPE_DESKTOP_MODE, state)
            }
        }
        view.settings.desktopMode = isDesktopMode
        if (targetUrl != currentUrl && targetUrl.isNotEmpty()) {
            desktopReloadHost = host
            view.loadUrl(targetUrl, bypassCache = true)
        } else {
            view.reload(bypassCache = true)
        }
    }

    override fun isImmersiveFullscreen(): Boolean = isFullscreen

    private fun enterFullscreen(callback: CustomViewCallback) {
        fullscreenCallback = callback
        isFullscreen = true
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        window.decorView.post {
            applyFullscreenVideoOrientation(isStillActive = { isFullscreen })
        }
    }

    private fun leaveFullscreen() {
        fullscreenCallback = null
        isFullscreen = false
        WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
        window.decorView.post {
            if (!isFullscreen) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun launchFileChooser(callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = callback
        val mimeTypes = params.acceptTypes.orEmpty().filter { it.contains('/') }
        val content = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeTypes.singleOrNull() ?: "*/*"
            if (mimeTypes.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
            if (params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        return try {
            fileChooserLauncher.launch(Intent.createChooser(content, null))
            true
        } catch (_: ActivityNotFoundException) {
            filePathCallback = null
            false
        }
    }

    private fun currentUrl(): String = pageUrl.ifEmpty { webView?.url ?: intent.data?.toString().orEmpty() }

    private fun shareCurrent() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, currentUrl())
        runQuietly { startActivity(Intent.createChooser(send, null)) }
    }

    private fun copyCurrent() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("", currentUrl()))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, R.string.download_menu_link_copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openInModaFox() {
        openInModaFoxUrl(currentUrl())
        finish()
    }

    internal fun openInModaFoxUrl(url: String) {
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .setClass(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply {
                if (callerPackage != null) {
                    putExtra(MainActivity.EXTRA_INTERNAL_TOKEN, MainActivity.INTERNAL_LAUNCH_TOKEN)
                    putExtra(MainActivity.EXTRA_CALLING_PACKAGE, callerPackage)
                }
            }
        runQuietly { startActivity(open) }
    }

    private fun bindLoginPrompts(view: ModaFoxWebView) {
        view.loginSaveHandler = { options, onConfirm, onDismiss ->
            val profileId = org.modafox.browser.profiles.ActiveProfile.id(this)
            val firstOption = options.firstOrNull()
            val entry = firstOption?.value
            val origin = entry?.origin.orEmpty()
            if (isFinishing ||
                isDestroyed ||
                firstOption == null ||
                entry == null ||
                origin.isBlank() ||
                !org.modafox.browser.passwords.PasswordPrefs.shouldGeckoRememberLogins(this) ||
                org.modafox.browser.passwords.PasswordRepository.isTemporaryProfile(this, profileId) ||
                org.modafox.browser.passwords.PasswordRepository.isNeverSaveOrigin(this, origin, profileId)
            ) {
                onDismiss()
            } else {
                lifecycleScope.launch {
                    val draft = org.modafox.browser.passwords.LoginDraft(
                        origin = origin,
                        username = entry.username.orEmpty(),
                        password = entry.password.orEmpty(),
                        formActionOrigin = entry.formActionOrigin ?: origin,
                        httpRealm = entry.httpRealm
                    )
                    val existing = org.modafox.browser.passwords.PasswordRepository.findLoginToUpdate(
                        applicationContext, draft, profileId
                    )
                    if (isFinishing || isDestroyed) {
                        onDismiss()
                        return@launch
                    }
                    if (existing != null &&
                        existing.username == draft.username.trim() &&
                        existing.password == draft.password
                    ) {
                        onDismiss()
                        return@launch
                    }
                    loginSaveRequest?.onDismiss?.invoke()
                    loginSaveRequest = org.modafox.browser.passwords.LoginSavePromptRequest(
                        id = System.nanoTime().toString(),
                        option = firstOption,
                        isUpdate = existing != null,
                        existingGuid = existing?.id ?: entry.guid,
                        onConfirm = onConfirm,
                        onNeverSave = { neverOrigin ->
                            org.modafox.browser.passwords.PasswordRepository.addNeverSaveOrigin(
                                applicationContext, neverOrigin, profileId
                            )
                            onDismiss()
                        },
                        onDismiss = onDismiss
                    )
                }
            }
        }
        view.loginSelectHandler = { options, onConfirm, onDismiss ->
            val profileId = org.modafox.browser.profiles.ActiveProfile.id(this)
            val allowSaved = org.modafox.browser.passwords.PasswordPrefs.shouldServeBuiltInLogins(this)
            val filtered = options.filter { opt ->
                val isGenerated = (opt.hint and org.mozilla.geckoview.Autocomplete.SelectOption.Hint.GENERATED) != 0
                isGenerated || allowSaved
            }
            if (isFinishing ||
                isDestroyed ||
                filtered.isEmpty() ||
                !org.modafox.browser.passwords.PasswordPrefs.effectiveBuiltInActive(this) ||
                org.modafox.browser.passwords.PasswordRepository.isTemporaryProfile(this, profileId)
            ) {
                onDismiss()
            } else {
                loginSelectRequest?.onDismiss?.invoke()
                loginSelectRequest = org.modafox.browser.passwords.LoginSelectPromptRequest(
                    id = System.nanoTime().toString(),
                    pageUrl = currentUrl(),
                    options = filtered,
                    onSelect = { chosen ->
                        val isGenerated = (chosen.hint and org.mozilla.geckoview.Autocomplete.SelectOption.Hint.GENERATED) != 0
                        if (!isGenerated &&
                            org.modafox.browser.passwords.PasswordPrefs.isRequireAuthToAutofill(this) &&
                            org.modafox.browser.privacy.DeviceAuthGate.isAuthenticationAvailable(this)
                        ) {
                            lifecycleScope.launch {
                                val authResult = org.modafox.browser.privacy.DeviceAuthGate.authenticate(
                                    this@CustomTabActivity,
                                    getString(R.string.passwords_auth_autofill_title),
                                    getString(R.string.passwords_auth_autofill_subtitle)
                                )
                                if (authResult is org.modafox.browser.privacy.AuthGateResult.Success ||
                                    authResult is org.modafox.browser.privacy.AuthGateResult.NotAvailable
                                ) {
                                    onConfirm(chosen)
                                } else {
                                    onDismiss()
                                }
                            }
                        } else {
                            onConfirm(chosen)
                        }
                    },
                    onManagePasswords = {
                        startActivity(Intent(this, org.modafox.browser.passwords.PasswordsActivity::class.java))
                    },
                    onDismiss = onDismiss
                )
            }
        }
        view.creditCardSaveHandler = { options, onConfirm, onDismiss ->
            val profileId = org.modafox.browser.profiles.ActiveProfile.id(this)
            val firstOption = options.firstOrNull()
            val entry = firstOption?.value
            if (isFinishing ||
                isDestroyed ||
                firstOption == null ||
                entry == null ||
                !org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInCards(this) ||
                org.modafox.browser.autofill.AutofillRepository.isTemporaryProfile(this, profileId)
            ) {
                onDismiss()
            } else {
                lifecycleScope.launch {
                    val digits = org.modafox.browser.autofill.AutofillVaultStorage.normalizeCardNumber(entry.number.orEmpty())
                    val existing = if (digits.length >= 12) {
                        org.modafox.browser.autofill.AutofillRepository.listCreditCards(applicationContext, profileId)
                            .firstOrNull { org.modafox.browser.autofill.AutofillVaultStorage.normalizeCardNumber(it.cardNumber) == digits }
                    } else null
                    if (isFinishing || isDestroyed) {
                        onDismiss()
                        return@launch
                    }
                    creditCardSaveRequest?.onDismiss?.invoke()
                    creditCardSaveRequest = org.modafox.browser.autofill.CreditCardSavePromptRequest(
                        id = System.nanoTime().toString(),
                        option = firstOption,
                        isUpdate = existing != null,
                        existingGuid = existing?.guid ?: entry.guid,
                        onConfirm = onConfirm,
                        onDismiss = onDismiss
                    )
                }
            }
        }
        view.creditCardSelectHandler = { options, onConfirm, onDismiss ->
            val profileId = org.modafox.browser.profiles.ActiveProfile.id(this)
            if (isFinishing ||
                isDestroyed ||
                options.isEmpty() ||
                !org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInCards(this) ||
                org.modafox.browser.autofill.AutofillRepository.isTemporaryProfile(this, profileId)
            ) {
                onDismiss()
            } else {
                creditCardSelectRequest?.onDismiss?.invoke()
                creditCardSelectRequest = org.modafox.browser.autofill.CreditCardSelectPromptRequest(
                    id = System.nanoTime().toString(),
                    options = options,
                    onSelect = { chosen ->
                        val guid = chosen.value.guid
                        fun confirmAndTouch() {
                            onConfirm(chosen)
                            if (!guid.isNullOrBlank()) {
                                lifecycleScope.launch {
                                    org.modafox.browser.autofill.AutofillRepository.touchCreditCard(applicationContext, guid, profileId)
                                }
                            }
                        }
                        if (org.modafox.browser.privacy.DeviceAuthGate.isAuthenticationAvailable(this)) {
                            lifecycleScope.launch {
                                val authResult = org.modafox.browser.privacy.DeviceAuthGate.authenticate(
                                    this@CustomTabActivity,
                                    getString(R.string.autofill_card_auth_title),
                                    getString(R.string.autofill_card_auth_subtitle)
                                )
                                if (authResult is org.modafox.browser.privacy.AuthGateResult.Success ||
                                    authResult is org.modafox.browser.privacy.AuthGateResult.NotAvailable
                                ) {
                                    confirmAndTouch()
                                } else {
                                    onDismiss()
                                }
                            }
                        } else {
                            confirmAndTouch()
                        }
                    },
                    onManageCards = {
                        startActivity(Intent(this, org.modafox.browser.autofill.PaymentMethodsActivity::class.java))
                    },
                    onDismiss = onDismiss
                )
            }
        }
        view.addressSaveHandler = { options, onConfirm, onDismiss ->
            val profileId = org.modafox.browser.profiles.ActiveProfile.id(this)
            val firstOption = options.firstOrNull()
            val entry = firstOption?.value
            if (isFinishing ||
                isDestroyed ||
                firstOption == null ||
                entry == null ||
                !org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInAddresses(this) ||
                org.modafox.browser.autofill.AutofillRepository.isTemporaryProfile(this, profileId)
            ) {
                onDismiss()
            } else {
                lifecycleScope.launch {
                    val draft = org.modafox.browser.autofill.AutofillRepository.draftFromGecko(entry)
                    val street = draft.streetAddress.trim().lowercase()
                    val existing = if (street.isNotBlank()) {
                        org.modafox.browser.autofill.AutofillRepository.listAddresses(applicationContext, profileId)
                            .firstOrNull { it.streetAddress.trim().lowercase() == street }
                    } else null
                    if (isFinishing || isDestroyed) {
                        onDismiss()
                        return@launch
                    }
                    addressSaveRequest?.onDismiss?.invoke()
                    addressSaveRequest = org.modafox.browser.autofill.AddressSavePromptRequest(
                        id = System.nanoTime().toString(),
                        option = firstOption,
                        isUpdate = existing != null,
                        existingGuid = existing?.guid ?: entry.guid,
                        onConfirm = onConfirm,
                        onDismiss = onDismiss
                    )
                }
            }
        }
        view.addressSelectHandler = { options, onConfirm, onDismiss ->
            val profileId = org.modafox.browser.profiles.ActiveProfile.id(this)
            if (isFinishing ||
                isDestroyed ||
                options.isEmpty() ||
                !org.modafox.browser.autofill.AutofillPrefs.shouldEnableBuiltInAddresses(this) ||
                org.modafox.browser.autofill.AutofillRepository.isTemporaryProfile(this, profileId)
            ) {
                onDismiss()
            } else {
                addressSelectRequest?.onDismiss?.invoke()
                addressSelectRequest = org.modafox.browser.autofill.AddressSelectPromptRequest(
                    id = System.nanoTime().toString(),
                    options = options,
                    onSelect = { chosen ->
                        onConfirm(chosen)
                        val guid = chosen.value.guid
                        if (!guid.isNullOrBlank()) {
                            lifecycleScope.launch {
                                org.modafox.browser.autofill.AutofillRepository.touchAddress(applicationContext, guid, profileId)
                            }
                        }
                    },
                    onManageAddresses = {
                        startActivity(Intent(this, org.modafox.browser.autofill.AddressesActivity::class.java))
                    },
                    onDismiss = onDismiss
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        webView?.let { view ->
            org.modafox.browser.browser.webview.ModaFoxAutofill.apply(
                view,
                isIncognito = false,
                enabled = org.modafox.browser.passwords.PasswordPrefs.effectiveExternalActive(this)
            )
            ModaFoxGecko.applyPasswordPrefs(this)
            view.onResume()
            val prev = org.modafox.browser.extensions.ModaFoxExtensions.activeSessionOrNull()
            if (prev !== view.session) previousActiveExtSession = prev
            org.modafox.browser.extensions.ModaFoxExtensions.setActiveSession(view.session)
        }
    }

    override fun onPause() {
        webView?.let { view ->
            if (org.modafox.browser.extensions.ModaFoxExtensions.activeSessionOrNull() === view.session) {
                val restore = previousActiveExtSession?.takeIf { it.isOpen }
                org.modafox.browser.extensions.ModaFoxExtensions.setActiveSession(restore)
            }
            view.onPause()
        }
        super.onPause()
    }

    override fun onDestroy() {
        previousActiveExtSession = null
        jsDialogRequest?.cancel()
        openInAppRequest?.onReplaced?.invoke()
        openInAppRequest = null
        loginSaveRequest?.onDismiss?.invoke()
        loginSaveRequest = null
        loginSelectRequest?.onDismiss?.invoke()
        loginSelectRequest = null
        creditCardSaveRequest?.onDismiss?.invoke()
        creditCardSaveRequest = null
        creditCardSelectRequest?.onDismiss?.invoke()
        creditCardSelectRequest = null
        addressSaveRequest?.onDismiss?.invoke()
        addressSaveRequest = null
        addressSelectRequest?.onDismiss?.invoke()
        addressSelectRequest = null
        filePathCallback?.onReceiveValue(null)
        webView?.destroy()
        webView = null
        super.onDestroy()
    }
}

@Composable
private fun CustomTabBar(
    title: String,
    url: String,
    isDesktopMode: Boolean,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDesktopMode: () -> Unit,
    onOpenInModaFox: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val host = remember(url) { runCatching { Uri.parse(url).host }.getOrNull().orEmpty() }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = colors.iconTint)
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                text = title.ifEmpty { host },
                color = colors.onSurface,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = host,
                color = colors.secondaryText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.shortcut_manager_more_options), tint = colors.iconTint)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = PopupShape,
                containerColor = colors.popupBackground
            ) {
                ListMenuItem(Icons.Filled.Share, stringResource(R.string.download_menu_share), checked = false) {
                    menuOpen = false; onShare()
                }
                ListMenuItem(Icons.Filled.ContentCopy, stringResource(R.string.downloads_sheet_copy_link), checked = false) {
                    menuOpen = false; onCopy()
                }
                ListMenuItem(Icons.Filled.DesktopWindows, stringResource(R.string.desktop_mode), checked = isDesktopMode) {
                    menuOpen = false; onDesktopMode()
                }
                ListMenuItem(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.custom_tab_open_in_modafox), checked = false) {
                    menuOpen = false; onOpenInModaFox()
                }
            }
        }
    }
}
