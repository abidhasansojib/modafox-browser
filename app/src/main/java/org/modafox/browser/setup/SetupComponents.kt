package org.modafox.browser.setup
import androidx.compose.material.icons.filled.Check

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
fun SelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    cardBackground: Color,
    primary: Color,
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.ui.unit.Dp = 16.dp,
    bottomSpacing: androidx.compose.ui.unit.Dp = 10.dp,
    content: @Composable RowScope.() -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomSpacing)
            .alpha(if (selected) 1.0f else 0.45f),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBackground),
        border = if (selected) BorderStroke(3.dp, primary) else null
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun RowScope.CheckSlot(visible: Boolean, tint: Color) {
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (visible) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Filled.Check,
                contentDescription = null,
                tint = tint
            )
        }
    }
}

@Composable
fun SectionLabel(text: String, primary: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = primary,
        fontSize = 11.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
    )
}

@Composable
fun DefaultChip(text: String, color: Color, modifier: Modifier = Modifier) {
    val colors = LocalModaFoxColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .border(1.dp, color, RoundedCornerShape(12.dp))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ThemeModeSwatch(mode: String, modifier: Modifier = Modifier) {
    val lightTop = Color(0xFFFAFAFA)
    val lightBottom = Color(0xFFFFFFFF)
    val lightBar = Color(0xFF1A1A1A)
    val darkTop = Color(0xFF121212)
    val darkBottom = Color(0xFF1E1E1E)
    val darkBar = Color(0xFFE0E0E0)

    Canvas(modifier = modifier.clip(RoundedCornerShape(10.dp))) {
        fun DrawScope.drawThemeHalf(top: Color, bottom: Color, bar: Color) {
            drawRect(color = top)
            drawRect(
                color = bottom,
                topLeft = Offset(0f, size.height * 0.5f),
                size = Size(size.width, size.height * 0.5f)
            )
            val barRadius = size.width * (3f / 44f)
            drawRoundRect(
                color = bar,
                topLeft = Offset(size.width * (6f / 44f), size.height * (6f / 44f)),
                size = Size(size.width * (24f / 44f), size.height * (14f / 44f)),
                cornerRadius = CornerRadius(barRadius, barRadius)
            )
        }

        when (mode) {
            "dark" -> drawThemeHalf(darkTop, darkBottom, darkBar)
            "light" -> drawThemeHalf(lightTop, lightBottom, lightBar)
            else -> {
                drawThemeHalf(lightTop, lightBottom, lightBar)
                clipRect(left = size.width * 0.5f) {
                    drawThemeHalf(darkTop, darkBottom, darkBar)
                }
            }
        }
    }
}
