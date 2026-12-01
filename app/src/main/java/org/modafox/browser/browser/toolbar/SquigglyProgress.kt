package org.modafox.browser.browser.toolbar

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SquigglyProgress(progress: () -> Float, color: Color, trackColor: Color, modifier: Modifier = Modifier) {
    val phaseState = rememberInfiniteTransition(label = "squiggle").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "squigglePhase"
    )
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { 2.5.dp.toPx() }
    val amplitudePx = with(density) { 2.dp.toPx() }
    val wavelengthPx = with(density) { 18.dp.toPx() }
    val stepPx = with(density) { 2.dp.toPx() }
    val waveFactor = (2f * PI.toFloat()) / wavelengthPx
    val path = remember { Path() }
    val stroke = remember(strokeWidthPx) {
        Stroke(strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    Canvas(modifier) {
        val phase = phaseState.value
        val centerY = size.height / 2f
        val end = (size.width * progress()).coerceIn(0f, size.width)
        if (end < size.width) {
            drawLine(trackColor, Offset(end, centerY), Offset(size.width, centerY), strokeWidthPx, StrokeCap.Round)
        }
        if (end > 0f) {
            path.rewind()
            var x = 0f
            while (true) {
                val y = centerY + amplitudePx * sin(x * waveFactor - phase)
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                if (x >= end) break
                x = minOf(x + stepPx, end)
            }
            drawPath(path, color, style = stroke)
        }
    }
}
