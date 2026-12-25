@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.github.tvbox.osc.mobile.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.settings.LocalSettingsExitLeft
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 播放器控件的小面板组件。
 * ProMenuPopover：贴着触发按钮的最小弹出菜单（倍速/画面/切换播放器这类单项选择），深色 0xF014171B、圆角 18，一行一项，宽度适应内容。
 * ProSettingRow/ProSettingSlider：弹幕设置面板的开关行和滑条行。
 */

/** 菜单选中蓝 */
internal val ProSelectedBlue = Color.White

/**
 * 最小弹出菜单：不占满屏、不带遮罩，点空白处关闭，采用深色、圆角 18。
 * 横屏全屏屏高只有 360dp：菜单限高可滚动，选项多且屏够宽时排两列，避免一列竖条顶出屏幕。
 */
@Composable
internal fun ProMenuPopover(
    alignment: Alignment,
    offsetY: Dp,
    items: List<ProOption>,
    onDismiss: () -> Unit,
    visible: Boolean = true,
) {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val screenH = configuration.screenHeightDp.dp
    val screenW = configuration.screenWidthDp.dp
    // 菜单底边留 offsetY 的空间，顶上再留 24dp，超出的部分内部滚动
    val maxMenuH = (screenH - 140.dp).coerceAtLeast(160.dp)
    val twoColumns = items.size > 5 && screenW >= 420.dp
    val tvFrosted = panelTvFocusEnabled()
    val frosted = rememberTvFrostedPalette()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                // 遮罩不进焦点链：旧版全屏隐形可聚焦，方向键逃出菜单落遮罩看不见焦点
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = MutableInteractionSource(),
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = visible,
            enter = com.github.tvbox.osc.mobile.ui.anim.AppMotion.scrimEnter(),
            exit = com.github.tvbox.osc.mobile.ui.anim.AppMotion.scrimExit(),
            modifier = Modifier.align(alignment),
        ) {
        val cinema = PlaybackPrefs.iosPanels()
        val shape = RoundedCornerShape(if (tvFrosted) 22.dp else if (cinema) 14.dp else 18.dp)
        Column(
            Modifier
                .offset(y = offsetY)
                .padding(horizontal = 12.dp)
                .widthIn(min = if (cinema) 180.dp else 148.dp, max = 260.dp)
                .heightIn(max = maxMenuH)
                .then(
                    if (tvFrosted) {
                        Modifier.tvFrostedGlass(shape, frosted)
                    } else {
                        Modifier.clip(shape)
                            .background(if (cinema) Color(0xF21C1C1E) else Color(0xF014171B))
                            .then(if (cinema) Modifier.border(0.5.dp, Color(0x26FFFFFF), shape) else Modifier)
                    },
                )
                .verticalScroll(rememberScrollState())
                .padding(vertical = if (cinema && !tvFrosted) 0.dp else 6.dp)
                // 菜单内焦点陷阱：四向不逃到坞/遮罩，返回键关菜单回原坞钮
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup(),
        ) {
            if (twoColumns) {
                items.chunked(2).forEachIndexed { rowIndex, rowItems ->
                    Row(Modifier.fillMaxWidth()) {
                        rowItems.forEachIndexed { colIndex, item ->
                            ProMenuCell(
                                item, modifier = Modifier.weight(1f),
                                autoFocus = items.none { it.selected } && rowIndex == 0 && colIndex == 0,
                            )
                        }
                        repeat(2 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                items.forEachIndexed { index, item ->
                    // 影院样式：iOS 菜单行间细分隔线
                    if ((cinema || tvFrosted) && index > 0) {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(0.5.dp)
                                .background(if (tvFrosted) frosted.separator else Color(0x1FFFFFFF)),
                        )
                    }
                    ProMenuCell(item, autoFocus = items.none { it.selected } && index == 0)
                }
            }
        }
        }
    }
}

