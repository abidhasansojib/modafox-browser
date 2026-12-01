package org.modafox.browser.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.modafox.browser.R
import org.modafox.browser.ui.theme.LocalModaFoxColors
import java.util.Locale

private fun colorHexDigits(color: Color): String =
    String.format(Locale.ROOT, "%06X", color.toArgb() and 0xFFFFFF)

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    return hsv
}

private fun hsvToColor(hue: Float, sat: Float, value: Float): Color =
    Color(AndroidColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))

private val HueSpectrum = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000)
)

@Composable
fun ModaFoxColorPickerDialog(
    initial: Color,
    hideStatusBar: Boolean,
    hideSystemNavigation: Boolean,
    onDismiss: () -> Unit,
    onPicked: (Color) -> Unit
) {
    val colors = LocalModaFoxColors.current
    val initialHsv = remember(initial) { colorToHsv(initial) }
    var hue by remember(initial) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(initial) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(initial) { mutableFloatStateOf(initialHsv[2]) }
    var exactColor by remember(initial) { mutableStateOf<Color?>(initial) }
    var hexText by remember(initial) { mutableStateOf(colorHexDigits(initial)) }

    val current = exactColor ?: hsvToColor(hue, sat, value)

    fun updateFromHsv(newHue: Float = hue, newSat: Float = sat, newVal: Float = value) {
        hue = newHue.coerceIn(0f, 360f)
        sat = newSat.coerceIn(0f, 1f)
        value = newVal.coerceIn(0f, 1f)
        exactColor = null
        hexText = colorHexDigits(hsvToColor(hue, sat, value))
    }

    fun onHexChanged(raw: String) {
        val digits = raw
            .filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
            .take(6)
            .uppercase(Locale.ROOT)
        hexText = digits
        if (digits.length == 6) {
            val parsed = Color(0xFF000000L or digits.toLong(16))
            val hsv = colorToHsv(parsed)
            hue = hsv[0]
            sat = hsv[1]
            value = hsv[2]
            exactColor = parsed
        }
    }

    fun resetToInitial() {
        val hsv = colorToHsv(initial)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        exactColor = initial
        hexText = colorHexDigits(initial)
    }

    ModaFoxPickerDialogShell(
        hideStatusBar = hideStatusBar,
        hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        onConfirm = {
            onPicked(current.copy(alpha = 1f))
            onDismiss()
        },
        expandable = true
    ) { wide ->
        val svPanel: @Composable () -> Unit = {
            val panelShape = RoundedCornerShape(14.dp)
            val pureHue = hsvToColor(hue, 1f, 1f)
            Box(
                Modifier
                    .widthIn(max = if (wide) 240.dp else 280.dp)
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .clip(panelShape)
                    .border(1.dp, colors.divider, panelShape)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            updateFromHsv(
                                newSat = (offset.x / size.width).coerceIn(0f, 1f),
                                newVal = (1f - offset.y / size.height).coerceIn(0f, 1f)
                            )
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val pos = change.position
                            updateFromHsv(
                                newSat = (pos.x / size.width).coerceIn(0f, 1f),
                                newVal = (1f - pos.y / size.height).coerceIn(0f, 1f)
                            )
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, pureHue)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val cx = sat * size.width
                    val cy = (1f - value) * size.height
                    drawCircle(Color.Black.copy(alpha = 0.45f), radius = 10.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
                    drawCircle(Color.White, radius = 8.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                }
            }
        }
        val controls: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                val barShape = RoundedCornerShape(12.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(32.dp)
                        .clip(barShape)
                        .border(1.dp, colors.divider, barShape)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                updateFromHsv(newHue = (offset.x / size.width).coerceIn(0f, 1f) * 360f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                updateFromHsv(newHue = (change.position.x / size.width).coerceIn(0f, 1f) * 360f)
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.horizontalGradient(HueSpectrum))
                        val hx = (hue / 360f) * size.width
                        val radius = 10.dp.toPx()
                        drawCircle(Color.Black.copy(alpha = 0.35f), radius = radius + 1.5.dp.toPx(), center = Offset(hx, size.height / 2f), style = Stroke(width = 2.dp.toPx()))
                        drawCircle(Color.White, radius = radius, center = Offset(hx, size.height / 2f), style = Stroke(width = 2.5.dp.toPx()))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewShape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier.width(72.dp).height(56.dp).clip(previewShape).border(1.dp, colors.divider, previewShape)
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(initial).clickable { resetToInitial() })
                        Box(Modifier.weight(1f).fillMaxHeight().background(current))
                    }
                    OutlinedTextField(
                        state = rememberSyncedTextFieldState(hexText) { onHexChanged(it) },
                        modifier = Modifier.weight(1f),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        label = { Text(stringResource(R.string.color_picker_hex_label)) },
                        prefix = { Text("#") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        colors = modafoxPickerTextFieldColors()
                    )
                }
            }
        }

        PickerTitle(stringResource(R.string.color_picker_select_color))
        if (wide) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { svPanel() }
                Box(Modifier.weight(1f)) { controls() }
            }
        } else {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { svPanel() }
            controls()
        }
        Spacer(Modifier.height(8.dp))
    }
}
