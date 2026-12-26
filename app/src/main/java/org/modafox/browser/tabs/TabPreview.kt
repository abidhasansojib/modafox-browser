package org.modafox.browser.tabs

import androidx.compose.runtime.Immutable
import org.modafox.browser.media.TabAudioState

@Immutable
data class TabPreview(
    val id: String,
    val title: String,
    val url: String,
    val isIncognito: Boolean,
    val profileId: String = "default",
    val audio: TabAudioState? = null,
    val groupId: String? = null,
    val isPinned: Boolean = false,
    val isSuspended: Boolean = false
)
