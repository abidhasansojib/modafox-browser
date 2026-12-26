package org.modafox.browser.profiles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.sync.SyncAccountManager
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxDialogActionFooter
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun ProfilePickerDialog(
    profiles: List<BrowserProfile>,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onPick: (String) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.profiles_picker_title),
    selectedId: String? = null
) {
    val context = LocalContext.current
    val syncRevision by SyncAccountManager.summaryRevision.collectAsState()
    val defaultName = stringResource(R.string.profiles_default_name)

    ModaFoxDialog(
        title = title,
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            ModaFoxDialogActionFooter(
                onCancel = onDismiss,
                positiveLabel = stringResource(R.string.profiles_picker_manage),
                onPositive = onManage
            )
        }
    ) {
        val defaultSync = remember(syncRevision) {
            SyncAccountManager.profileSummary(context, WebProfiles.DEFAULT_ID)
        }
        val defaultDisplayName = resolveProfileDisplayName(defaultName, null, defaultSync)
        val defaultSubtitle = when {
            defaultSync.isSignedIn && !defaultSync.displayName.isNullOrBlank() && !defaultSync.email.isNullOrBlank() ->
                stringResource(R.string.sync_profile_default_synced_badge, defaultSync.email)
            defaultSync.isSignedIn && !defaultSync.email.isNullOrBlank() -> defaultSync.email
            else -> null
        }
        PickerRow(
            name = defaultDisplayName,
            subtitle = defaultSubtitle,
            color = ProfileRepository.defaultColor,
            avatarUrl = defaultSync.customAvatarUrl,
            showColorRing = false,
            selected = selectedId == WebProfiles.DEFAULT_ID
        ) { onPick(WebProfiles.DEFAULT_ID) }

        profiles.forEach { profile ->
            val profileSync = remember(profile.id, syncRevision) {
                SyncAccountManager.profileSummary(context, profile.id)
            }
            val subtitle = when {
                profile.temporary -> stringResource(R.string.profiles_temporary_label)
                profileSync.isSignedIn && !profileSync.email.isNullOrBlank() -> profileSync.email
                else -> null
            }
            PickerRow(
                name = profile.name,
                subtitle = subtitle,
                color = profile.color,
                avatarUrl = profileSync.customAvatarUrl,
                showColorRing = true,
                selected = selectedId == profile.id
            ) { onPick(profile.id) }
        }
    }
}

@Composable
private fun PickerRow(
    name: String,
    subtitle: String?,
    color: Int,
    avatarUrl: String?,
    showColorRing: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(name, color, 36, avatarUrl = avatarUrl, showColorRing = showColorRing)
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                name,
                color = colors.onSurface,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = colors.secondaryText,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.padding(start = 8.dp).size(20.dp)
            )
        }
    }
}
