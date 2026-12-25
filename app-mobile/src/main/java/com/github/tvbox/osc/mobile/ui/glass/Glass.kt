package com.github.tvbox.osc.mobile.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.tvbox.osc.mobile.ui.theme.FluentColors
import dev.chrisbanes.haze.HazeState

/**
 * 流畅版：原毛玻璃/液态玻璃容器全部改为实心色块（API 不变）。
 * 无实时模糊、无折射、无高光叠层，弱 GPU 只画一块纯色+1dp 描边。
 */
@Composable
fun GlassSurface(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    radius: Dp = 24.dp,
    tint: Color = FluentColors.Surface,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.clip(shape).background(FluentColors.Surface)
            .border(1.dp, FluentColors.Line, shape),
        content = content,
    )
}

@Composable
fun LiquidGlass(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    tint: Color = FluentColors.Surface,
    specularIntensity: Float = 0.18f,
    chromaticAberration: Float = 0.12f,
    ambientResponse: Float = 0.18f,
    interactionSource: InteractionSource? = null,
    light: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.clip(shape).background(FluentColors.Surface)
            .border(1.dp, FluentColors.Line, shape),
        content = content,
    )
}
