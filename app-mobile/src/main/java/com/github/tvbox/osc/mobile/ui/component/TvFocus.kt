package com.github.tvbox.osc.mobile.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * 空状态主按钮统一白焦点：聚焦实心白胶囊深字，未聚焦深灰底白字。
 * 不用 Material FilledTonalButton（聚焦灰底）和 primary 青底，
 * 和导航白胶囊同一套焦点语言，远看一眼认出焦点在哪。
 */
@Composable
fun TvWhitePillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(if (focused) Color.White else Color(0xFF1F2631))
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (focused) Color(0xFF10141A) else Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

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

    /** 返回是否有可恢复的上一焦点；没有时调用方必须自己给落点，不能整页无焦点 */
    fun restorePrevious(): Boolean {
        val target = previousFocused?.let { requesters[it] } ?: return false
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            runCatching { target.requestFocus() }
        }
        return true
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
 * 只登记焦点记忆、不画框：白胶囊/白底钮本身就是焦点态，不能再叠 tvFocusHighlight 双框，
 * 但不登记的话 TvFocusMemory 不知道焦点来过这里——退全屏/关面板恢复时 previousFocused
 * 还是更早的元素（甚至已隐藏页的导航），焦点跳错或整页无焦点。
 */
/** 焦点框双描边：先粗黑边再白边同路径叠画。
 * 白封面（抖音/虎牙 Logo 卡）上纯白框与封面同色看不见（Koh 真机两次反馈），
 * 旧版黑线只露约 1dp 仍不明显；封面框（thick）黑边 11dp/白边 5.5dp，
 * 白框内外各露约 2.75dp 纯黑线，白底上黑线、深底上白框，远看都认得出。
 * 按钮/胶囊用默认档（黑 7dp/白 3.5dp），免得小控件被框吞掉。
 * 无阴影、无灰底，只描边。 */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTvFocusOutline(
    outline: androidx.compose.ui.graphics.Outline,
    thick: Boolean = false,
) {
    if (thick) {
        drawOutline(outline, Color.Black, style = Stroke(width = 11.dp.toPx()))
        drawOutline(outline, Color.White, style = Stroke(width = 5.5.dp.toPx()))
    } else {
        drawOutline(outline, Color.Black.copy(alpha = 0.9f), style = Stroke(width = 7.dp.toPx()))
        drawOutline(outline, Color.White, style = Stroke(width = 3.5.dp.toPx()))
    }
}

fun Modifier.tvFocusMemoryRegister(): Modifier = composed {
    val key = remember { Any() }
    val requester = remember { FocusRequester() }
    var registered by remember { mutableStateOf(false) }
    DisposableEffect(key) {
        onDispose { if (registered) TvFocusMemory.disposed(key) }
    }
    this.focusRequester(requester).onFocusChanged {
        if (it.isFocused) {
            if (!registered) {
                registered = true
                TvFocusMemory.requesters[key] = requester
            }
            TvFocusMemory.focused(key)
        }
    }
}

/**
 * Material 按钮/输入框专用白框：焦点在子节点上，tvFocusHighlight 的 isFocused 永不触发、
 * 框永远不亮（设置弹窗取消/确认钮就是这么丢焦的）。这里按 hasFocus 画 2.5dp 白框，
 * 同时登记焦点记忆，关弹窗/返回时能原位恢复到这个按钮。
 */
fun Modifier.tvHasFocusRing(shape: Shape = RoundedCornerShape(12.dp)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val key = remember { Any() }
    val requester = remember { FocusRequester() }
    var registered by remember { mutableStateOf(false) }
    DisposableEffect(key) {
        onDispose { if (registered) TvFocusMemory.disposed(key) }
    }
    this
        .focusRequester(requester)
        .onFocusChanged {
            focused = it.hasFocus
            if (it.hasFocus) {
                if (!registered) {
                    registered = true
                    TvFocusMemory.requesters[key] = requester
                }
                TvFocusMemory.focused(key)
            }
        }
        .drawWithContent {
            drawContent()
            if (focused) {
                drawTvFocusOutline(shape.createOutline(size, layoutDirection, this))
            }
        }
}

/**
 * 焦点高亮必须画在内容上层：海报卡/胶囊的底图和背景都铺满整个卡面，
 * 用 Modifier.background/border（画在内容下面）描边会被海报图盖住，远看根本认不出选的是哪张。
 * 这里用 drawWithContent 在内容之后叠 2.5dp 纯白描边，描边以卡面边缘为中心跨骑，
 * 外侧落在卡间距里。全局无阴影（Koh 强制）：焦点只有白框，不挂 shadowElevation、
 * 不加灰色衬底；放大只走 graphicsLayer，不改布局尺寸，网格不抖。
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
    // scaleAmount=1（流畅版多数卡）不挂动画状态：每卡一个 animateFloatAsState，
    // 焦点切换时整行卡片跟着重组/建层，是推荐页切焦掉帧来源之一
    val scale by if (scaleAmount > 1f) {
        animateFloatAsState(if (focused) scaleAmount.coerceAtMost(1.04f) else 1f, tween(90), label = "tvFocusScale")
    } else {
        remember { mutableStateOf(1f) }
    }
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
        // 未聚焦且缩放回 1 时不挂层：每张卡常驻 graphicsLayer 是滚动掉帧大户。
        // 无阴影：聚焦也不挂投影层，scale=1 时只靠 zIndex+白框，焦点切换只重画描边
        .then(if (focused) Modifier.zIndex(1f) else Modifier)
        .then(
            if (scale != 1f) {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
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
                    // 双描边白框（黑衬边）：白封面上也看得见，无阴影/无灰底
                    drawTvFocusOutline(outline)
                }
            }
        }
}

/**
 * 图文卡焦点框只包图片：点击/焦点在整卡，整卡跟踪 focused 后把框画到图片节点上。
 * 不能挂 tvFocusHighlight 靠图片节点 hasFocus 点亮——hasFocus 只认自身/后代，
 * 焦点在祖先整卡上时图片节点 hasFocus 恒 false，框永远不亮。
 * 描边与 tvFocusHighlight 同规格（2.5dp 白边跨骑图片边缘），标题简介在框外。
 */
