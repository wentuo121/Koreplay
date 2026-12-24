package com.github.tvbox.osc.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * 当前页面是否真正可见（保活页被盖住/切走时为 false）。
 * 保活页里的返回键、播放器、定时器、初始焦点都按它门控，
 * 免得隐藏页还在抢返回/出声/空转。默认 true：没被保活容器包住的页面照常。
 */
val LocalPageVisible = compositionLocalOf { true }

/**
 * 页面保活容器：切走只停止放置（不绘制、不命中、不进焦点搜索），
 * 组合、滚动位置、已解码图片、原生 View（海报墙/播放器）全部保留，
 * 切回来零重建。只给「访问过才组合」的页面用，内存随已访页面数增长，
 * 因此只保活导航 tab 与主壳，不保活详情/设置子页等一次性页面。
 */
@Composable
fun KeepAlivePage(visible: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPageVisible provides visible) {
        Box(
            Modifier
                .fillMaxSize()
                // 隐藏页的焦点节点整体退出焦点搜索：方向键几何搜索不会落进看不见的页面，
                // 也不会把焦点「留在」已隐藏的节点上导致整页无焦点
                .then(if (visible) Modifier else Modifier.focusProperties { canFocus = false })
                .then(if (visible) Modifier else Modifier.clearAndSetSemantics {})
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        if (visible) placeable.place(0, 0)
                    }
                },
        ) { content() }
    }
}
