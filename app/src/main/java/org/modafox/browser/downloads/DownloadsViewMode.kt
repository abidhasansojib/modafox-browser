package org.modafox.browser.downloads

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.settings.downloads.DownloadSettingsKeys
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxRadioButton
import org.modafox.browser.ui.theme.LocalModaFoxColors

enum class LibraryViewMode(val key: String, val label: Int) {
    GRID("grid", R.string.downloads_view_mode_grid),
    LIST("list", R.string.downloads_view_mode_list),
    LIST_COMPACT("list_compact", R.string.downloads_view_mode_list_compact),
    LIST_NO_IMAGE("list_no_image", R.string.downloads_view_mode_list_no_image);

    val isGrid: Boolean get() = this == GRID

    companion object {
        val Default = LIST_COMPACT

        fun fromKey(key: String?): LibraryViewMode = when (key) {
            "grid", "grid_small", "grid_extra_small" -> GRID
            "list_big", "list_large", "list", "list_small", "list_extra_small" -> LIST
            "list_compact" -> LIST_COMPACT
            "list_no_image" -> LIST_NO_IMAGE
            else -> Default
        }
    }
}

internal object LibraryViewModeStore {
    fun load(prefs: SharedPreferences): LibraryViewMode {
        prefs.getString(DownloadSettingsKeys.PREF_LIBRARY_VIEW_MODE, null)?.let { return LibraryViewMode.fromKey(it) }
        if (prefs.contains(DownloadSettingsKeys.PREF_LIBRARY_GRID)) {
            return if (prefs.getBoolean(DownloadSettingsKeys.PREF_LIBRARY_GRID, false)) LibraryViewMode.GRID else LibraryViewMode.LIST
        }
        return LibraryViewMode.Default
    }

    fun save(prefs: SharedPreferences, mode: LibraryViewMode) {
        prefs.edit().putString(DownloadSettingsKeys.PREF_LIBRARY_VIEW_MODE, mode.key).apply()
    }
}

@Composable
internal fun LibraryViewModeDialog(
    current: LibraryViewMode,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit,
    onSelect: (LibraryViewMode) -> Unit
) {
    val colors = LocalModaFoxColors.current
    ModaFoxDialog(
        title = stringResource(R.string.downloads_view_mode),
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss
    ) {
        LibraryViewMode.entries.forEach { mode ->
            val selected = mode == current
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) colors.primary.copy(alpha = 0.10f) else Color.Transparent)
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModaFoxRadioButton(selected = selected)
                Text(
                    stringResource(mode.label),
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}
