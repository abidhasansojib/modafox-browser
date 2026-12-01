package org.modafox.browser.settings.find

import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.preference.PreferenceManager
import androidx.compose.ui.res.stringResource
import org.modafox.browser.R
import org.modafox.browser.browser.find.PREF_FIND_ADDRESS_BAR_SUGGESTION
import org.modafox.browser.browser.find.PREF_FIND_BAR_TOP
import org.modafox.browser.browser.find.PREF_FIND_DIM_PAGE
import org.modafox.browser.browser.find.PREF_FIND_RECENT
import org.modafox.browser.browser.find.PREF_FIND_REMEMBER_OPTIONS
import org.modafox.browser.browser.find.PREF_FIND_SAVE_RECENT
import org.modafox.browser.browser.find.PREF_FIND_SCROLL_MARKERS
import org.modafox.browser.settings.SettingsActivity
import org.modafox.browser.settings.common.RowDivider
import org.modafox.browser.settings.common.SettingsRow
import org.modafox.browser.settings.common.SettingsScreenScaffold
import org.modafox.browser.settings.common.SettingsSection
import org.modafox.browser.settings.common.SettingsSectionLabel
import org.modafox.browser.ui.ModaFoxSwitch
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun FindSettingsPane(activity: SettingsActivity) {
    val colors = LocalModaFoxColors.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(activity) }
    var barTop by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_BAR_TOP, false)) }
    var dimPage by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_DIM_PAGE, false)) }
    var scrollMarkers by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_SCROLL_MARKERS, true)) }
    var rememberOptions by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_REMEMBER_OPTIONS, true)) }
    var addressBarSuggestion by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_ADDRESS_BAR_SUGGESTION, true)) }
    var saveRecent by remember { mutableStateOf(prefs.getBoolean(PREF_FIND_SAVE_RECENT, true)) }
    val clearedMessage = stringResource(R.string.find_recent_cleared)

    SettingsScreenScaffold {
        SettingsSectionLabel(stringResource(R.string.find_section_bar))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.VerticalAlignTop,
                title = stringResource(R.string.find_bar_top_title),
                summary = stringResource(R.string.find_bar_top_summary),
                colors = colors,
                onClick = {
                    barTop = !barTop
                    prefs.edit().putBoolean(PREF_FIND_BAR_TOP, barTop).apply()
                },
                trailing = { ModaFoxSwitch(checked = barTop) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Contrast,
                title = stringResource(R.string.find_dim_page_title),
                summary = stringResource(R.string.find_dim_page_summary),
                colors = colors,
                onClick = {
                    dimPage = !dimPage
                    prefs.edit().putBoolean(PREF_FIND_DIM_PAGE, dimPage).apply()
                },
                trailing = { ModaFoxSwitch(checked = dimPage) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.LinearScale,
                title = stringResource(R.string.find_scroll_markers_title),
                summary = stringResource(R.string.find_scroll_markers_summary),
                colors = colors,
                onClick = {
                    scrollMarkers = !scrollMarkers
                    prefs.edit().putBoolean(PREF_FIND_SCROLL_MARKERS, scrollMarkers).apply()
                },
                trailing = { ModaFoxSwitch(checked = scrollMarkers) }
            )
        }

        SettingsSectionLabel(stringResource(R.string.find_section_search))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.Restore,
                title = stringResource(R.string.find_remember_options_title),
                summary = stringResource(R.string.find_remember_options_summary),
                colors = colors,
                onClick = {
                    rememberOptions = !rememberOptions
                    prefs.edit().putBoolean(PREF_FIND_REMEMBER_OPTIONS, rememberOptions).apply()
                },
                trailing = { ModaFoxSwitch(checked = rememberOptions) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.Search,
                title = stringResource(R.string.find_address_bar_title),
                summary = stringResource(R.string.find_address_bar_summary),
                colors = colors,
                onClick = {
                    addressBarSuggestion = !addressBarSuggestion
                    prefs.edit().putBoolean(PREF_FIND_ADDRESS_BAR_SUGGESTION, addressBarSuggestion).apply()
                },
                trailing = { ModaFoxSwitch(checked = addressBarSuggestion) }
            )
        }

        SettingsSectionLabel(stringResource(R.string.find_section_history))
        SettingsSection(colors.cardBackground) {
            SettingsRow(
                icon = Icons.Filled.History,
                title = stringResource(R.string.find_save_recent_title),
                summary = stringResource(R.string.find_save_recent_summary),
                colors = colors,
                onClick = {
                    saveRecent = !saveRecent
                    prefs.edit().putBoolean(PREF_FIND_SAVE_RECENT, saveRecent).apply()
                },
                trailing = { ModaFoxSwitch(checked = saveRecent) }
            )
            RowDivider(colors.divider)
            SettingsRow(
                icon = Icons.Filled.DeleteSweep,
                title = stringResource(R.string.find_clear_recent_title),
                summary = stringResource(R.string.find_clear_recent_summary),
                colors = colors,
                onClick = {
                    prefs.edit().remove(PREF_FIND_RECENT).apply()
                    Toast.makeText(activity, clearedMessage, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
