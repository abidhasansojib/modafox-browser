package org.modafox.browser.settings.toolbarcustomization

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import org.modafox.browser.R
import org.modafox.browser.base.ModaFoxActivity
import org.modafox.browser.browser.toolbar.ToolbarCustomizationStore
import org.modafox.browser.ui.listscreen.ConfirmDialogConfig
import org.modafox.browser.ui.listscreen.ConfirmDialogHost
import org.modafox.browser.ui.rememberMaxContentWidth
import org.modafox.browser.ui.theme.ModaFoxComposeTheme

class ToolbarCustomizationActivity : ModaFoxActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = prefs.getString("app_theme", "system") ?: "system"
        val hideStatusBar = prefs.getBoolean("hide_status_bar", false)
        val hideSystemNavigation = prefs.getBoolean("hide_system_navigation", false)
        val uiState = ToolbarCustomizationUiState(ToolbarCustomizationStore.read(prefs))

        setContent {
            ModaFoxComposeTheme(theme = theme) {
                val maxContentWidth = rememberMaxContentWidth(this)
                var confirm by remember { mutableStateOf<ConfirmDialogConfig?>(null) }

                Box {
                    ToolbarCustomizationScreen(
                        state = uiState,
                        maxContentWidth = maxContentWidth,
                        onExit = { finish() },
                        onChanged = { ToolbarCustomizationStore.write(prefs, uiState.toLayout()) },
                        onResetClick = {
                            confirm = ConfirmDialogConfig(
                                title = getString(R.string.toolbar_customization_reset_confirm_title),
                                message = getString(R.string.toolbar_customization_reset_confirm_message),
                                negativeLabel = getString(R.string.action_cancel),
                                positiveLabel = getString(R.string.menu_customization_reset_action),
                                onPositive = {
                                    ToolbarCustomizationStore.reset(prefs)
                                    uiState.load(ToolbarCustomizationStore.read(prefs))
                                }
                            )
                        }
                    )

                    ConfirmDialogHost(confirm, hideStatusBar, hideSystemNavigation) { confirm = null }
                }
            }
        }
    }
}
