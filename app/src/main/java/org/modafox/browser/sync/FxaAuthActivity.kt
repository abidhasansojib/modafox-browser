package org.modafox.browser.sync

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import org.modafox.browser.R
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.modafox.browser.profiles.ActiveProfile
import org.modafox.browser.profiles.WebProfiles
import org.modafox.browser.ui.theme.LocalModaFoxColors
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import org.modafox.browser.util.runQuietly
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension

class FxaAuthActivity : ModaFoxActivity() {

    private var geckoSession: GeckoSession? = null
    private var geckoView: GeckoView? = null
    private var webChannelExtension: WebExtension? = null
    private var canGoBack by mutableStateOf(false)
    private var loadProgress by mutableIntStateOf(0)
    private var isLoading by mutableStateOf(true)
    private var pageTitle by mutableStateOf("")
    private var authCompleted = false
    private var authCompleting = false
    private var allowedOrigin: String = DEFAULT_FXA_ORIGIN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val authUrl = intent.getStringExtra(EXTRA_AUTH_URL)?.takeIf { it.isNotBlank() }
        if (authUrl == null) {
            finish()
            return
        }
        allowedOrigin = intent.getStringExtra(EXTRA_ALLOWED_ORIGIN)
            ?.trim()
            ?.trimEnd('/')
            ?.takeIf { it.isNotEmpty() }
            ?: SyncAccountManager.effectiveContentOrigin(this)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        pageTitle = getString(R.string.sync_title)

        ModaFoxGecko.init(this)
        val session = createAuthSession()
        geckoSession = session
        session.open(ModaFoxGecko.runtime)

        installWebChannelAndLoad(session, authUrl)

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val colors = LocalModaFoxColors.current
                BackHandler {
                    val s = geckoSession
                    if (canGoBack && s != null) {
                        s.goBack()
                    } else {
                        cancelAndFinish()
                    }
                }

