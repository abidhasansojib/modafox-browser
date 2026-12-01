package org.modafox.browser.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun DefaultBrowserOnboardingCard(
    isDefault: Boolean,
    isSmallHeight: Boolean,
    palette: OnboardingPalette,
    onSetDefault: () -> Unit,
    onSkip: () -> Unit,
    onContinue: () -> Unit
) {
    val haptics = rememberSetupHaptics()
    val illustrationSize = if (isSmallHeight) 132.dp else 182.dp

    OnboardingCardShell(
        palette = palette,
        isSmallHeight = isSmallHeight,
        bottomActions = {
            if (isDefault) {
                OnboardingPrimaryButton(
                    text = stringResource(R.string.setup_welcome_continue),
                    icon = Icons.Outlined.Check,
                    palette = palette,
                    onClick = {
                        haptics.confirm()
                        onContinue()
                    }
                )
            } else {
                OnboardingPrimaryButton(
                    text = stringResource(R.string.setup_card_default_cta),
                    palette = palette,
                    onClick = {
                        haptics.click()
                        onSetDefault()
                    }
                )
                OnboardingSecondaryButton(
                    text = stringResource(R.string.setup_not_now),
                    palette = palette,
                    onClick = {
                        haptics.click()
                        onSkip()
                    }
                )
            }
        }
    ) {
        Spacer(Modifier.height(if (isSmallHeight) 6.dp else 22.dp))

        ModaFoxDefaultBrowserIllustration(
            isDefault = isDefault,
            palette = palette,
            size = illustrationSize
        )

        Spacer(Modifier.height(if (isSmallHeight) 16.dp else 24.dp))

        Text(
            text = stringResource(
                if (isDefault) R.string.setup_card_default_title_done else R.string.setup_card_default_title
            ),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = if (isSmallHeight) 22.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp
            ),
            color = palette.title,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(Modifier.height(if (isSmallHeight) 10.dp else 14.dp))

        Text(
            text = stringResource(
                if (isDefault) R.string.setup_card_default_body_done else R.string.setup_card_default_body
            ),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 22.sp
            ),
            color = palette.body,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(1f, fill = true))
    }
}

/**
 * Custom ModaFox "Default Browser" onboarding illustration:
 * A glowing browser emblem surrounded by orbiting app-link nodes routing smoothly
 * into ModaFox, with an animated checkmark badge once set as default.
 */