@Composable
private fun ProMenuCell(item: ProOption, modifier: Modifier = Modifier, autoFocus: Boolean = false) {
    val cinema = PlaybackPrefs.iosPanels()
    val tvFrosted = panelTvFocusEnabled()
    val frosted = rememberTvFrostedPalette()
    val selectedColor = if (tvFrosted) frosted.accent else if (cinema) Color.White else ProSelectedBlue
    // 遥控：选中项打开即落焦点（倍速之前根本选不了就是没人接焦点），焦点白底
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(item.selected, autoFocus) {
        // 无选中项（自定义倍速/无选中轨）落第一项，不能整菜单无焦点
        if (item.selected || autoFocus) { delay(140); runCatching { requester.requestFocus() } }
    }
    Row(
        modifier
            .fillMaxWidth()
            .focusRequester(requester)
            .tvFocusHighlight(RoundedCornerShape(10.dp), scaleAmount = 1f, outlineInset = 3.dp)
            .onFocusChanged { focused = it.isFocused }
            .then(if (tvFrosted) Modifier.padding(horizontal = 6.dp) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) Color.White else Color.Transparent)
            .clickable { item.onClick() }
            .padding(
                start = 14.dp,
                end = 12.dp,
                top = if (cinema) 12.dp else 9.dp,
                bottom = if (cinema) 12.dp else 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item.icon?.let { icon ->
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    focused -> Color(0xFF141433)
                    item.selected -> selectedColor
                    tvFrosted -> frosted.secondary
                    else -> Color(0xC2FFFFFF)
                },
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = item.title,
            color = when {
                focused -> Color(0xFF141433)
                item.selected -> selectedColor
                tvFrosted -> frosted.label
                else -> Color.White
            },
            fontSize = if (cinema) 15.sp else 13.sp,
            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (item.selected) {
            Spacer(Modifier.width(6.dp))
            Icon(
                if (cinema) Icons.Rounded.Check else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (focused) Color(0xFF141433) else selectedColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** 菜单项：icon 可空（倍速/画面这类纯文字选项不配图标） */
internal data class ProOption(
    val title: String,
    val selected: Boolean,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
)

/**
 * 设置面板里的开关行（仅弹幕设置/特效在用）。
 * 遥控单焦点停靠：整行一个停靠点画白框，内层开关只作显示+触摸（canFocus=false），
 * 不再出现「行一个焦点、开关又一个焦点」双停靠、经典版内层 Switch 无白框；
 * 左键关、右键开、确认键切换。登记面板初始焦点候选，打开面板落第一行开关。
 */
@Composable
internal fun ProSwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    // 左/右键直接定开关状态；已关再按左：在设置右栏回左栏（同滑杆到界），播放器面板内吞键停住
    val exitLeft = LocalSettingsExitLeft.current
    val switchKeys = Modifier.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> {
                if (checked) { onChange(false); true }
                else if (exitLeft != null) exitLeft.invoke()
                else true
            }
            Key.DirectionRight -> { if (!checked) onChange(true); true }
            else -> false
        }
    }
    if (com.github.tvbox.osc.mobile.ui.theme.isModernUi()) {
        val palette = com.github.tvbox.osc.mobile.ui.modern.modernPalette()
        Row(
            Modifier.fillMaxWidth().height(50.dp)
                .panelInitialFocus()
                .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 3.dp)
                .then(switchKeys)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, color = palette.label, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Box(Modifier.focusProperties { canFocus = false }) {
                com.github.tvbox.osc.mobile.ui.modern.ModernSwitch(checked = checked, onCheckedChange = onChange)
            }
        }
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .panelInitialFocus()
            .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 3.dp)
            .then(switchKeys)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.focusProperties { canFocus = false }) {
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

/**
 * 设置面板里的滑条行：标签（含当前值）+ 重置，下面是粗轨道滑条。
 * trackHeight 10、滑块半径 6。
 * 拖动全程连续无档位吸附，onChange 实时预览，onCommit 松手/点按才提交。
 */
@Composable
internal fun ProSettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onReset: () -> Unit,
    onChange: (Float) -> Unit,
    onCommit: (Float) -> Unit = {},
    autoFocus: Boolean = false,
    /** 遥控左右键步长；整数滑杆必须传 1f，否则全程/20 被 toInt 截断会卡住调不动 */
    step: Float? = null,
    /**
     * 弹幕面板单停靠：整根滑杆一个焦点停靠点，「重置」不再单独吃焦
     * （旧版上下键会落进重置小钮、左右键在重置上不调值），改确认键重置，触摸点重置仍可用。
     * 亮度/字幕不传，保持原样。
     */
    remoteReset: Boolean = false,
    /** 基准刻度位置（0~1），亮度 50% 用；null 不画。 */
    baselineFraction: Float? = null,
    /** TV 亮度小窗选中版：橙色粗轨 + 白钮橙圈；null 走原样式。 */
    accentColor: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val modern = com.github.tvbox.osc.mobile.ui.theme.isModernUi()
    val palette = com.github.tvbox.osc.mobile.ui.modern.modernPalette()
    val modernTrack = palette.fillStrong
    val modernAccent = palette.accent
    var sliderFocused by remember { mutableStateOf(false) }
    val sliderRequester = remember { FocusRequester() }
    // 嵌在 TV 设置右栏时非空：左键到界回左栏；播放器面板内为 null，保持到界吞键
    val exitLeft = LocalSettingsExitLeft.current
    LaunchedEffect(autoFocus) {
        if (autoFocus) { delay(160); runCatching { sliderRequester.requestFocus() } }
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp)
            .panelInitialFocus()
            .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
            .onFocusChanged { sliderFocused = it.isFocused }
            .onKeyEvent { event ->
                // 遥控左右键调滑杆（特效密度这类条之前选不中/调不了）
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (remoteReset && event.key in listOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)) {
                    onReset(); return@onKeyEvent true
                }
                val dir = when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> return@onKeyEvent false
                }
                val atBound = (dir < 0 && value <= range.start) ||
                    (dir > 0 && value >= range.endInclusive)
                if (atBound) {
                    // 设置右栏内到界不吞键：左界回左栏，右界放行几何逃逸；
                    // 播放器面板内保持原样吞掉，焦点不乱跳
                    if (exitLeft == null) return@onKeyEvent true
                    if (dir < 0 && exitLeft.invoke()) return@onKeyEvent true
                    return@onKeyEvent false
                }
                val stepSize = step ?: (range.endInclusive - range.start) / 20f
                val next = (value + dir * stepSize).coerceIn(range.start, range.endInclusive)
                onChange(next); onCommit(next); true
            }
            .focusRequester(sliderRequester)
            .focusable()
            .padding(horizontal = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (modern) {
                // 现代：标题在左、当前值在右（次要色），「重置」是小胶囊
                Text(label, color = palette.label, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(valueLabel, color = palette.secondary, fontSize = 14.sp, modifier = Modifier.padding(end = 10.dp))
                Text(
                    "重置",
                    color = palette.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .then(if (remoteReset) Modifier.focusProperties { canFocus = false } else Modifier)
                        .tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.accentSoft)
                        .clickable(onClick = onReset)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else {
                Text(
                    text = "$label $valueLabel",
                    color = scheme.onSurface,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onReset,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.height(28.dp)
                        .then(if (remoteReset) Modifier.focusProperties { canFocus = false } else Modifier),
                ) {
                    Text("重置", color = scheme.primary, fontSize = 12.sp)
                }
            }
        }
        val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        Canvas(
            Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                .height(36.dp)
                .testTag("proSettingSliderTrack")
                .pointerInput(range) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var latest = value
                        var dragging = false
                        val slop = viewConfiguration.touchSlop
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            // 面板滚动已经接管这次手势，滑条让路
                            if (event.changes.any { it.isConsumed }) return@awaitEachGesture
                            if (!change.pressed) {
                                val moved = (change.position - down.position).getDistance()
                                if (dragging) {
                                    onCommit(latest)
                                } else if (moved <= slop) {
                                    latest = fractionToValue(change.position.x / size.width, range)
                                    onChange(latest)
                                    onCommit(latest)
                                }
                                return@awaitEachGesture
                            }
                            if (!dragging) {
                                val dx = abs(change.position.x - down.position.x)
                                val dy = abs(change.position.y - down.position.y)
                                // 只有横向领先才归滑条，竖直方向留给滚动
                                if (dx <= slop || dx <= dy) continue
                                dragging = true
                            }
                            change.consume()
                            latest = fractionToValue(change.position.x / size.width, range)
                            onChange(latest)
                        }
                        if (dragging) onCommit(latest)
                    }
                },
        ) {
            val centerY = size.height / 2f
            if (accentColor != null) {
                // 选中版亮度窗：橙色粗轨、白钮橙圈、深色基准刻度
                val track = 12.dp.toPx()
                val knob = if (sliderFocused) 13.dp.toPx() else 11.dp.toPx()
                val x = (size.width * fraction).coerceIn(knob, size.width - knob)
                drawLine(Color(0xFFE3EAF6), Offset(0f, centerY), Offset(size.width, centerY), track, StrokeCap.Round)
                drawLine(accentColor, Offset(0f, centerY), Offset(x, centerY), track, StrokeCap.Round)
                baselineFraction?.let { base ->
                    val bx = size.width * base.coerceIn(0f, 1f)
                    drawLine(
                        Color(0xFF172033),
                        Offset(bx, centerY - 13.dp.toPx()),
                        Offset(bx, centerY + 13.dp.toPx()),
                        2.5.dp.toPx(),
                        StrokeCap.Round,
                    )
                }
                drawCircle(Color.White, knob, Offset(x, centerY))
                drawCircle(accentColor, knob, Offset(x, centerY), style = Stroke(width = 3.dp.toPx()))
                return@Canvas
            }
            if (modern) {
                // iOS 滑条：4 的细轨 + 带投影的白色圆钮
                val track = 4.dp.toPx()
                val knob = if (sliderFocused) 15.dp.toPx() else 12.dp.toPx()
                val x = (size.width * fraction).coerceIn(knob, size.width - knob)
                drawLine(modernTrack, Offset(0f, centerY), Offset(size.width, centerY), track, StrokeCap.Round)
                drawLine(modernAccent, Offset(0f, centerY), Offset(x, centerY), track, StrokeCap.Round)
                baselineFraction?.let { base ->
                    val bx = size.width * base.coerceIn(0f, 1f)
                    drawLine(
                        palette.secondary.copy(alpha = 0.75f),
                        Offset(bx, centerY - 9.dp.toPx()),
                        Offset(bx, centerY + 9.dp.toPx()),
                        2.dp.toPx(),
                        StrokeCap.Round,
                    )
                }
                drawCircle(Color.Black.copy(alpha = 0.14f), knob + 1.dp.toPx(), Offset(x, centerY + 1.5.dp.toPx()))
                drawCircle(Color.White, knob, Offset(x, centerY))
                // 浅色磨砂上白钮加一圈强调色描边，远看不丢
                drawCircle(modernAccent.copy(alpha = 0.55f), knob, Offset(x, centerY), style = Stroke(width = 1.5.dp.toPx()))
                return@Canvas
            }
            val track = 10.dp.toPx()
            val radius = if (sliderFocused) 10.dp.toPx() else 6.dp.toPx()
            drawLine(
                color = scheme.inverseOnSurface,
                start = Offset(0f, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = track,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = scheme.primary,
                start = Offset(0f, centerY),
                end = Offset(size.width * fraction, centerY),
                strokeWidth = track,
                cap = StrokeCap.Round,
            )
            baselineFraction?.let { base ->
                val bx = size.width * base.coerceIn(0f, 1f)
                drawLine(
                    scheme.onSurfaceVariant.copy(alpha = 0.8f),
                    Offset(bx, centerY - 11.dp.toPx()),
                    Offset(bx, centerY + 11.dp.toPx()),
                    2.dp.toPx(),
                    StrokeCap.Round,
                )
            }
            drawCircle(
                color = scheme.primary,
                radius = radius,
                center = Offset((size.width * fraction).coerceIn(radius, size.width - radius), centerY),
            )
        }
    }
}

private fun fractionToValue(fraction: Float, range: ClosedFloatingPointRange<Float>): Float {
    val f = fraction.coerceIn(0f, 1f)
    return range.start + f * (range.endInclusive - range.start)
}
