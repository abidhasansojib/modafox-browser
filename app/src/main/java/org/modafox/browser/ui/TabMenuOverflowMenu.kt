package org.modafox.browser.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.modafox.browser.R
import org.modafox.browser.ui.listscreen.ListMenuItem
import org.modafox.browser.ui.listscreen.PopupShape
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun TabMenuOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onCloseAllTabs: (() -> Unit)? = null,
    onSelectTabs: (() -> Unit)? = null,
    showProfileTab: Boolean = false,
    onNewProfileTab: () -> Unit = {},
    onNewTabGroup: (() -> Unit)? = null,
    onSortTabs: (() -> Unit)? = null,
    onGroupBySite: (() -> Unit)? = null,
    onRecentlyClosed: (() -> Unit)? = null,
    onSuspendBackgroundTabs: (() -> Unit)? = null
) {
    val colors = LocalModaFoxColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = PopupShape,
        containerColor = colors.popupBackground,
        border = BorderStroke(1.dp, colors.popupStroke)
    ) {
        ListMenuItem(Icons.Filled.Add, stringResource(R.string.new_tab), checked = false) {
            onDismiss(); onNewTab()
        }
        ListMenuItem(org.modafox.browser.ui.IncognitoIcon, stringResource(R.string.new_incognito_tab), checked = false) {
            onDismiss(); onNewIncognitoTab()
        }
        if (showProfileTab) {
            ListMenuItem(androidx.compose.material.icons.Icons.Filled.AccountCircle, stringResource(R.string.profiles_switch), checked = false) {
                onDismiss(); onNewProfileTab()
            }
        }
        if (onNewTabGroup != null) {
            ListMenuItem(Icons.Filled.CreateNewFolder, stringResource(R.string.tab_group_new), checked = false) {
                onDismiss(); onNewTabGroup()
            }
        }
        onCloseAllTabs?.let { action ->
            ListMenuItem(Icons.Filled.Close, stringResource(R.string.tab_menu_close_all_tabs), checked = false) {
                onDismiss(); action()
            }
        }
        onSortTabs?.let { action ->
            ListMenuItem(Icons.AutoMirrored.Filled.Sort, stringResource(R.string.tab_menu_sort_tabs), checked = false) {
                onDismiss(); action()
            }
        }
        onGroupBySite?.let { action ->
            ListMenuItem(Icons.Filled.Language, stringResource(R.string.tab_menu_group_by_site), checked = false) {
                onDismiss(); action()
            }
        }
        onRecentlyClosed?.let { action ->
            ListMenuItem(Icons.Filled.History, stringResource(R.string.tab_menu_recently_closed), checked = false) {
                onDismiss(); action()
            }
        }
        onSuspendBackgroundTabs?.let { action ->
            ListMenuItem(Icons.Outlined.Bedtime, stringResource(R.string.tab_menu_suspend_background), checked = false) {
                onDismiss(); action()
            }
        }
        onSelectTabs?.let { action ->
            ListMenuItem(Icons.Filled.SelectAll, stringResource(R.string.tab_menu_select_mode_desc), checked = false) {
                onDismiss(); action()
            }
        }
    }
}

@Composable
fun TabSelectionOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSuspendSelected: (() -> Unit)? = null,
    onDeleteSelected: (() -> Unit)? = null
) {
    val colors = LocalModaFoxColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = PopupShape,
        containerColor = colors.popupBackground,
        border = BorderStroke(1.dp, colors.popupStroke)
    ) {
        ListMenuItem(Icons.Filled.SelectAll, stringResource(R.string.tab_menu_select_all), checked = false) {
            onDismiss(); onSelectAll()
        }
        ListMenuItem(Icons.Filled.SwapHoriz, stringResource(R.string.tab_menu_invert_selection), checked = false) {
            onDismiss(); onInvertSelection()
        }
        onSuspendSelected?.let { action ->
            ListMenuItem(Icons.Outlined.Bedtime, stringResource(R.string.tab_menu_suspend_selected), checked = false) {
                onDismiss(); action()
            }
        }
        onDeleteSelected?.let { action ->
            ListMenuItem(Icons.Filled.Delete, stringResource(R.string.tab_menu_delete_selected), checked = false) {
                onDismiss(); action()
            }
        }
    }
}
