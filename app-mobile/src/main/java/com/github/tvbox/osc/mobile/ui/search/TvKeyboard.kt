package com.github.tvbox.osc.mobile.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** TV 专用包统一判定（不再猜 uiMode/最小边） */
fun isTvDevice(): Boolean = com.github.tvbox.osc.mobile.ui.theme.isTvUi()

private data class KbKey(val label: String, val span: Int = 1, val primary: Boolean = false, val action: Int)

/**
 * TV 拼音首字母键盘：显式网格焦点链，每钮可达（含删除/清空/空格/0-9/搜索）。
 * 四方向：行内左右、行间上下（按列对齐）；最左列左键停住、最右列右键经 onExitRight
 * 进右栏（无词→热搜、有结果→来源栏选中行，由调用方按状态决定）；首行上/末行下停住不丢焦。
 * 焦点态单层：聚焦实心白深字；「搜索」非焦点只淡底，不与海报白边构成双焦点。
 * 文字单行不裁：钮宽由 396dp 栏宽保证，中文钮 15sp。
 */
@Composable
fun TvPinyinKeyboard(
    input: String,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    onExitRight: () -> Unit = {},
    /** 只有首次进搜索才落 A；从海报/来源返回时由调用方恢复原焦点，这里不抢 */
    autoFocus: Boolean = true,
) {
    // action: 0=字母/数字(label) 1=删除 2=清空 4=空格 5=搜索
    val rows = remember {
        listOf(
            "ABCDEFG".map { KbKey(it.toString(), action = 0) },
            "HIJKLMN".map { KbKey(it.toString(), action = 0) },
            "OPQRSTU".map { KbKey(it.toString(), action = 0) },
            "VWXYZ".map { KbKey(it.toString(), action = 0) } + listOf(KbKey("删除", action = 1), KbKey("清空", action = 2)),
            "1234567".map { KbKey(it.toString(), action = 0) },
            listOf(KbKey("8", action = 0), KbKey("9", action = 0), KbKey("0", action = 0),
                KbKey("空格", span = 2, action = 4), KbKey("搜索", span = 2, primary = true, action = 5)),
        )
    }
    val requesters = remember { rows.map { row -> row.map { FocusRequester() } } }
    // 进页初始焦点落首键 A（不落上次停留键：进页是新组合无停留记忆，且停留键可能是
    // 删除/清空/搜索，误按 OK 有副作用；A 位置确定、安全）。初始焦点与网格导航共用
    // requesters[0][0]（旧版独立 firstKey 导致离开 A 后回不去）。
    // 单次延迟请求会被页面切换时序吞掉且无重试（请求失败/旧页销毁清焦后焦点无着落），
    // 故短窗内重试到落焦为止；任一键已聚焦（用户已在键盘上移动）立即停，不拽回 A。
    var keyboardHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(autoFocus) {
        if (!autoFocus) return@LaunchedEffect
        for (wait in listOf(0L, 120L, 300L)) {
            if (wait > 0) delay(wait)
            if (keyboardHasFocus) break
            if (runCatching { requesters[0][0].requestFocus() }.getOrDefault(false)) break
        }
    }
    fun colStart(row: Int, idx: Int) = rows[row].take(idx).sumOf { it.span }
    fun target(row: Int, col: Int): FocusRequester {
        val r = row.coerceIn(0, rows.lastIndex)
        var acc = 0
        for ((i, k) in rows[r].withIndex()) {
            if (col < acc + k.span) return requesters[r][i]
            acc += k.span
        }
        return requesters[r].last()
    }
    // 键高按可用高自适应（上限 48dp）：旧版 6 行固定 48dp 共 334dp，
    // 360dp 高的 TV 屏内容区只有约 284dp，末行（8/9/0/空格/搜索）被裁出屏外。
    // 调用方须给键盘有界高度（weight(1f)），这里按 maxHeight 反算键高保证整键盘可见。
    BoxWithConstraints(
        modifier.fillMaxWidth().onFocusChanged { keyboardHasFocus = it.hasFocus },
    ) {
    val keyHeight = ((maxHeight - 46.dp) / rows.size).coerceIn(28.dp, 48.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { c, k ->
                    var focused by remember { mutableStateOf(false) }
                    val col = colStart(r, c)
                    val isRightEdge = col + k.span >= 7
                    Box(
                        Modifier
                            .weight(k.span.toFloat())
                            .height(keyHeight)
                            .focusRequester(requesters[r][c])
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                    Key.DirectionLeft -> {
                                        if (c == 0) true else { runCatching { requesters[r][c - 1].requestFocus() }; true }
                                    }
                                    Key.DirectionRight -> {
                                        if (isRightEdge) { onExitRight(); true }
                                        else { runCatching { requesters[r][c + 1].requestFocus() }; true }
                                    }
                                    Key.DirectionUp -> {
                                        if (r == 0) true else { runCatching { target(r - 1, col).requestFocus() }; true }
                                    }
                                    Key.DirectionDown -> {
                                        if (r == rows.lastIndex) true else { runCatching { target(r + 1, col).requestFocus() }; true }
                                    }
                                    else -> false
                                }
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    focused -> Color.White
                                    k.primary -> Color(0xFF28313F)
                                    else -> Color(0xFF1F2631)
                                }
                            )
                            .border(1.dp, if (focused) Color.Transparent else Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                when (k.action) {
                                    0 -> onInput(input + k.label.lowercase())
                                    1 -> onInput(input.dropLast(1))
                                    2 -> onInput("")
                                    4 -> onInput("$input ")
                                    else -> onSubmit()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            k.label,
                            fontSize = if (k.label.length > 1) 15.sp else 18.sp,
                            fontWeight = if (focused || k.primary) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (focused) Color(0xFF0E1116) else Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
    }
}
