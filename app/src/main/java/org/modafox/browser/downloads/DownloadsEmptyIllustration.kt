package org.modafox.browser.downloads

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

private val FoxOrange = Color(0xFFF08A24)
private val FoxOrangeDark = Color(0xFFD9661A)
private val FoxCream = Color(0xFFFFF1D6)
private val FoxInk = Color(0xFF4A2508)
private val BoxFront = Color(0xFFF6D365)
private val BoxRim = Color(0xFFFFE699)
private val BoxInner = Color(0xFFD9A93A)

private fun DrawScope.poly(s: Float, color: Color, vararg pts: Pair<Float, Float>) {
    val path = Path().apply {
        moveTo(pts[0].first * s, pts[0].second * s)
        for (i in 1 until pts.size) lineTo(pts[i].first * s, pts[i].second * s)
        close()
    }
    drawPath(path, color)
}

@Composable
internal fun FoxInBoxIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(4f / 3f)) {
        val s = size.width / 200f
        fun oval(l: Float, t: Float, r: Float, b: Float, color: Color) =
            drawOval(color, Offset(l * s, t * s), Size((r - l) * s, (b - t) * s))
        fun round(l: Float, t: Float, r: Float, b: Float, rad: Float, color: Color) =
            drawRoundRect(color, Offset(l * s, t * s), Size((r - l) * s, (b - t) * s), CornerRadius(rad * s))

        oval(30f, 128f, 170f, 144f, Color.Black.copy(alpha = 0.18f))

        val tail = Path().apply {
            moveTo(132f * s, 100f * s)
            cubicTo(150f * s, 88f * s, 148f * s, 52f * s, 164f * s, 28f * s)
            cubicTo(188f * s, 52f * s, 192f * s, 92f * s, 150f * s, 112f * s)
            close()
        }
        drawPath(tail, FoxOrange)
        val tailTip = Path().apply {
            moveTo(164f * s, 28f * s)
            cubicTo(175f * s, 40f * s, 180f * s, 54f * s, 176f * s, 64f * s)
            cubicTo(166f * s, 56f * s, 160f * s, 44f * s, 164f * s, 28f * s)
            close()
        }
        drawPath(tailTip, FoxCream)

        oval(62f, 72f, 150f, 120f, FoxOrangeDark)

        poly(s, FoxOrange, 58f to 56f, 64f to 18f, 90f to 42f)
        poly(s, FoxOrange, 94f to 42f, 118f to 18f, 126f to 58f)
        poly(s, FoxCream, 66f to 46f, 69f to 28f, 82f to 42f)
        poly(s, FoxCream, 102f to 42f, 115f to 28f, 119f to 48f)
        oval(52f, 40f, 132f, 106f, FoxOrange)
        oval(60f, 66f, 124f, 108f, FoxCream)

        oval(76f, 66f, 83f, 74f, FoxInk)
        oval(101f, 66f, 108f, 74f, FoxInk)
        oval(88f, 77f, 98f, 84f, FoxInk)
        val smile = Path().apply {
            moveTo(82f * s, 88f * s)
            quadraticTo(92f * s, 96f * s, 104f * s, 88f * s)
        }
        drawPath(smile, FoxInk, style = Stroke(width = 2.2f * s, cap = StrokeCap.Round))

        round(36f, 96f, 164f, 108f, 4f, BoxRim)
        round(40f, 104f, 160f, 138f, 5f, BoxFront)
        round(40f, 104f, 160f, 110f, 3f, BoxInner)
        round(62f, 94f, 84f, 108f, 7f, FoxCream)
        round(88f, 96f, 110f, 110f, 7f, FoxCream)
        round(66f, 102f, 70f, 108f, 2f, FoxOrange)
        round(76f, 102f, 80f, 108f, 2f, FoxOrange)
        round(92f, 104f, 96f, 110f, 2f, FoxOrange)
        round(102f, 104f, 106f, 110f, 2f, FoxOrange)
    }
}
