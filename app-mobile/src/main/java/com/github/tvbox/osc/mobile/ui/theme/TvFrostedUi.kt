package com.github.tvbox.osc.mobile.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color

/**
 * FeiPlay TV 流畅版全局色板：实心深色，无液态玻璃/磨砂/光晕/半透明叠层。
 * 学 tvOS 的只有焦点纪律（单焦点、即时响应、缩放克制），不学它的材质——
 * 实时模糊和大面积半透明在 RK3528 这类盒子上就是掉帧源。
 * 背景一张静态纯色，卡片实心色块分层，焦点统一白（四套主题都不变）。
 * 函数名沿用旧名，调用方不用改。
 */

/** TV 专用包强制为真，不靠 uiMode/最小边猜测（通用固件盒子会猜错）。 */
fun isTvUi(): Boolean = true

/** 流畅版四套实心深色主题（旧主题不用了，专为流畅版新做）。零模糊零玻璃，焦点统一白不变。 */
enum class FluentTheme(val label: String, val desc: String, val palette: FluentPalette) {
    DEEP_SEA("深海蓝", "现行 · 冷静蓝灰", FluentPalette(
        background = Color(0xFF0E1116), surface = Color(0xFF171C24),
        surfaceHigh = Color(0xFF1F2631), surfaceHighest = Color(0xFF28313F),
        text = Color(0xFFF2F5F9), textSub = Color(0xFFA7B0BE),
        accent = Color(0xFF4CC9F0), onAccent = Color(0xFF06222E),
        line = Color(0xFF2C3542), primaryContainer = Color(0xFF17394A),
        tertiary = Color(0xFFFFB86B), onTertiary = Color(0xFF2E1A06),
        tertiaryContainer = Color(0xFF3A2A17), outline = Color(0xFF46536A),
    )),
    GRAPHITE("石墨黑", "纯黑底 · 琥珀点缀", FluentPalette(
        background = Color(0xFF0B0B0D), surface = Color(0xFF161619),
        surfaceHigh = Color(0xFF1F1F23), surfaceHighest = Color(0xFF2A2A30),
        text = Color(0xFFF4F4F5), textSub = Color(0xFFA8A8B0),
        accent = Color(0xFFF5B63F), onAccent = Color(0xFF241A05),
        line = Color(0xFF2E2E34), primaryContainer = Color(0xFF3A2C10),
        tertiary = Color(0xFF4CC9F0), onTertiary = Color(0xFF06222E),
        tertiaryContainer = Color(0xFF17394A), outline = Color(0xFF4A4A52),
    )),
    INK_GREEN("墨绿", "深绿底 · 翡翠强调", FluentPalette(
        background = Color(0xFF0A120E), surface = Color(0xFF12201A),
        surfaceHigh = Color(0xFF1A2D23), surfaceHighest = Color(0xFF243B2F),
        text = Color(0xFFEDF5F0), textSub = Color(0xFFA3B8AC),
        accent = Color(0xFF3ED598), onAccent = Color(0xFF052E1E),
        line = Color(0xFF264435), primaryContainer = Color(0xFF123B2A),
        tertiary = Color(0xFFFFC46B), onTertiary = Color(0xFF2E1F06),
        tertiaryContainer = Color(0xFF3A2E17), outline = Color(0xFF3D6350),
    )),
    WINE("暗紫红", "酒红底 · 玫瑰强调", FluentPalette(
        background = Color(0xFF140D12), surface = Color(0xFF21141D),
        surfaceHigh = Color(0xFF2D1C28), surfaceHighest = Color(0xFF3B2634),
        text = Color(0xFFF7EEF3), textSub = Color(0xFFBCA6B4),
        accent = Color(0xFFF06BA8), onAccent = Color(0xFF2E0A1A),
        line = Color(0xFF40293A), primaryContainer = Color(0xFF471A30),
        tertiary = Color(0xFFFFB86B), onTertiary = Color(0xFF2E1A06),
        tertiaryContainer = Color(0xFF3A2A17), outline = Color(0xFF5E3D52),
    )),
}

data class FluentPalette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val text: Color,
    val textSub: Color,
    val accent: Color,
    val onAccent: Color,
    val line: Color,
    val primaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val outline: Color,
)

/**
 * 当前主题色板。状态驱动：切换主题时所有在组合里读过它的地方自动重组，
 * 全应用即时生效，不用重启。持久化在 ThemeConfig.fluentTheme（Hawk）。
 */
object FluentColors {
    var theme: FluentTheme by mutableStateOf(FluentTheme.DEEP_SEA)
        private set

    fun apply(theme: FluentTheme) {
        if (this.theme != theme) this.theme = theme
    }

    private val p: FluentPalette get() = theme.palette

    val Background: Color get() = p.background
    val Surface: Color get() = p.surface
    val SurfaceHigh: Color get() = p.surfaceHigh
    val SurfaceHighest: Color get() = p.surfaceHighest
    val Text: Color get() = p.text
    val TextSub: Color get() = p.textSub
    val Accent: Color get() = p.accent
    val OnAccent: Color get() = p.onAccent
    val Line: Color get() = p.line
}

fun tvFrostedScheme(base: ColorScheme, dark: Boolean): ColorScheme {
    val p = FluentColors.theme.palette
    return base.copy(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.primaryContainer,
        onPrimaryContainer = p.text,
        secondary = p.accent,
        onSecondary = p.onAccent,
        secondaryContainer = p.surfaceHigh,
        onSecondaryContainer = p.text,
        tertiary = p.tertiary,
        onTertiary = p.onTertiary,
        tertiaryContainer = p.tertiaryContainer,
        onTertiaryContainer = p.text,
        background = p.background,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceHigh,
        onSurfaceVariant = p.textSub,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = p.background,
        surfaceContainerLow = p.surface,
        surfaceContainer = p.surface,
        surfaceContainerHigh = p.surfaceHigh,
        surfaceContainerHighest = p.surfaceHighest,
        outline = p.outline,
        outlineVariant = p.line,
        inverseSurface = p.text,
        inverseOnSurface = p.background,
        scrim = Color.Black.copy(alpha = 0.55f),
    )
}

/** 根层背景：静态纯色只画一次，焦点移动不重绘整屏；换主题时随色板重画。 */
fun Modifier.tvAmbientBackdrop(dark: Boolean): Modifier = drawWithCache {
    val bg = FluentColors.Background
    onDrawBehind { drawRect(bg) }
}