fun Modifier.tvImageFocusRing(shape: Shape, focused: Boolean, scaleAmount: Float = 1f): Modifier = composed {
    // 同 tvFocusHighlight：不缩放时不挂动画/图层，焦点切换只重画描边
    val scale by if (scaleAmount > 1f) {
        animateFloatAsState(if (focused) scaleAmount.coerceAtMost(1.04f) else 1f, tween(90), label = "tvImageFocusScale")
    } else {
        remember { mutableStateOf(1f) }
    }
    this
        .then(if (focused) Modifier.zIndex(1f) else Modifier)
        .then(
            // 无阴影：同 tvFocusHighlight，聚焦只白框；scale=1 不挂层
            if (scale != 1f) {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.shape = shape
                    clip = false
                }
            } else Modifier,
        )
        .drawWithContent {
            drawContent()
            if (focused) {
                // 封面框加粗档：白边封面上黑衬边必须够粗才看得见
                drawTvFocusOutline(shape.createOutline(size, layoutDirection, this), thick = true)
            }
        }
}

/**
 * 封面网格/行架专用快速焦点滚动：Compose 默认 BringIntoView 动画偏长，
 * 连按上下时每记都重启长动画、画面拖尾追焦点，就是「切封面不跟手」。
 * 这里只缩短动画到 140ms（距离计算用接口默认实现，完整露出行规则不变），
 * 焦点本身即时落新卡，内容短滑跟上；连按时新动画从当前位置接续不排队。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFastFocusScroll(content: @Composable () -> Unit) {
    val spec = remember {
        object : BringIntoViewSpec {
            override val scrollAnimationSpec =
                tween<Float>(durationMillis = 140, easing = FastOutSlowInEasing)
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) { content() }
}

/**
 * 横排卡片焦点完整可见：焦点落到被右缘切掉的卡时把整卡滚进视口（左右留 [marginPx]），
 * 已完整可见则不动，避免每移一格整排跳。传 [centerOffsetPx] 时改为居中对齐
 * （选集行选中态按居中算，焦点卡必须居中才与选中框同卡，不出双框）。
 * 挂在 LazyRow item 外层容器上，靠 hasFocus 感知卡片聚焦。
 */
fun Modifier.tvLazyRowFocusScroll(state: LazyListState, index: Int, marginPx: Int, centerOffsetPx: Int? = null): Modifier = composed {
    val scope = rememberCoroutineScope()
    onFocusChanged {
        if (!it.hasFocus) return@onFocusChanged
        val info = state.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { v -> v.index == index }
        val viewportEnd = info.viewportEndOffset
        val fullyVisible = item != null && item.offset >= marginPx && item.offset + item.size <= viewportEnd - marginPx
        if (!fullyVisible) {
            scope.launch {
                runCatching {
                    if (item != null && centerOffsetPx == null) {
                        // 已组合的卡只滚缺的那一截、140ms 定距动画：animateScrollToItem
                        // 默认长动画连按时逐记重启拖尾
                        val delta = when {
                            item.offset < marginPx -> (item.offset - marginPx).toFloat()
                            else -> (item.offset + item.size - (viewportEnd - marginPx)).toFloat()
                        }
                        state.animateScrollBy(delta, tween(140, easing = FastOutSlowInEasing))
                    } else {
                        state.animateScrollToItem(index, centerOffsetPx ?: -marginPx)
                    }
                }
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
        // 只在滚动区本身聚焦时截上下键滚动；焦点在里面输入框/按钮上时截了，
        // 上下键就永远移不出表单（设置弹窗整块 tvReadableScroll 的坑）
        .onPreviewKeyEvent { e -> if (focused) readableKey(e, state, scope) else false }
        .focusable()
        .drawWithContent {
            drawContent()
            if (focused) drawTvFocusOutline(
                RoundedCornerShape(12.dp).createOutline(size, layoutDirection, this),
            )
        }
}

private fun readableKey(
    e: androidx.compose.ui.input.key.KeyEvent,
    state: androidx.compose.foundation.ScrollState,
    scope: kotlinx.coroutines.CoroutineScope,
): Boolean =
    if (e.type != KeyEventType.KeyDown) false
    else when (e.key) {
        Key.DirectionDown ->
            if (state.canScrollForward) { scope.launchScroll(state, 460f); true } else false
        Key.DirectionUp ->
            if (state.canScrollBackward) { scope.launchScroll(state, -460f); true } else false
        else -> false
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
