package org.modafox.browser.bookmarks

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.material3.SnackbarHostState
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.ui.ModaFoxSnackbarHost
import org.modafox.browser.ui.SnackbarHostActivity
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.theme.ModaFoxComposeTheme

class BookmarksActivity : ModaFoxActivity(), SnackbarHostActivity {

    override val snackbarHostState = SnackbarHostState()
    private lateinit var uiState: BookmarksUiState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        uiState = BookmarksUiState()
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this)

                BookmarksPageContent(
                    host = this,
                    uiState = uiState,
                    maxContentWidth = maxContentWidth,
                    hideStatusBar = hideStatusBar,
                    hideSystemNavigation = hideSystemNavigation,
                    embeddedInTab = false,
                    onExit = { finish() },
                    onOpenUrls = { urls, target, _ ->
                        val clean = urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        if (clean.isNotEmpty()) {
                            startActivity(MainActivity.createOpenUrlsIntent(this, clean, target))
                            finish()
                        }
                    }
                )

                ModaFoxSnackbarHost(hostState = snackbarHostState)
            }
        }
    }
}
