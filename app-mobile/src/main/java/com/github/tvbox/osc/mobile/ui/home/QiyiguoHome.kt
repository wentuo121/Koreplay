package com.github.tvbox.osc.mobile.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.github.tvbox.osc.mobile.data.VodItem
import com.github.tvbox.osc.mobile.ui.component.scrollItemCentered
import com.github.tvbox.osc.mobile.ui.component.tvCenteredVerticalMove
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.image.rememberPicModelLarge
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 奇异果第一版首页（大横幅 + 海报行），与现行海报墙并存、设置里切换。
 * 横幅固定取当前分类第一条，不自动轮播（保流畅）；右侧两条推荐；
 * 下方海报行按宽卡排全部条目，上下键走中间焦点规则，焦点统一白框。
 * 分类 chip / 长按刷接口 / 重试都在外层 HomeBody，不受布局影响。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QiyiguoHome(
    items: List<VodItem>,
    sectionTitle: String,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    onItemTap: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
    onExitUp: () -> Boolean,
    focusHandle: FluentGridFocusHandle? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // 焦点请求器按位置键缓存：条目增页时不重建，已落焦节点不被换掉
    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requesterOf(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }
    var lastFocusedKey by remember { mutableStateOf("hero") }
    var pendingIndex by remember { mutableIntStateOf(-1) }

    // 分类行下键交回本布局：落离开时那张（横幅/推荐/海报），不是第一张
    DisposableEffect(focusHandle) {
        focusHandle?.action = {
            val key = lastFocusedKey
            scope.launch {
                if (key.startsWith("item:")) {
                    val idx = key.removePrefix("item:").toIntOrNull() ?: 0
                    // 海报行在 LazyColumn 里从第 2 项起（0=横幅行，1=标题）
                    listState.scrollItemCentered(2 + idx / QIYIGUO_COLUMNS)
                } else {
                    listState.scrollToItem(0)
                }
                delay(30)
                runCatching { requesterOf(key).requestFocus() }
            }
            true
        }
        onDispose { focusHandle?.action = null }
    }

    // 滚近末尾拉下一页
    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { last ->
                val rows = (items.size + QIYIGUO_COLUMNS - 1) / QIYIGUO_COLUMNS
                if (last >= 0 && last >= rows) onLoadMore()
            }
    }

    fun focusItem(index: Int) {
        if (index !in items.indices) return
        pendingIndex = index
        scope.launch {
            listState.scrollItemCentered(2 + index / QIYIGUO_COLUMNS)
            val req = requesterOf("item:$index")
            if (!runCatching { req.requestFocus() }.getOrDefault(false)) {
                delay(60)
                runCatching { req.requestFocus() }
            }
        }
    }

    // 海报行上下键：中间焦点规则（先滚目标行到中间再落焦）；首行上键回横幅
    fun movePoster(from: Int, delta: Int): Boolean {
        val base = if (pendingIndex >= 0) pendingIndex else from
        val target = base + delta * QIYIGUO_COLUMNS
        if (target < 0) {
            pendingIndex = -1
            scope.launch {
                listState.scrollToItem(0)
                delay(30)
                runCatching { requesterOf("hero").requestFocus() }
            }
            return true
        }
        if (target >= items.size) {
            // 末行不完整时落到最后一个，不丢焦
            val last = items.lastIndex
            if (last > base) focusItem(last) else onLoadMore()
            return true
        }
        focusItem(target)
        return true
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bannerHeight = (maxHeight * 0.52f).coerceIn(180.dp, 260.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero-row") {
                Row(
                    Modifier.fillMaxWidth().height(bannerHeight),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    HeroBanner(
                        item = items[0],
                        modifier = Modifier.weight(1.9f).fillMaxHeight()
                            .focusRequester(requesterOf("hero"))
                            .onFocusChanged { if (it.isFocused) { lastFocusedKey = "hero"; pendingIndex = -1 } }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                    Key.DirectionUp -> onExitUp()
                                    Key.DirectionDown -> { focusItem(0); true }
                                    else -> false
                                }
                            },
                        onClick = { onItemTap(items[0]) },
                        onLongClick = { onItemLongPress(items[0]) },
                    )
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items.drop(1).take(2).forEachIndexed { i, side ->
                            SideRecommendCard(
                                item = side,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                                    .focusRequester(requesterOf("side:$i"))
                                    .onFocusChanged { if (it.isFocused) { lastFocusedKey = "side:$i"; pendingIndex = -1 } }
                                    .onPreviewKeyEvent { e ->
                                        if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                            Key.DirectionUp -> if (i == 0) onExitUp() else false
                                            Key.DirectionDown -> if (i == 1) {
                                                focusItem(minOf(QIYIGUO_COLUMNS - 1, items.lastIndex)); true
                                            } else false
                                            else -> false
                                        }
                                    },
                                onClick = { onItemTap(side) },
                                onLongClick = { onItemLongPress(side) },
                            )
                        }
                        if (items.size < 3) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item(key = "section-title") {
                Text(
                    sectionTitle.ifBlank { "热播推荐" },
                    fontSize = 17.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface,
                    modifier = Modifier.padding(start = 2.dp, top = 4.dp),
                )
            }
            itemsIndexed(items.chunked(QIYIGUO_COLUMNS), key = { row, _ -> "row:$row" }) { row, rowItems ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    rowItems.forEachIndexed { col, item ->
                        val index = row * QIYIGUO_COLUMNS + col
                        BannerCard(
                            item = item,
                            modifier = Modifier.weight(1f)
                                .focusRequester(requesterOf("item:$index"))
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        lastFocusedKey = "item:$index"
                                        pendingIndex = index
                                        if (index >= items.size - QIYIGUO_COLUMNS * 2) onLoadMore()
                                    }
                                }
                                .tvCenteredVerticalMove { delta -> movePoster(index, delta) },
                            onClick = { onItemTap(item) },
                            onLongClick = { onItemLongPress(item) },
                        )
                    }
                    repeat(QIYIGUO_COLUMNS - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (loadingMore) {
                item(key = "loading-more") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

private const val QIYIGUO_COLUMNS = 6

/** 大横幅：整块一个焦点（白框），图按横幅尺寸解码，左侧实心渐变压字；不轮播 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroBanner(
    item: VodItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .tvFocusHighlight(shape, scaleAmount = 1f)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        if (item.pic.isNotBlank()) {
            SubcomposeAsyncImage(
                model = rememberPicModelLarge(item.pic, 1280, 720),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
            )
        }
        // 左侧压暗渐变（实心色阶，无模糊），保证标题可读
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    listOf(Color(0xE60B0E13), Color(0x990B0E13), Color.Transparent),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 36.dp, end = 24.dp).fillMaxWidth(0.62f),
        ) {
            Text("今日推荐", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(
                item.name, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val meta = listOf(
                item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
                item.type, item.area, item.note,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(meta, fontSize = 15.sp, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White)
                        .padding(horizontal = 22.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF10141A), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("播放", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10141A))
                }
                Text("详情", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}

/** 横幅右侧推荐卡：横图 + 标题 + 年份·备注，白框焦点 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideRecommendCard(
    item: VodItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .tvFocusHighlight(shape, scaleAmount = 1f)
            .clip(shape)
            .background(scheme.surfaceContainer)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(118.dp).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                .background(scheme.surfaceContainerHighest),
        ) {
            VodImage(item, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val meta = listOf(
                item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
                item.note,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(meta, fontSize = 13.5.sp, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
