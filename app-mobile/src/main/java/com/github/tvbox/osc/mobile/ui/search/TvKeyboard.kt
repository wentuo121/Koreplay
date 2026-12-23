package com.github.tvbox.osc.mobile.ui.search

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import kotlinx.coroutines.delay

/** 是否电视/盒子：leanback uiMode，或大屏横屏 */
@Composable
fun isTvDevice(): Boolean {
    val config = LocalConfiguration.current
    return (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION ||
        (config.smallestScreenWidthDp >= 540 && config.screenWidthDp > config.screenHeightDp)
}

/**
 * TV 拼音首字母键盘：A-Z 分行，遥控方向选字、确认输入，联想列表在下方接焦点。
 * 不唤起系统输入法。
 */
@Composable
fun TvPinyinKeyboard(
    input: String,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val firstKey = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        runCatching { firstKey.requestFocus() }
    }
    val rows = listOf("ABCDEFG", "HIJKLMN", "OPQRSTU", "VWXYZ")
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { colIndex, ch ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .then(if (rowIndex == 0 && colIndex == 0) Modifier.focusRequester(firstKey) else Modifier)
                            .tvFocusHighlight(RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.surfaceContainerHigh)
                            .clickable { onInput(input + ch.lowercaseChar()) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(ch.toString(), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                }
                if (rowIndex == rows.lastIndex) {
                    // 末行补齐：删除 / 清空 / 搜索
                    TvKey("删除", Modifier.weight(1f)) { onInput(input.dropLast(1)) }
                    TvKey("清空", Modifier.weight(1f)) { onInput("") }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TvKey("0-9", Modifier.weight(1f)) { onInput(input + "0") }
            TvKey("空格", Modifier.weight(2f)) { onInput("$input ") }
            TvKey("搜索", Modifier.weight(2f), primary = true) { onSubmit() }
        }
    }
}

@Composable
private fun TvKey(label: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .height(46.dp)
            .tvFocusHighlight(RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) scheme.primary else scheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) scheme.onPrimary else scheme.onSurface,
        )
    }
}