@Composable
private fun ModaFoxDefaultBrowserIllustration(
    isDefault: Boolean,
    palette: OnboardingPalette,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val idle = rememberInfiniteTransition(label = "default_browser_idle")
    val pulse by idle.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val dashPhase by idle.animateFloat(
        initialValue = 0f,
        targetValue = 28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dash"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (isDefault) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 320f),
        label = "check_scale"
    )
    val ringColor by animateColorAsState(
        targetValue = if (isDefault) palette.success else Color(0xFFFF8C24),
        label = "ring_color"
    )

    Canvas(modifier = modifier.size(size)) {
        val sx = this.size.width / 200f
        val sy = this.size.height / 200f

        withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
            val c = Offset(100f, 102f)

            // Ambient layered halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = if (palette.isLight) 0.22f else 0.28f),
                        Color(0xFF7C3AED).copy(alpha = if (palette.isLight) 0.10f else 0.14f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = 88f + pulse * 6f
                ),
                radius = 90f,
                center = c
            )

            // Orbiting link routing dashed ring
            drawCircle(
                color = palette.link.copy(alpha = if (palette.isLight) 0.34f else 0.40f),
                radius = 68f,
                center = c,
                style = Stroke(
                    width = 2.2f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), phase = -dashPhase)
                )
            )

            // Subtle inner dashed ring
            drawCircle(
                color = ringColor.copy(alpha = 0.24f),
                radius = 52f,
                center = c,
                style = Stroke(width = 1.5f)
            )

            // 3 orbiting external app nodes (link, chat, mail) sending links to ModaFox
            val nodeAngles = listOf(-142f, -34f, 152f)
            val nodeColors = listOf(Color(0xFF8B5CF6), Color(0xFFFF7A18), Color(0xFFEC4899))
            nodeAngles.forEachIndexed { idx, deg ->
                val rad = (deg * PI / 180.0).toFloat()
                val bob = sin((pulse * PI + idx * 1.4).toFloat()) * 3f
                val nx = c.x + cos(rad) * 68f
                val ny = c.y + sin(rad) * 68f + bob
                val nodeCenter = Offset(nx, ny)

                // Soft glow behind satellite bubble
                drawCircle(
                    color = nodeColors[idx].copy(alpha = 0.20f),
                    radius = 20f,
                    center = nodeCenter
                )
                // Satellite bubble card
                drawCircle(
                    color = if (palette.isLight) Color.White else Color(0xFF3A3746),
                    radius = 15.5f,
                    center = nodeCenter
                )
                drawCircle(
                    color = nodeColors[idx].copy(alpha = 0.75f),
                    radius = 15.5f,
                    center = nodeCenter,
                    style = Stroke(width = 1.8f)
                )

                // Crisp minimalist glyph inside each satellite node
                val glyphColor = nodeColors[idx]
                when (idx) {
                    0 -> {
                        // Link chain pill
                        drawRoundRect(
                            color = glyphColor,
                            topLeft = Offset(nx - 6.5f, ny - 3.2f),
                            size = Size(13f, 6.4f),
                            cornerRadius = CornerRadius(3.2f, 3.2f),
                            style = Stroke(width = 2f)
                        )
                    }
                    1 -> {
                        // Chat bubble glyph
                        drawRoundRect(
                            color = glyphColor,
                            topLeft = Offset(nx - 6f, ny - 5f),
                            size = Size(12f, 9f),
                            cornerRadius = CornerRadius(3f, 3f),
                            style = Stroke(width = 2f)
                        )
                    }
                    else -> {
                        // Mail envelope glyph
                        val env = Path().apply {
                            moveTo(nx - 6f, ny - 4f)
                            lineTo(nx, ny + 1f)
                            lineTo(nx + 6f, ny - 4f)
                        }
                        drawRoundRect(
                            color = glyphColor,
                            topLeft = Offset(nx - 6.5f, ny - 4.5f),
                            size = Size(13f, 9f),
                            cornerRadius = CornerRadius(2f, 2f),
                            style = Stroke(width = 1.8f)
                        )
                        drawPath(env, glyphColor, style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }

            // Center ModaFox app icon tile (squircle)
            val tileSize = 74f
            val tileTopLeft = Offset(c.x - tileSize / 2f, c.y - tileSize / 2f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF23173B), Color(0xFF15121F)),
                    start = tileTopLeft,
                    end = Offset(tileTopLeft.x + tileSize, tileTopLeft.y + tileSize)
                ),
                topLeft = tileTopLeft,
                size = Size(tileSize, tileSize),
                cornerRadius = CornerRadius(22f, 22f)
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFA62B), Color(0xFFEC4899), Color(0xFF8B5CF6)),
                    start = tileTopLeft,
                    end = Offset(tileTopLeft.x + tileSize, tileTopLeft.y + tileSize)
                ),
                topLeft = tileTopLeft,
                size = Size(tileSize, tileSize),
                cornerRadius = CornerRadius(22f, 22f),
                style = Stroke(width = 2.4f)
            )

            // Crisp ModaFox geometric fox head inside the center app icon tile
            val ox = c.x - 36f
            val oy = c.y - 36f
            val s = 72f / 108f

            val foxHead = Path().apply {
                moveTo(ox + 26f * s, oy + 24f * s)
                lineTo(ox + 43f * s, oy + 37f * s)
                lineTo(ox + 65f * s, oy + 37f * s)
                lineTo(ox + 82f * s, oy + 24f * s)
                lineTo(ox + 86f * s, oy + 54f * s)
                lineTo(ox + 54f * s, oy + 85f * s)
                lineTo(ox + 22f * s, oy + 54f * s)
                close()
            }
            drawPath(
                path = foxHead,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFB703), Color(0xFFFF7A18), Color(0xFFE11D48)),
                    start = Offset(ox + 22f * s, oy + 24f * s),
                    end = Offset(ox + 86f * s, oy + 85f * s)
                )
            )

            val foxLeftCheek = Path().apply {
                moveTo(ox + 22f * s, oy + 54f * s)
                lineTo(ox + 42f * s, oy + 59f * s)
                lineTo(ox + 54f * s, oy + 85f * s)
                close()
            }
            val foxRightCheek = Path().apply {
                moveTo(ox + 86f * s, oy + 54f * s)
                lineTo(ox + 54f * s, oy + 85f * s)
                lineTo(ox + 66f * s, oy + 59f * s)
                close()
            }
            drawPath(foxLeftCheek, Color(0xFFFFF7ED))
            drawPath(foxRightCheek, Color(0xFFFFEDD5))

            val foxNose = Path().apply {
                moveTo(ox + 49f * s, oy + 78f * s)
                lineTo(ox + 59f * s, oy + 78f * s)
                lineTo(ox + 54f * s, oy + 85f * s)
                close()
            }
            drawPath(foxNose, Color(0xFF18181B))

            // Default browser star/check badge on bottom-right corner of the app tile
            val badgeCenter = Offset(c.x + 29f, c.y + 29f)
            if (checkScale > 0.01f) {
                withTransform({ scale(checkScale, checkScale, pivot = badgeCenter) }) {
                    drawCircle(palette.success, radius = 15f, center = badgeCenter)
                    drawCircle(palette.card, radius = 15f, center = badgeCenter, style = Stroke(width = 3f))
                    val check = Path().apply {
                        moveTo(badgeCenter.x - 5.5f, badgeCenter.y + 0.5f)
                        lineTo(badgeCenter.x - 1.5f, badgeCenter.y + 4.5f)
                        lineTo(badgeCenter.x + 6f, badgeCenter.y - 4f)
                    }
                    drawPath(
                        path = check,
                        color = Color(0xFF0A2614),
                        style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            } else {
                // Subtle floating arrow/badge signaling "tap to set default"
                drawCircle(palette.primaryButton, radius = 13.5f, center = badgeCenter)
                drawCircle(palette.card, radius = 13.5f, center = badgeCenter, style = Stroke(width = 2.8f))
                val star = Path().apply {
                    moveTo(badgeCenter.x, badgeCenter.y - 6f)
                    lineTo(badgeCenter.x + 1.8f, badgeCenter.y - 1.8f)
                    lineTo(badgeCenter.x + 6f, badgeCenter.y)
                    lineTo(badgeCenter.x + 1.8f, badgeCenter.y + 1.8f)
                    lineTo(badgeCenter.x, badgeCenter.y + 6f)
                    lineTo(badgeCenter.x - 1.8f, badgeCenter.y + 1.8f)
                    lineTo(badgeCenter.x - 6f, badgeCenter.y)
                    lineTo(badgeCenter.x - 1.8f, badgeCenter.y - 1.8f)
                    close()
                }
                drawPath(star, palette.primaryButtonText)
            }
        }
    }
}

@Preview(name = "Card 2 Default Browser Dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewDefaultBrowserDark() {
    ModaFoxComposeTheme(theme = "dark") {
        val palette = rememberOnboardingPalette()
        DefaultBrowserOnboardingCard(
            isDefault = false,
            isSmallHeight = false,
            palette = palette,
            onSetDefault = {},
            onSkip = {},
            onContinue = {}
        )
    }
}

@Preview(name = "Card 2 Default Browser Done Dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewDefaultBrowserDoneDark() {
    ModaFoxComposeTheme(theme = "dark") {
        val palette = rememberOnboardingPalette()
        DefaultBrowserOnboardingCard(
            isDefault = true,
            isSmallHeight = false,
            palette = palette,
            onSetDefault = {},
            onSkip = {},
            onContinue = {}
        )
    }
}
