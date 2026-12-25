package com.github.tvbox.osc.mobile.ui.tmdb

import com.github.tvbox.osc.mobile.ui.theme.isTvUi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

/**
 * 内容区块依次浮现：延迟 = index * 55ms，400ms easeOutCubic，同时淡入 + 上浮 16dp。
 */
@Composable
fun TmdbStaggeredReveal(
    index: Int,
    offsetDp: Float = 16f,
    content: @Composable () -> Unit,
) {
    if (isTvUi()) { content(); return } // 流畅版 TV：区块直接出现，不做错峰浮现动画
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 55L)
        started = true
    }
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(
            durationMillis = 400,
            easing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f), // easeOutCubic
        ),
        label = "tmdbReveal",
    )
    Box(
        Modifier
            .alpha(progress)
            .graphicsLayer { translationY = (1f - progress) * offsetDp * density },
    ) { content() }
}
