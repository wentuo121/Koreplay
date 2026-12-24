package com.github.tvbox.osc.mobile.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.launch

/**
 * TV 遥控焦点：明显描边 + 轻微放大，并记住上一个焦点。
 * 页面返回时当前焦点节点被销毁，自动把焦点还给进入前那个元素（原位）。
 */
object TvFocusMemory {
    val requesters = LinkedHashMap<Any, FocusRequester>()
    var lastFocused: Any? = null
    var previousFocused: Any? = null
    // 每次有元素真正拿到焦点就 +1；销毁恢复前核对，避免新页面已接管还把焦点抢回旧页
    var focusGeneration: Int = 0
        private set

    fun register(key: Any, requester: FocusRequester) { requesters[key] = requester }

    fun restorePrevious() {
        val target = previousFocused?.let { requesters[it] } ?: return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching { target.requestFocus() }
        }
    }

    fun focused(key: Any) {
        focusGeneration++
        if (lastFocused != key) {
            previousFocused = lastFocused
            lastFocused = key
        }
    }

    fun disposed(key: Any) {
        requesters.remove(key)
        if (lastFocused == key) {
            val targetKey = previousFocused
            lastFocused = targetKey
            previousFocused = null
            val target = targetKey?.let { requesters[it] }
            if (target != null) {
                // 切页/切页签时新页面会自己拿焦点；等一拍确认没人接管再还焦点，
                // 避免把焦点抢回旧元素（例如点「推荐」进详情，焦点被还给首页/导航，
                // 详情页上下左右全不动）。期间只要有任何元素拿到焦点就取消恢复。
                val generationAtDispose = focusGeneration
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    if (lastFocused == targetKey && focusGeneration == generationAtDispose) {
                        runCatching { target.requestFocus() }
                    }
                }, 350)
            }
        } else if (previousFocused == key) {
            previousFocused = null
        }
    }
}

/**
 * 焦点高亮必须画在内容上层：海报卡/胶囊的底图和背景都铺满整个卡面，
 * 用 Modifier.background/border（画在内容下面）描边会被海报图盖住，远看根本认不出选的是哪张。
 * 这里用 drawWithContent 在内容之后叠：白色柔光 + 4.5dp 纯白描边（tvOS 焦点），
 * 描边以卡面边缘为中心跨骑（内侧约 4.5dp，只压海报边缘不压字），外侧落在卡间距里。
 * 放大只走 graphicsLayer，不改布局尺寸，网格不抖。
 */
fun Modifier.tvFocusHighlight(shape: Shape = RoundedCornerShape(12.dp), scaleAmount: Float = 1.04f, outlineInset: Dp = 0.dp): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val key = remember { Any() }
    val requester = remember { FocusRequester() }
    // 只在真正拿到焦点后登记：懒列表滚动时未聚焦卡片不再反复进出登记表；
    // 能被恢复的元素必然聚焦过，登记时机不影响原位恢复
    var registered by remember { mutableStateOf(false) }
    DisposableEffect(key) {
        onDispose { if (registered) TvFocusMemory.disposed(key) }
    }
    val scale by animateFloatAsState(if (focused) scaleAmount.coerceAtMost(1.04f) else 1f, tween(90), label = "tvFocusScale")
    this
        .focusRequester(requester)
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) {
                if (!registered) {
                    registered = true
                    TvFocusMemory.requesters[key] = requester
                }
                TvFocusMemory.focused(key)
            }
        }
        // 未聚焦且缩放回 1 时不挂层：每张卡常驻 graphicsLayer 是滚动掉帧大户
        .then(if (focused) Modifier.zIndex(1f) else Modifier)
        .then(
            if (focused || scale != 1f) {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    shadowElevation = 0f // 性能：焦点无大阴影（弱GPU阴影重绘掉帧）
                    this.shape = shape
                    clip = false
                }
            } else Modifier,
        )
        .drawWithContent {
            drawContent()
            if (focused) {
                // 行内焦点（outlineInset>0）：描边整体内缩，不放大、不跨骑边缘，
                // 免得被分组圆角裁剪只剩上下两条蓝线（更多设置错位就是这么来的）
                val inset = outlineInset.toPx()
                val outline = shape.createOutline(
                    Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f)),
                    layoutDirection, this,
                )
                withTransform({ translate(inset, inset) }) {
                    // 细焦点圈：单层 2.5dp 白边 + 极弱外晕，不做粗边+外圈双层
                                        drawOutline(outline, Color.White, style = Stroke(width = 2.5.dp.toPx()))
                }
            }
        }
}

/** 只读长文可聚焦滚动：上下键按屏滚动，细白框表示焦点（更新日志/免责/关于等）。 */
fun Modifier.tvReadableScroll(state: androidx.compose.foundation.ScrollState): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    this
        .onFocusChanged { focused = it.isFocused }
        .onPreviewKeyEventReadable(state, scope)
        .focusable()
        .drawWithContent {
            drawContent()
            if (focused) drawOutline(
                RoundedCornerShape(12.dp).createOutline(size, layoutDirection, this),
                Color.White, style = Stroke(width = 2.5.dp.toPx()),
            )
        }
}

private fun Modifier.onPreviewKeyEventReadable(
    state: androidx.compose.foundation.ScrollState,
    scope: kotlinx.coroutines.CoroutineScope,
): Modifier = this.onPreviewKeyEvent { e ->
    if (e.type != KeyEventType.KeyDown) false
    else when (e.key) {
        Key.DirectionDown ->
            if (state.canScrollForward) { scope.launchScroll(state, 460f); true } else false
        Key.DirectionUp ->
            if (state.canScrollBackward) { scope.launchScroll(state, -460f); true } else false
        else -> false
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchScroll(
    state: androidx.compose.foundation.ScrollState, delta: Float,
) { launch { state.animateScrollBy(delta) } }

/**
 * 长列表中间焦点规则（Koh 定版）：焦点停中间为标准，往下翻列表跟着滚
 * （焦点不动、内容动），翻到底焦点才接着往下走；没到底以中间为准。
 * 实现：移动前先把目标项滚到视口中央（scrollToItem 负偏移，首尾自动钳制），
 * 再落焦——目标未组合时直接 requestFocus 会失败，这也是长列表下不去的根因。
 */
suspend fun androidx.compose.foundation.lazy.LazyListState.scrollItemCentered(index: Int) {
    val info = layoutInfo
    val viewport = info.viewportEndOffset - info.viewportStartOffset
    val itemSize = info.visibleItemsInfo.firstOrNull { it.index == index }?.size
        ?: info.visibleItemsInfo.firstOrNull()?.size ?: 0
    val offset = if (viewport > 0 && itemSize > 0) -(viewport - itemSize) / 2 else 0
    scrollToItem(index, offset)
}

suspend fun androidx.compose.foundation.lazy.grid.LazyGridState.scrollItemCentered(index: Int) {
    val info = layoutInfo
    val viewport = info.viewportEndOffset - info.viewportStartOffset
    val itemSize = info.visibleItemsInfo.firstOrNull { it.index == index }?.size?.height
        ?: info.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
    val offset = if (viewport > 0 && itemSize > 0) -(viewport - itemSize) / 2 else 0
    scrollToItem(index, offset)
}

/** 上下键拦截交给调用方按中间规则移动（返回 true 表示已处理） */
fun Modifier.tvCenteredVerticalMove(onMove: (Int) -> Boolean): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) {
            false
        } else when (event.key) {
            Key.DirectionDown -> onMove(1)
            Key.DirectionUp -> onMove(-1)
            else -> false
        }
    }