                Surface(color = colors.background, modifier = Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        Surface(color = colors.background, modifier = Modifier.statusBarsPadding()) {
                            Column {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { cancelAndFinish() }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.action_close),
                                            tint = colors.onSurface
                                        )
                                    }
                                    Text(
                                        text = pageTitle.ifBlank { stringResource(R.string.sync_title) },
                                        color = colors.onSurface,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                    )
                                }
                                if (isLoading) {
                                    LinearProgressIndicator(
                                        progress = { (loadProgress.coerceIn(5, 100)) / 100f },
                                        color = colors.primary,
                                        trackColor = colors.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                    )
                                }
                            }
                        }

                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            AndroidView(
                                factory = { ctx ->
                                    GeckoView(ctx).apply {
                                        geckoView = this
                                        setSession(session)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    private fun createAuthSession(): GeckoSession {
        val profileId = ActiveProfile.id(this)
        val settingsBuilder = GeckoSessionSettings.Builder()
            .usePrivateMode(false)
            .userAgentOverride(ModaFoxGecko.defaultUserAgent())
        if (profileId != WebProfiles.DEFAULT_ID) {
            settingsBuilder.contextId(profileId)
        }
        val settings = settingsBuilder.build()
        return GeckoSession(settings).apply {
            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    if (!title.isNullOrBlank()) pageTitle = title
                }
            }
            progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    isLoading = true
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    isLoading = false
                }

                override fun onProgressChange(session: GeckoSession, progressValue: Int) {
                    loadProgress = progressValue
                }
            }
            navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onCanGoBack(session: GeckoSession, canGoBackValue: Boolean) {
                    canGoBack = canGoBackValue
                }

                override fun onLoadRequest(
                    session: GeckoSession,
                    request: GeckoSession.NavigationDelegate.LoadRequest
                ): GeckoResult<AllowOrDeny> {
                    val uri = request.uri
                    if (uri.startsWith(SyncAccountManager.REDIRECT_URI)) {
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }
            }
        }
    }

    private fun installWebChannelAndLoad(session: GeckoSession, authUrl: String) {
        val controller = ModaFoxGecko.runtime.webExtensionController
        controller.ensureBuiltIn(FXA_EXT_URI, FXA_EXT_ID).accept(
            { ext ->
                if (ext == null || isFinishing || isDestroyed) return@accept
                webChannelExtension = ext
                val isCustomOrigin = !isSameOrigin(allowedOrigin, DEFAULT_FXA_ORIGIN)
                var urlLoaded = false
                fun loadAuthUrlOnce() {
                    if (urlLoaded || isFinishing || isDestroyed) return
                    urlLoaded = true
                    session.loadUri(authUrl)
                }
                val bgDelegate = object : WebExtension.MessageDelegate {
                    override fun onConnect(port: WebExtension.Port) {
                        if (isCustomOrigin) {
                            port.setDelegate(object : WebExtension.PortDelegate {
                                override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                    loadAuthUrlOnce()
                                }
                            })
                            runQuietly {
                                port.postMessage(
                                    JSONObject()
                                        .put("type", "overrideFxAServer")
                                        .put("url", allowedOrigin)
                                )
                            }
                        }
                    }
                }
                ext.setMessageDelegate(bgDelegate, BG_NATIVE_APP)

                val contentDelegate = object : WebExtension.MessageDelegate {
                    override fun onConnect(port: WebExtension.Port) {
                        val senderOrigin = port.sender.url
                        if (senderOrigin.isNotEmpty() && !isSameOrigin(senderOrigin, allowedOrigin)) {
                            Log.w(TAG, "WebChannel origin mismatch: $senderOrigin != $allowedOrigin")
                            runQuietly { port.disconnect() }
                            return
                        }
                        port.setDelegate(object : WebExtension.PortDelegate {
                            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                val json = message as? JSONObject ?: return
                                val cmd = json.optJSONObject("message")?.optString("command", "")
                                if (cmd == "fxaccounts:oauth_login") {
                                    authCompleting = true
                                }
                                lifecycleScope.launch {
                                    val reply = SyncAccountManager.handleWebChannelMessage(
                                        context = applicationContext,
                                        rawMessage = json,
                                        onAuthCompleted = {
                                            authCompleted = true
                                            authCompleting = false
                                            lifecycleScope.launch(Dispatchers.Main) {
                                                setResult(RESULT_OK)
                                                finish()
                                            }
                                        },
                                        onAuthFailed = { err ->
                                            Log.e(TAG, "WebChannel auth failed: $err")
                                            authCompleting = false
                                            lifecycleScope.launch(Dispatchers.Main) {
                                                Toast.makeText(this@FxaAuthActivity, err, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    )
                                    if (reply != null) {
                                        withContext(Dispatchers.Main) {
                                            runQuietly { port.postMessage(reply) }
                                        }
                                    }
                                }
                            }
                        })
                    }
                }
                session.webExtensionController.setMessageDelegate(ext, contentDelegate, CONTENT_NATIVE_APP)
                if (isCustomOrigin) {
                    window.decorView.postDelayed({ loadAuthUrlOnce() }, 1500L)
                } else {
                    loadAuthUrlOnce()
                }
            },
            { err ->
                Log.e(TAG, "Failed to install fxa-webchannel extension", err)
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(this, R.string.sync_error_generic, Toast.LENGTH_LONG).show()
                    cancelAndFinish()
                }
            }
        )
    }

    private fun cancelAndFinish() {
        if (!authCompleted && !authCompleting) {
            SyncAccountManager.cancelAuthFlow()
        }
        setResult(RESULT_CANCELED)
        finish()
    }

    override fun onDestroy() {
        if (!authCompleted && !authCompleting && isFinishing) {
            SyncAccountManager.cancelAuthFlow()
        }
        val session = geckoSession
        val ext = webChannelExtension
        if (ext != null) {
            runQuietly { ext.setMessageDelegate(null, BG_NATIVE_APP) }
            if (session != null) {
                runQuietly { session.webExtensionController.setMessageDelegate(ext, null, CONTENT_NATIVE_APP) }
            }
        }
        webChannelExtension = null
        runQuietly { geckoView?.releaseSession() }
        runQuietly { session?.close() }
        geckoSession = null
        geckoView = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ModaFoxSync"
        private const val FXA_EXT_ID = "fxa-webchannel@modafox.org"
        private const val FXA_EXT_URI = "resource://android/assets/fxa-webchannel/"
        private const val CONTENT_NATIVE_APP = "modafoxFxaWebchannel"
        private const val BG_NATIVE_APP = "modafoxFxaWebchannelBg"
        private const val DEFAULT_FXA_ORIGIN = "https://accounts.firefox.com"
        private const val EXTRA_AUTH_URL = "extra_auth_url"
        private const val EXTRA_ALLOWED_ORIGIN = "extra_allowed_origin"

        fun createIntent(context: Context, authUrl: String, allowedOrigin: String): Intent =
            Intent(context, FxaAuthActivity::class.java)
                .putExtra(EXTRA_AUTH_URL, authUrl)
                .putExtra(EXTRA_ALLOWED_ORIGIN, allowedOrigin)

        private fun isSameOrigin(urlA: String, urlB: String): Boolean {
            val a = urlA.toHttpUrlOrNull() ?: return false
            val b = urlB.toHttpUrlOrNull() ?: return false
            return a.scheme == b.scheme && a.host.equals(b.host, ignoreCase = true) && a.port == b.port
        }
    }
}
