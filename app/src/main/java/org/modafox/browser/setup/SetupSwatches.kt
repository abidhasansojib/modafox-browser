package org.modafox.browser.setup
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.getValue

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos

val AccelerateDecelerateEasing = Easing { fraction ->
    (cos((fraction + 1) * PI) / 2.0 + 0.5).toFloat()
}

private fun loopSpec(): InfiniteRepeatableSpec<Float> = infiniteRepeatable(
    animation = tween(durationMillis = 1100, easing = AccelerateDecelerateEasing),
    repeatMode = RepeatMode.Reverse
)

@Composable
fun AccentSwatch(bg: Color, surface: Color, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = 22.dp)
                .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                .background(surface)
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 6.dp, top = 6.dp, end = 14.dp, bottom = 24.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent)
        )
    }
}

private val PreviewWidth = 52.dp
private val PreviewHeight = 64.dp
private val BarHeight = 14.dp

@Composable
private fun BoxScope.ContentLinesStack(onSurface: Color, topPad: Dp, bottomPad: Dp) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(start = 6.dp, end = 6.dp, top = topPad, bottom = bottomPad),
        contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(3.dp).alpha(0.15f).background(onSurface))
            Box(Modifier.padding(top = 4.dp).width(22.dp).height(3.dp).alpha(0.15f).background(onSurface))
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(3.dp).alpha(0.15f).background(onSurface))
        }
    }
}

private fun Modifier.translateYByBarHeight(translationFraction: Float): Modifier =
    this.graphicsLayer { translationY = translationFraction * BarHeight.toPx() }

@Composable
private fun BoxScope.Pill(color: Color, atTop: Boolean, translationFraction: Float = 0f) {
    Box(
        Modifier
            .align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter)
            .padding(top = if (atTop) 4.dp else 0.dp, bottom = if (atTop) 0.dp else 4.dp)
            .translateYByBarHeight(translationFraction)
            .width(28.dp)
            .height(5.dp)
            .alpha(0.35f)
            .clip(RoundedCornerShape(3.dp))
            .background(color)
    )
}

fun topBarColorFor(position: String, surface: Color, bg: Color) = if (position != "bottom") surface else bg
fun bottomBarColorFor(position: String, surface: Color, bg: Color) = if (position == "bottom") surface else bg

@Composable
fun AddressBarPreview(position: String, bg: Color, surface: Color, onSurface: Color) {
    Box(
        Modifier
            .size(PreviewWidth, PreviewHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
    ) {
        if (position == "bottom") {
            ContentLinesStack(onSurface, topPad = 8.dp, bottomPad = 20.dp)
            Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.BottomCenter).background(surface))
            Pill(onSurface, atTop = false)
        } else {
            Box(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.TopCenter).background(surface))
            Pill(onSurface, atTop = true)
            ContentLinesStack(onSurface, topPad = 20.dp, bottomPad = 8.dp)
        }
    }
}

fun sanitizeScrollHideMode(mode: String, position: String): String =
    if (mode == "off" || mode == "search_bar") mode else "off"

fun scrollCardVisible(kind: String, position: String): Boolean = when (kind) {
    "off" -> true
    "search_bar" -> position != "bottom"
    "navigation_bar" -> position == "bottom"
    else -> false
}

@Composable
fun ScrollHidePreview(
    kind: String,
    addressBarPosition: String,
    bg: Color,
    surface: Color,
    onSurface: Color,
    animate: Boolean
) {
    val topColor = topBarColorFor(addressBarPosition, surface, bg)
    val bottomColor = bottomBarColorFor(addressBarPosition, surface, bg)
    val pillAtTop = addressBarPosition != "bottom"

    val transition = rememberInfiniteTransition(label = "scrollHide")
    val f = if (animate) {
        transition.animateFloat(initialValue = 0f, targetValue = 1f, animationSpec = loopSpec(), label = "f").value
    } else 0f

    val topFraction = if (kind == "search_bar") -f else 0f
    val bottomFraction = if (kind == "navigation_bar") f else 0f
    val pillFraction = if (pillAtTop) topFraction else bottomFraction

    Box(
        Modifier
            .size(PreviewWidth, PreviewHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .align(Alignment.TopCenter)
                .translateYByBarHeight(topFraction)
                .background(topColor)
        )
        Pill(onSurface, atTop = pillAtTop, translationFraction = pillFraction)
        ContentLinesStack(onSurface, topPad = 20.dp, bottomPad = 20.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .align(Alignment.BottomCenter)
                .translateYByBarHeight(bottomFraction)
                .background(bottomColor)
        )
    }
}
