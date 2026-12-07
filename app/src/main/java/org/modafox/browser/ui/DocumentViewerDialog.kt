package org.modafox.browser.ui

import android.util.TypedValue
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.core.MarkwonTheme
import org.modafox.browser.R
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
private fun DocumentViewerContent(
    state: DocumentViewerUiState,
    onRetry: () -> Unit,
    onOpenExternal: (() -> Unit)?
) {
    val colors = LocalModaFoxColors.current
    val context = LocalContext.current
    val density = LocalDensity.current

    when {
        state.isLoading -> Box(
            Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = colors.primary,
                trackColor = colors.surfaceVariant,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp)
            )
        }

        state.isError -> Box(
            Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.colorError.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = colors.colorError,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.document_viewer_error),
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onRetry,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = stringResource(R.string.downloads_action_retry),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (onOpenExternal != null) {
                        FilledTonalButton(
                            onClick = onOpenExternal,
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.cardBackground,
                                contentColor = colors.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.update_dialog_view_github),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        else -> {
            val onSurfaceArgb = colors.onSurface.toArgb()
            val linkArgb = colors.primary.toArgb()
            val dividerArgb = colors.divider.toArgb()
            val codeBgArgb = colors.surfaceVariant.toArgb()
            val codeBlockMarginPx = with(density) { 12.dp.roundToPx() }
            val headingBreakPx = with(density) { 1.dp.roundToPx() }
            val quoteWidthPx = with(density) { 3.dp.roundToPx() }

            val markwon = remember(context, linkArgb, dividerArgb, codeBgArgb, onSurfaceArgb) {
                Markwon.builder(context)
                    .usePlugin(object : AbstractMarkwonPlugin() {
                        override fun configureTheme(builder: MarkwonTheme.Builder) {
                            builder
                                .linkColor(linkArgb)
                                .listItemColor(linkArgb)
                                .blockQuoteColor(linkArgb)
                                .blockQuoteWidth(quoteWidthPx)
                                .headingBreakColor(dividerArgb)
                                .headingBreakHeight(headingBreakPx)
                                .thematicBreakColor(dividerArgb)
                                .codeBackgroundColor(codeBgArgb)
                                .codeTextColor(onSurfaceArgb)
                                .codeBlockBackgroundColor(codeBgArgb)
                                .codeBlockTextColor(onSurfaceArgb)
                                .codeBlockMargin(codeBlockMarginPx)
                        }
                    })
                    .build()
            }

            val markdown = state.markdown.orEmpty()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    color = colors.cardBackground,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, colors.divider.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
                        factory = { ctx ->
                            TextView(ctx).apply {
                                setTextColor(onSurfaceArgb)
                                setLinkTextColor(linkArgb)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                                setLineSpacing(0f, 1.42f)
                                setTextIsSelectable(true)
                            }
                        },
                        update = { tv ->
                            tv.setTextColor(onSurfaceArgb)
                            tv.setLinkTextColor(linkArgb)
                            if (tv.tag != markdown) {
                                tv.tag = markdown
                                markwon.setMarkdown(tv, markdown)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DocumentViewerDialog(
    title: String,
    state: DocumentViewerUiState,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onRetry: () -> Unit = {},
    onOpenExternal: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ModaFoxDialogStatusBarEffect(hideStatusBar, hideSystemNavigation)
        Surface(
            color = colors.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.onSurface
                        )
                    }
                    Text(
                        text = title,
                        color = colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    if (onOpenExternal != null) {
                        IconButton(onClick = onOpenExternal) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.update_dialog_view_github),
                                tint = colors.secondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                }
                HorizontalDivider(color = colors.divider.copy(alpha = 0.45f))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    DocumentViewerContent(
                        state = state,
                        onRetry = onRetry,
                        onOpenExternal = onOpenExternal
                    )
                }
            }
        }
    }
}
