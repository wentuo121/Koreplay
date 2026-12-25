package com.github.tvbox.osc.mobile.ui.player

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * TV 播放器小窗统一「月光磨砂」：
 * 浅色主题是珍珠白半透明玻璃，深色主题是烟灰半透明玻璃。
 * 不做全屏实时模糊（电视弱 GPU 会掉帧），用多层渐变光晕 + 顶部高光 + 细描边模拟磨砂，
 * 视频画面能透一点出来，文字仍保持高对比。
 */
@Immutable
internal data class TvFrostedPalette(
    val dark: Boolean,
    val label: Color,
    val secondary: Color,
    val tertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val separator: Color,
    val fill: Color,
    val fillStrong: Color,
    val base: List<Color>,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
    val edge: List<Color>,
    val scrim: Color,
)

@Composable
internal fun rememberTvFrostedPalette(): TvFrostedPalette {
    // 流畅版播放器小窗：实心深色面板（学 Infuse 极简），无磨砂/光晕/半透明叠层。
    // 控件在视频上靠实底保证对比度，GPU 只画纯色。
    return remember {
        TvFrostedPalette(
            dark = true,
            label = Color(0xFFF2F5F9),
            secondary = Color(0xFFA7B0BE),
            tertiary = Color(0xFF7C8798),
            accent = Color(0xFF4CC9F0),
            onAccent = Color(0xFF06222E),
            separator = Color(0xFF2C3542),
            fill = Color(0xFF1F2631),
            fillStrong = Color(0xFF28313F),
            base = listOf(Color(0xFF171C24), Color(0xFF171C24), Color(0xFF171C24)),
            glowA = Color.Transparent,
            glowB = Color.Transparent,
            glowC = Color.Transparent,
            edge = listOf(Color(0xFF2C3542), Color(0xFF2C3542), Color(0xFF2C3542)),
            scrim = Color.Black.copy(alpha = 0.55f),
        )
    }
}

/** 把小窗内部的 Material 配色同步到磨砂明暗，行/滑杆/开关/输入框不用逐个改色。 */
@Composable
internal fun TvFrostedTheme(
    palette: TvFrostedPalette = rememberTvFrostedPalette(),
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val base = MaterialTheme.colorScheme
    val scheme = remember(base, palette) {
        base.copy(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accent.copy(alpha = if (palette.dark) 0.28f else 0.14f),
            onPrimaryContainer = palette.label,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.fill,
            onSecondaryContainer = palette.label,
            background = palette.base[1],
            onBackground = palette.label,
            surface = palette.base[0],
            onSurface = palette.label,
            surfaceVariant = palette.fill,
            onSurfaceVariant = palette.secondary,
            surfaceContainerLowest = palette.base[0],
            surfaceContainerLow = palette.base[0],
            surfaceContainer = palette.base[1],
            surfaceContainerHigh = palette.fill,
            surfaceContainerHighest = palette.fillStrong,
            outline = palette.tertiary,
            outlineVariant = palette.separator,
            inverseSurface = palette.label,
            inverseOnSurface = if (palette.dark) Color(0xFF172033) else Color.White,
            scrim = palette.scrim,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, content = content)
}

/** AlertDialog 专用：TV 上返回磨砂外壳，手机返回空修饰（保持原样）。 */
@Composable
internal fun tvFrostedDialogModifier(shape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)): Modifier {
    if (!panelTvFocusEnabled()) return Modifier
    return Modifier.tvFrostedGlass(shape, rememberTvFrostedPalette())
}

/** AlertDialog 专用容器色：TV 上透明（底由磨砂外壳画），手机返回 null 用原色。 */
@Composable
internal fun tvFrostedDialogContainer(): Color? =
    if (panelTvFocusEnabled()) Color.Transparent else null

internal fun Modifier.tvFrostedGlass(shape: Shape, palette: TvFrostedPalette): Modifier = this
    .clip(shape)
    .background(palette.base[0])
    .border(1.dp, palette.separator, shape)
