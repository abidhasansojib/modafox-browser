package org.modafox.browser.setup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.modafox.browser.R
import org.modafox.browser.settings.lookandfeel.LanguageSelectorDialog
import org.modafox.browser.ui.theme.ModaFoxComposeTheme
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun WelcomeOnboardingCard(
    activity: SetupActivity,
    state: SetupUiState,
    isSmallHeight: Boolean,
    palette: OnboardingPalette,
    onContinue: () -> Unit
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    if (showLanguageDialog) {
        LanguageSelectorDialog(
            current = state.language,
            hideStatusBar = state.hideStatusBar,
            hideSystemNavigation = state.hideSystemNavigation,
            onSelect = {
                showLanguageDialog = false
                activity.selectLanguage(it)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    WelcomeOnboardingCardContent(
        isSmallHeight = isSmallHeight,
        palette = palette,
        onTermsClick = { activity.openTerms() },
        onPrivacyClick = { activity.openPrivacyPolicy() },
        onLanguageClick = { showLanguageDialog = true },
        onContinue = onContinue
    )
}

@Composable
private fun WelcomeOnboardingCardContent(
    isSmallHeight: Boolean,
    palette: OnboardingPalette,
    onTermsClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onContinue: () -> Unit
) {
    val haptics = rememberSetupHaptics()
    val foxHeight = if (isSmallHeight) 128.dp else 178.dp

    OnboardingCardShell(
        palette = palette,
        isSmallHeight = isSmallHeight,
        bottomActions = {
            OnboardingPrimaryButton(
                text = stringResource(R.string.setup_welcome_continue),
                palette = palette,
                onClick = {
                    haptics.confirm()
                    onContinue()
                }
            )
        }
    ) {
        Spacer(Modifier.height(if (isSmallHeight) 4.dp else 16.dp))

        ModaFoxWelcomeFox(
            height = foxHeight,
            onTap = { haptics.tick() }
        )

        Spacer(Modifier.height(if (isSmallHeight) 14.dp else 20.dp))

        Text(
            text = stringResource(R.string.setup_welcome_title),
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
            text = stringResource(R.string.setup_welcome_tagline),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 22.sp
            ),
            color = palette.body,
            textAlign = TextAlign.Center
        )

        Spacer(
            Modifier
                .heightIn(min = if (isSmallHeight) 18.dp else 32.dp)
                .weight(1f, fill = true)
        )

        WelcomeLegalNoticeBlock(
            bodyColor = palette.body,
            linkColor = palette.link,
            onTermsClick = {
                haptics.click()
                onTermsClick()
            },
            onPrivacyClick = {
                haptics.click()
                onPrivacyClick()
            },
            onLanguageClick = {
                haptics.click()
                onLanguageClick()
            }
        )
    }
}

@Composable
private fun WelcomeLegalNoticeBlock(
    bodyColor: Color,
    linkColor: Color,
    onTermsClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onLanguageClick: () -> Unit
) {
    val tosLink = stringResource(R.string.setup_welcome_tos_link)
    val tosFull = stringResource(R.string.setup_welcome_tos_text, tosLink)

    val privacyLink = stringResource(R.string.setup_welcome_privacy_link)
    val privacyFull = stringResource(R.string.setup_welcome_privacy_text, privacyLink)

    val languageLink = stringResource(R.string.setup_welcome_language_link)
    val telemetryFull = stringResource(R.string.setup_welcome_telemetry_text, languageLink)

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    ) {
        WelcomeLinkParagraph(tosFull, tosLink, bodyColor, linkColor, onTermsClick)
        WelcomeLinkParagraph(privacyFull, privacyLink, bodyColor, linkColor, onPrivacyClick)
        WelcomeLinkParagraph(telemetryFull, languageLink, bodyColor, linkColor, onLanguageClick)
    }
}

@Composable
private fun WelcomeLinkParagraph(
    fullText: String,
    linkText: String,
    bodyColor: Color,
    linkColor: Color,
    onClick: () -> Unit
) {
    val annotated = remember(fullText, linkText, linkColor) {
        val start = fullText.indexOf(linkText)
        buildAnnotatedString {
            if (start >= 0) {
                append(fullText.substring(0, start))
                withLink(
                    LinkAnnotation.Clickable(
                        tag = linkText,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        ),
                        linkInteractionListener = { onClick() }
                    )
                ) {
                    append(linkText)
                }
                append(fullText.substring(start + linkText.length))
            } else {
                append(fullText)
            }
        }
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = bodyColor,
            textAlign = TextAlign.Start
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Original stylized sitting ModaFox mascot illustration with warm orange-gold-berry gradients,
 * subtle breathing & tail-sway idle motion, and a playful tap-to-wink bounce interaction.
 */
@Composable
private fun ModaFoxWelcomeFox(
    height: Dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val bounce = remember { Animatable(1f) }
    var winking by remember { mutableStateOf(false) }

    val idle = rememberInfiniteTransition(label = "modafox_idle")
    val breath by idle.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val tailWave by idle.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tail"
    )

    val width = height * 0.96f
    Canvas(
        modifier = modifier
            .size(width = width, height = height)
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onTap()
                winking = !winking
                scope.launch {
                    bounce.animateTo(0.92f, tween(90))
                    bounce.animateTo(1.06f, spring(dampingRatio = 0.42f, stiffness = 420f))
                    bounce.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 320f))
                }
            }
            .graphicsLayer {
                val b = bounce.value
                scaleX = b
                scaleY = b
            }
    ) {
        val sx = size.width / 200f
        val sy = size.height / 208f
        val bobY = sin(breath * PI.toFloat()) * 2.4f
        val tailAngle = tailWave * 3.5f

        withTransform({
            scale(sx, sy, pivot = Offset.Zero)
        }) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0E071B).copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(108f, 193f),
                    radius = 58f
                ),
                topLeft = Offset(52f, 182f),
                size = Size(112f, 20f)
            )

            rotate(degrees = tailAngle, pivot = Offset(94f, 166f)) {
                val tailPath = Path().apply {
                    moveTo(96f, 174f)
                    cubicTo(52f, 184f, 18f, 152f, 24f, 108f)
                    cubicTo(27f, 84f, 44f, 64f, 56f, 56f)
                    cubicTo(52f, 78f, 58f, 94f, 72f, 108f)
                    cubicTo(86f, 122f, 98f, 144f, 102f, 168f)
                    close()
                }
                drawPath(
                    path = tailPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFFD166),
                            Color(0xFFFF8C24),
                            Color(0xFFEA580C),
                            Color(0xFFBE185D)
                        ),
                        start = Offset(46f, 56f),
                        end = Offset(96f, 180f)
                    )
                )

                val tailTip = Path().apply {
                    moveTo(56f, 56f)
                    cubicTo(42f, 70f, 31f, 92f, 34f, 118f)
                    cubicTo(42f, 106f, 50f, 96f, 62f, 96f)
                    cubicTo(54f, 84f, 54f, 70f, 56f, 56f)
                    close()
                }
                drawPath(
                    path = tailTip,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFF3B0), Color(0xFFFFA94D).copy(alpha = 0.0f)),
                        start = Offset(52f, 56f),
                        end = Offset(42f, 118f)
                    )
                )
            }

            withTransform({ translate(0f, -bobY * 0.5f) }) {
                val bodyPath = Path().apply {
                    moveTo(90f, 92f)
                    cubicTo(84f, 128f, 80f, 160f, 82f, 184f)
                    cubicTo(84f, 192f, 96f, 194f, 102f, 186f)
                    lineTo(106f, 164f)
                    lineTo(114f, 164f)
                    lineTo(118f, 186f)
                    cubicTo(124f, 194f, 138f, 192f, 140f, 184f)
                    cubicTo(144f, 158f, 140f, 124f, 132f, 92f)
                    close()
                }
                drawPath(
                    path = bodyPath,
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFFFB703),
                            0.42f to Color(0xFFFF7A18),
                            0.74f to Color(0xFFE11D48),
                            1.0f to Color(0xFF7E22CE)
                        ),
                        startY = 92f,
                        endY = 194f
                    )
                )

                val chestPath = Path().apply {
                    moveTo(111f, 106f)
                    cubicTo(100f, 120f, 99f, 142f, 111f, 156f)
                    cubicTo(123f, 142f, 122f, 120f, 111f, 106f)
                    close()
                }
                drawPath(
                    path = chestPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFF3B0), Color(0xFFFFB703).copy(alpha = 0.72f)),
                        startY = 106f,
                        endY = 156f
                    )
                )

                val legLine = Path().apply {
                    moveTo(106f, 148f)
                    quadraticTo(104f, 170f, 103f, 186f)
                    moveTo(116f, 148f)
                    quadraticTo(118f, 170f, 119f, 186f)
                }
                drawPath(
                    path = legLine,
                    color = Color(0xFF581C87).copy(alpha = 0.35f),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                )
            }

            withTransform({ translate(0f, -bobY) }) {
                val leftEar = Path().apply {
                    moveTo(86f, 54f)
                    quadraticTo(82f, 24f, 98f, 16f)
                    quadraticTo(112f, 26f, 112f, 52f)
                    close()
                }
                drawPath(
                    path = leftEar,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF5E00), Color(0xFFFFA62B)),
                        startY = 16f,
                        endY = 56f
                    )
                )

                val rightEar = Path().apply {
                    moveTo(124f, 52f)
                    quadraticTo(132f, 24f, 148f, 20f)
                    quadraticTo(154f, 38f, 144f, 60f)
                    close()
                }
                drawPath(
                    path = rightEar,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFEA580C), Color(0xFFFF9F1C)),
                        startY = 20f,
                        endY = 60f
                    )
                )

                val leftInnerEar = Path().apply {
                    moveTo(93f, 48f)
                    quadraticTo(92f, 31f, 99f, 26f)
                    quadraticTo(106f, 33f, 105f, 48f)
                    close()
                }
                drawPath(leftInnerEar, Color(0xFF9A3412).copy(alpha = 0.55f))

                val rightInnerEar = Path().apply {
                    moveTo(130f, 49f)
                    quadraticTo(135f, 33f, 144f, 29f)
                    quadraticTo(146f, 40f, 139f, 53f)
                    close()
                }
                drawPath(rightInnerEar, Color(0xFF9A3412).copy(alpha = 0.55f))

                val headPath = Path().apply {
                    moveTo(114f, 44f)
                    cubicTo(134f, 44f, 150f, 56f, 152f, 74f)
                    lineTo(160f, 80f)
                    quadraticTo(151f, 90f, 144f, 90f)
                    cubicTo(136f, 104f, 122f, 110f, 106f, 108f)
                    cubicTo(86f, 106f, 72f, 94f, 70f, 80f)
                    lineTo(64f, 74f)
                    quadraticTo(74f, 66f, 78f, 62f)
                    cubicTo(84f, 50f, 98f, 44f, 114f, 44f)
                    close()
                }
                drawPath(
                    path = headPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFF6B00),
                            Color(0xFFFF9E1B),
                            Color(0xFFFFCC4D)
                        ),
                        start = Offset(140f, 42f),
                        end = Offset(82f, 108f)
                    )
                )

                val muzzlePath = Path().apply {
                    moveTo(76f, 78f)
                    quadraticTo(98f, 72f, 116f, 82f)
                    quadraticTo(134f, 82f, 146f, 88f)
                    cubicTo(136f, 104f, 120f, 109f, 104f, 108f)
                    cubicTo(86f, 106f, 75f, 94f, 76f, 78f)
                    close()
                }
                drawPath(
                    path = muzzlePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFE599), Color(0xFFFFC145)),
                        startY = 74f,
                        endY = 109f
                    )
                )

                val eyeColor = Color(0xFF1F1638)
                if (winking) {
                    val leftWink = Path().apply {
                        moveTo(86f, 74f)
                        quadraticTo(93f, 67f, 100f, 74f)
                    }
                    val rightWink = Path().apply {
                        moveTo(116f, 75f)
                        quadraticTo(123f, 68f, 130f, 75f)
                    }
                    val winkStroke = Stroke(width = 3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawPath(leftWink, eyeColor, style = winkStroke)
                    drawPath(rightWink, eyeColor, style = winkStroke)
                } else {
                    drawOval(color = eyeColor, topLeft = Offset(86f, 65f), size = Size(12f, 14f))
                    drawCircle(Color.White, radius = 2.6f, center = Offset(94f, 69f))

                    drawOval(color = eyeColor, topLeft = Offset(116f, 67f), size = Size(12.5f, 14.5f))
                    drawCircle(Color.White, radius = 2.7f, center = Offset(124f, 71f))
                }

                drawOval(color = Color(0xFF1A122B), topLeft = Offset(94f, 80f), size = Size(13f, 9f))
                drawCircle(color = Color.White.copy(alpha = 0.45f), radius = 1.6f, center = Offset(98.5f, 83f))

                val smile = Path().apply {
                    moveTo(96f, 92f)
                    quadraticTo(106f, 97f, 117f, 92f)
                }
                drawPath(
                    path = smile,
                    color = Color(0xFF9A3412).copy(alpha = 0.65f),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Preview(name = "Card 1 Welcome Dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun PreviewWelcomeCardDark() {
    ModaFoxComposeTheme(theme = "dark") {
        val palette = rememberOnboardingPalette()
        WelcomeOnboardingCardContent(
            isSmallHeight = false,
            palette = palette,
            onTermsClick = {},
            onPrivacyClick = {},
            onLanguageClick = {},
            onContinue = {}
        )
    }
}
