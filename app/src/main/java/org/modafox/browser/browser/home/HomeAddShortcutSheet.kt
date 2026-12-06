package org.modafox.browser.browser.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.ui.ModaFoxDialogStatusBarEffect
import org.modafox.browser.ui.ModaFoxSheetWindowInsets
import org.modafox.browser.ui.rememberModaFoxBottomSheetState
import org.modafox.browser.ui.rememberModaFoxFavicon
import org.modafox.browser.ui.theme.LocalModaFoxColors

private const val MAX_VISIBLE_POPULAR_SITES = 8

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAddShortcutSheet(
    pinnedHosts: Set<String>,
    pinnedActionKeys: Set<String> = emptySet(),
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit,
    onAddWebsite: () -> Unit,
    onAddAction: (String) -> Unit = {},
    onAddPopularSite: (PopularShortcutSite) -> Unit
) {
    val colors = LocalModaFoxColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModaFoxBottomSheetState(skipPartiallyExpanded = true)

    val availableActions = androidx.compose.runtime.remember(pinnedActionKeys) {
        HOMEPAGE_ALL_ACTIONS.filter { it !in pinnedActionKeys }
    }

    // Dynamically pull the highest-ranked unpinned sites from the embedded 2,000+ domain manifest
    val availablePopularSites by produceState(
        initialValue = PopularSitesProvider.getCachedTopSites(MAX_VISIBLE_POPULAR_SITES, pinnedHosts),
        pinnedHosts
    ) {
        value = PopularSitesProvider.getTopSites(
            context = context,
            limit = MAX_VISIBLE_POPULAR_SITES,
            excludedHosts = pinnedHosts
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { ModaFoxSheetWindowInsets },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.background,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.secondaryText.copy(alpha = 0.45f))
        }
    ) {
        ModaFoxDialogStatusBarEffect(hideStatusBar, hideSystemNavigation)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.home_add_to_homepage),
                color = colors.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 18.dp)
            )

            // "Add website" full-width rounded card pill
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onDismiss()
                    onAddWebsite()
                },
                color = colors.cardBackground,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = colors.onSurface.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.home_add_website),
                        color = colors.onSurface,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (availableActions.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))

                Surface(
                    color = colors.cardBackground,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_quick_shortcuts),
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 16.dp)
                        )

                        availableActions.chunked(4).forEachIndexed { rowIndex, rowActions ->
                            if (rowIndex > 0) Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowActions.forEach { actionKey ->
                                    QuickShortcutGridCell(
                                        actionKey = actionKey,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onAddAction(actionKey)
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(4 - rowActions.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            if (availablePopularSites.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))

                // "Popular sites" card container with 4-column grid of unpinned suggestions
                Surface(
                    color = colors.cardBackground,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_popular_sites),
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 16.dp)
                        )

                        availablePopularSites.chunked(4).forEachIndexed { rowIndex, rowSites ->
                            if (rowIndex > 0) Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowSites.forEach { site ->
                                    PopularSiteGridCell(
                                        site = site,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onAddPopularSite(site)
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(4 - rowSites.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutGridCell(
    actionKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalModaFoxColors.current
    val label = stringResource(homepageActionLabel(actionKey))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.BottomEnd,
            modifier = Modifier.size(60.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.background,
                border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.65f)),
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = homepageActionIcon(actionKey),
                        contentDescription = null,
                        tint = colors.onSurface.copy(alpha = 0.9f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .border(1.5.dp, colors.cardBackground, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = label,
            color = colors.onSurface.copy(alpha = 0.9f),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PopularSiteGridCell(
    site: PopularShortcutSite,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalModaFoxColors.current
    val favicon = rememberModaFoxFavicon(site.url)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.BottomEnd,
            modifier = Modifier.size(60.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.background,
                border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.65f)),
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (favicon != null) {
                        Image(
                            bitmap = favicon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                    } else {
                        Text(
                            text = site.title.take(1).uppercase(),
                            color = site.accent,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Overlapping + badge on bottom-right corner
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .border(1.5.dp, colors.cardBackground, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = colors.onSurface,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = site.title,
            color = colors.onSurface.copy(alpha = 0.9f),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
