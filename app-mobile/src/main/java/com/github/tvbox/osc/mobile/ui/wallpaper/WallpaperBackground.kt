package com.github.tvbox.osc.mobile.ui.wallpaper

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState

/**
 * 流畅版：壁纸图层关闭，永远实心主题底色。
 * 全屏壁纸图+遮罩+透明卡片是整屏重绘源；设置页仍可进，但不生效到背景。
 */
@Composable
fun WallpaperBackground(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    // 必须给 LocalContentColor：没写 color 的 Text 吃它，缺了默认黑字压深底
    // （搜索结果海报下标题黑字就是这条漏的，上一轮只改了写了颜色的文字）
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(modifier.background(MaterialTheme.colorScheme.background), content = content)
    }
}

val LocalWallpaperBaseScheme = androidx.compose.runtime.staticCompositionLocalOf<ColorScheme?> { null }

@Composable
fun BaseThemeOverlay(content: @Composable () -> Unit) {
    val base = LocalWallpaperBaseScheme.current ?: run {
        content()
        return
    }
    CompositionLocalProvider(LocalWallpaperBaseScheme provides null) {
        MaterialTheme(colorScheme = base) {
            // 嵌套 MaterialTheme 内重申无 indication：全局无灰底/无阴影，焦点只有白框
            CompositionLocalProvider(
                LocalIndication provides com.github.tvbox.osc.mobile.ui.theme.TvNoIndication,
                LocalContentColor provides base.onSurface,
            ) {
                content()
            }
        }
    }
}

@Composable
fun wallpaperSurface(fallback: Color): Color = fallback

@Composable
fun wallpaperCardBorder(): Color = Color.Transparent
