package org.modafox.browser.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import androidx.preference.PreferenceManager
import org.modafox.browser.BrandConfig
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.Executors

object DocumentViewer {

    private val client = OkHttpClient()
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    const val PRIVACY_POLICY_URL = BrandConfig.PRIVACY_POLICY_RAW_URL
    const val TERMS_URL = BrandConfig.TERMS_RAW_URL
    const val CHANGELOG_URL = BrandConfig.CHANGELOG_RAW_URL
    const val ATTRIBUTION_URL = BrandConfig.ATTRIBUTION_RAW_URL

    private fun Context.findActivity(): Activity? {
        var ctx = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun show(context: Context, title: String, url: String) {
        val host = context.findActivity() as? OverlayHostActivity ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)
        val state = DocumentViewerUiState()

        host.overlayContent = {
            ModaFoxComposeTheme(theme = theme) {
                DocumentViewerDialog(
                    title = title,
                    state = state,
                    hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
                    onDismiss = { host.overlayContent = null }
                )
            }
        }

        executor.submit {
            try {
                val request = Request.Builder().url(url).build()
                val markdown = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw Exception("HTTP ${response.code}")
                    response.body.string()
                }
                mainHandler.post {
                    state.markdown = markdown
                    state.isLoading = false
                }
            } catch (_: Exception) {
                mainHandler.post {
                    state.isError = true
                    state.isLoading = false
                }
            }
        }
    }
}
