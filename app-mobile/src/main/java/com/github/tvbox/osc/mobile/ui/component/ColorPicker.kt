package com.github.tvbox.osc.mobile.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.mobile.ui.player.tvFrostedDialogContainer
import com.github.tvbox.osc.mobile.ui.player.tvFrostedDialogModifier
import com.github.tvbox.osc.mobile.ui.theme.parseHexColor
import com.github.tvbox.osc.mobile.ui.theme.toHexColor
import com.github.tvbox.osc.mobile.ui.theme.toHsv
import kotlinx.coroutines.delay

/** 彩虹色相条 */
val HueStops = listOf(
    Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
    Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
)

/**
 * 取色盘：饱和度/明度面板 + 色相条 + HEX 输入，[preview] 槽位给调用方展示这个颜色的实际效果。
 */
@Composable
fun ColorPickerDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    title: String = "选择颜色",
    confirmText: String = "使用",
    /** 弹幕外观取色：色盘/色相条遥控方向键可调+白框+打开落色盘；其它调用方不传保持原样 */
    tvFocus: Boolean = false,
    preview: @Composable (Color) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val start = remember(initial) { Color(initial).toHsv() }
    var hue by remember { mutableFloatStateOf(start.first) }
    var sat by remember { mutableFloatStateOf(start.second) }
    var value by remember { mutableFloatStateOf(start.third) }
    var hex by remember { mutableStateOf(initial.toHexColor()) }
    val color = Color.hsv(hue, sat, value)
    var svFocused by remember { mutableStateOf(false) }
    var hueFocused by remember { mutableStateOf(false) }
    val svRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    fun syncHex() { hex = Color.hsv(hue, sat, value).toArgb().toHexColor() }
    LaunchedEffect(tvFocus) {
        if (!tvFocus) return@LaunchedEffect
        delay(160)
        if (!runCatching { svRequester.requestFocus() }.getOrDefault(false)) {
            delay(240)
            runCatching { svRequester.requestFocus() }
        }
    }

    com.github.tvbox.osc.mobile.ui.wallpaper.BaseThemeOverlay {
    val scheme = MaterialTheme.colorScheme
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = tvFrostedDialogModifier(),
            containerColor = tvFrostedDialogContainer() ?: scheme.surface,
            title = { Text(title, color = scheme.onSurface) },
            text = {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                            .then(
                                if (tvFocus) {
                                    Modifier
                                        .focusRequester(svRequester)
                                        .onFocusChanged { svFocused = it.isFocused }
                                        .onKeyEvent { event ->
                                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                                            when (event.key) {
                                                Key.DirectionLeft -> { sat = (sat - 0.04f).coerceIn(0f, 1f); syncHex(); true }
                                                Key.DirectionRight -> { sat = (sat + 0.04f).coerceIn(0f, 1f); syncHex(); true }
                                                Key.DirectionUp -> { value = (value + 0.04f).coerceIn(0f, 1f); syncHex(); true }
                                                Key.DirectionDown -> { value = (value - 0.04f).coerceIn(0f, 1f); syncHex(); true }
                                                // 方向键全用于调色，确认键去下一项（色相条），不困在色盘里
                                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                                    focusManager.moveFocus(FocusDirection.Down); true
                                                }
                                                else -> false
                                            }
                                        }
                                        .focusable()
                                } else Modifier,
                            )
                            .pointerInput(Unit) {
                                fun pick(p: Offset) {
                                    sat = (p.x / size.width).coerceIn(0f, 1f)
                                    value = 1f - (p.y / size.height).coerceIn(0f, 1f)
                                    hex = Color.hsv(hue, sat, value).toArgb().toHexColor()
                                }
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    pick(down.position)
                                    down.consume()
                                    drag(down.id) { change ->
                                        pick(change.position)
                                        change.consume()
                                    }
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                if (tvFocus && svFocused) {
                                    drawOutline(
                                        RoundedCornerShape(12.dp).createOutline(size, layoutDirection, this),
                                        Color.White, style = Stroke(2.5.dp.toPx()),
                                    )
                                }
                                val center = Offset(sat * size.width, (1f - value) * size.height)
                                drawCircle(Color.Black.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = center, style = Stroke(4.dp.toPx()))
                                drawCircle(Color.White, radius = 11.dp.toPx(), center = center, style = Stroke(2.5.dp.toPx()))
                            },
                    )
                    Spacer(Modifier.height(14.dp))
                    if (tvFocus) {
                        Text(
                            "方向键调饱和度/明度，确认键下一项",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.horizontalGradient(HueStops))
                            .then(
                                if (tvFocus) {
                                    Modifier
                                        .onFocusChanged { hueFocused = it.isFocused }
                                        .onKeyEvent { event ->
                                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                                            when (event.key) {
                                                Key.DirectionLeft -> { hue = (hue - 6f).coerceIn(0f, 360f); syncHex(); true }
                                                Key.DirectionRight -> { hue = (hue + 6f).coerceIn(0f, 360f); syncHex(); true }
                                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                                    focusManager.moveFocus(FocusDirection.Down); true
                                                }
                                                else -> false
                                            }
                                        }
                                        .focusable()
                                } else Modifier,
                            )
                            .pointerInput(Unit) {
                                fun pick(p: Offset) {
                                    hue = (p.x / size.width).coerceIn(0f, 1f) * 360f
                                    hex = Color.hsv(hue, sat, value).toArgb().toHexColor()
                                }
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    pick(down.position)
                                    down.consume()
                                    drag(down.id) { change ->
                                        pick(change.position)
                                        change.consume()
                                    }
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                if (tvFocus && hueFocused) {
                                    drawOutline(
                                        RoundedCornerShape(11.dp).createOutline(size, layoutDirection, this),
                                        Color.White, style = Stroke(2.5.dp.toPx()),
                                    )
                                }
                                val r = size.height / 2f
                                val x = (hue / 360f * size.width).coerceIn(r, size.width - r)
                                drawCircle(Color.hsv(hue, 1f, 1f), radius = r - 3.dp.toPx(), center = Offset(x, r))
                                drawCircle(Color.White, radius = r - 2.dp.toPx(), center = Offset(x, r), style = Stroke(2.5.dp.toPx()))
                            },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(color)
                                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        OutlinedTextField(
                            value = hex,
                            onValueChange = { text ->
                                hex = text.take(7)
                                val digits = text.trim().removePrefix("#")
                                if (digits.length == 6) {
                                    parseHexColor(digits)?.let { argb ->
                                        val (h, s, v) = Color(argb).toHsv()
                                        hue = h
                                        sat = s
                                        value = v
                                    }
                                }
                            },
                            singleLine = true,
                            label = { Text("HEX") },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = scheme.onSurface),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).then(if (tvFocus) Modifier.tvHasFocusRing(RoundedCornerShape(10.dp)) else Modifier),
                        )
                    }
                    preview(color)
                }
            },
            confirmButton = {
                TextButton(onClick = { onConfirm(color.toArgb()) }, modifier = if (tvFocus) Modifier.tvHasFocusRing(RoundedCornerShape(999.dp)) else Modifier) { Text(confirmText, color = scheme.primary) }
            },
            dismissButton = { TextButton(onClick = onDismiss, modifier = if (tvFocus) Modifier.tvHasFocusRing(RoundedCornerShape(999.dp)) else Modifier) { Text("取消") } },
        )
    }
}

