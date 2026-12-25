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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.SubcomposeAsyncImage
import com.github.tvbox.osc.mobile.data.VodItem
import com.github.tvbox.osc.mobile.ui.component.scrollItemCentered
import com.github.tvbox.osc.mobile.ui.component.TvFastFocusScroll
import com.github.tvbox.osc.mobile.ui.component.tvCenteredVerticalMove
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.home.rfw.RfwTmdbArtStore
import com.github.tvbox.osc.mobile.ui.home.rfw.RfwTmdbFlags
import com.github.tvbox.osc.mobile.ui.image.picPrefetchRequest
import com.github.tvbox.osc.mobile.ui.image.picPrefetchRequestSquare
import com.github.tvbox.osc.mobile.ui.image.prefetchPics
import com.github.tvbox.osc.mobile.ui.image.rememberPicModel
import com.github.tvbox.osc.mobile.ui.image.rememberPicModelFit
import com.github.tvbox.osc.mobile.ui.image.rememberPicModelLarge
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.github.tvbox.osc.mobile.ui.LocalPageVisible
import com.github.tvbox.osc.mobile.ui.component.tvFocusMemoryRegister
import com.github.tvbox.osc.mobile.ui.component.tvImageFocusRing
import com.github.tvbox.osc.mobile.ui.home.rfw.RfwTmdbArt

/**
 * 奇异果首页（大横幅 + 海报行），与现行海报墙并存、设置里切换。
 * 横幅在前 5 条里慢速轮播（12s、无淡入、预解码下一张；焦点在大横幅上/横幅滚出屏/页面不可见时暂停，
 * 轮播不抢焦点），无播放/详情按钮、整块聚焦确认进详情；右侧两条推荐上下平分横幅高度、顶底与横幅对齐，
 * 取轮播池之后的条目，轮播时右侧不换内容（焦点在右侧也不会被换掉）；
 * 下方海报行 6 列竖版封面：原版海报墙同为 6 列，但有网格边距+卡内缩（960dp 屏海报宽约 127dp）；
 * 这里边距 4dp、列距 10dp、无卡内边距，海报宽约 140dp，比原版大一点、又不是旧 5 列的大封面。
 * 上下键走中间焦点规则，焦点统一只白框无阴影：下方卡只圈图，右侧两卡整卡左右填满（见 SideRecommendCard）。
 * 每张可聚焦卡都登记 TvFocusMemory：下滑时横幅行被回收，若海报卡没登记，
 * 旧焦点销毁恢复会把焦点拽回分类行「精选」——这就是下滑跳精选的根因。
 * 分类 chip / 长按刷接口 / 重试都在外层 HomeBody，不受布局影响。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QiyiguoHome(
    /** 腾讯风格变体：橙色点缀、一张大海报横幅（无右侧小窗，Koh 定版）、5 列 16:9 横版卡；骨架/焦点/预解码与奇异果共用 */
    tencent: Boolean = false,
    /** Emby 影院胶片变体：深绿影院底、今日放映横幅、右侧放映队列三卡、下方胶片轨道横卡 */
    emby: Boolean = false,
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
    val columns = if (tencent || emby) 5 else QIYIGUO_COLUMNS
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // 焦点请求器按位置键缓存：条目增页时不重建，已落焦节点不被换掉
    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requesterOf(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }
    var lastFocusedKey by remember { mutableStateOf("hero") }
    var pendingIndex by remember { mutableIntStateOf(-1) }
    // 焦点移动只保留最新一记：旧版每记按键新开协程，旧协程的重试落焦会在
    // 连按后把焦点拽回旧卡（吞键/回跳）。新记先取消旧记，重试也只认最新目标。
    val focusJob = remember { arrayOfNulls<Job>(1) }

    // 大海报 TMDB 刮削：横幅+右侧两条查 TMDB 素材（无字横图/标题 logo/评分/年份/类型/简介），
    // 优先于站源 backdrop（站源横图常带字/低清）。门槛只看集成开+已配置 token：
    // 自动刮削开关管的是详情页自动匹配，默认关；若也卡它，奇异果大海报永远刮不到。
    // 只查横幅+右侧两条，下方竖海报行不跑网络；缓存里有的第一帧就用上，不先闪站源图再换。
    val tmdbActive = remember { RfwTmdbFlags.read().let { it.integration && it.configured } }
    // 轮播池与右侧两卡不重叠：条目够多时右侧取池后两条，轮播换横幅时右侧纹丝不动
    // 腾讯版不要三小窗、直接一张大海报轮播（Koh 定版），池子同奇异果取 5 张
    val heroPool = if (items.size >= 7) items.take(if (emby) 4 else 5) else items.take(1)
    val sideItems = when {
        tencent -> emptyList()
        // Emby 右侧放映队列三卡，取轮播池之后，轮播时队列不换
        emby -> if (items.size >= 7) items.drop(4).take(3) else items.drop(1).take(3)
        items.size >= 7 -> items.drop(5).take(2)
        else -> items.drop(1).take(2)
    }
    val heroItems = heroPool + sideItems
    var tmdbArt by remember(tmdbActive, heroItems.map { it.sourceKey + ":" + it.id }) {
        val initial = if (tmdbActive) {
            heroItems.mapNotNull { vod ->
                RfwTmdbArtStore.cached(vod, vod.sourceKey)
                    ?.let { (vod.sourceKey + ":" + vod.id) to it }
            }.toMap()
        } else emptyMap()
        mutableStateOf(initial)
    }
    LaunchedEffect(tmdbActive, heroItems.map { it.sourceKey + ":" + it.id }) {
        if (!tmdbActive) return@LaunchedEffect
        // 有站源横图也查：要的是 TMDB 无字横图+标题 logo，不只是补一张横图
        RfwTmdbArtStore.load(heroItems.first().sourceKey, heroItems) { vod, art ->
            tmdbArt = tmdbArt + ((vod.sourceKey + ":" + vod.id) to art)
        }
    }
    fun artOf(item: VodItem): RfwTmdbArt? = tmdbArt[item.sourceKey + ":" + item.id]
    fun backdropOf(item: VodItem): String =
        artOf(item)?.backdrop?.takeIf { it.isNotBlank() } ?: item.backdrop

    // ---- 大横幅轮播 ----
    // 只按分类首条重置：翻页追加条目时轮播位置不跳回第一张
    var heroIndex by remember(sectionTitle, items.firstOrNull()?.let { it.sourceKey + ":" + it.id }) { mutableIntStateOf(0) }
    val heroItem = heroPool[heroIndex.coerceIn(0, heroPool.lastIndex)]
    val nextHeroItem = heroPool[(heroIndex + 1) % heroPool.size]
    var heroFocused by remember { mutableStateOf(false) }
    var heroVisible by remember { mutableStateOf(true) }
    val pageVisible = LocalPageVisible.current
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }
            // 横幅行至少露出一半才算可见：滚到海报行深处时不空转轮播
            info != null && info.offset > -info.size / 2
        }.distinctUntilChanged().collect { heroVisible = it }
    }
    // 预解码下一张（与横幅同尺寸同缓存键，切换时直接命中内存缓存，不卡不闪）：
    // 只预下一张、不批量预取整池；延迟 900ms 等当前横幅/右侧卡先加载完再单并发解码，
    // 横幅滚出屏/页面被盖住/下一张变化时旧批次直接取消，不抢可见图带宽、不碰焦点。
    // 无横图时横幅是 96px 模糊底+竖海报两张图，两张一起备（仍单并发、限 2 张）
    val context = LocalContext.current
    val nextBackdrop = backdropOf(nextHeroItem)
    val nextLargeModel = rememberPicModelLarge(
        nextBackdrop.ifBlank { nextHeroItem.pic },
        if (nextBackdrop.isNotBlank()) 1600 else 720,
        if (nextBackdrop.isNotBlank()) 900 else 1080,
    )
    // 竖海报前景图 Fit 完整显示，预解码必须同 Fit 请求才命中缓存
    val nextFitModel = rememberPicModelFit(
        nextBackdrop.ifBlank { nextHeroItem.pic },
        if (nextBackdrop.isNotBlank()) 1600 else 720,
        if (nextBackdrop.isNotBlank()) 900 else 1080,
    )
    val nextModel = if (nextBackdrop.isBlank()) nextFitModel else nextLargeModel
    val nextBlurModel = rememberPicModel(nextBackdrop.ifBlank { nextHeroItem.pic }, sizePx = 96)
    LaunchedEffect(nextModel, nextBlurModel, nextBackdrop, heroPool.size, heroVisible, pageVisible) {
        if (heroPool.size <= 1 || nextModel == null || !heroVisible || !pageVisible) return@LaunchedEffect
        delay(900)
        prefetchPics(
            context,
            listOfNotNull(nextModel, if (nextBackdrop.isBlank()) nextBlurModel else null),
            maxCount = 2,
            maxConcurrent = 1,
        )
    }
    LaunchedEffect(heroIndex, heroFocused, heroVisible, pageVisible, heroPool.size) {
        // 慢速轮播：12s 一张；焦点在大横幅上（用户正看着/准备点）、横幅不在屏内、
        // 页面被盖住时一律暂停，条件恢复后重新计时。只换内容不 requestFocus，不抢焦点
        if (heroPool.size <= 1 || heroFocused || !heroVisible || !pageVisible) return@LaunchedEffect
        delay(12_000)
        heroIndex = (heroIndex + 1) % heroPool.size
    }

    // 分类行下键交回本布局：落离开时那张（横幅/推荐/海报），不是第一张
    DisposableEffect(focusHandle) {
        focusHandle?.action = {
            val key = lastFocusedKey
            focusJob[0]?.cancel()
            focusJob[0] = scope.launch {
                if (key.startsWith("item:")) {
                    val idx = key.removePrefix("item:").toIntOrNull() ?: 0
                    // 海报行在 LazyColumn 里从第 2 项起（0=横幅行，1=标题）
                    listState.scrollItemCentered(2 + idx / columns)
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
                val rows = (items.size + columns - 1) / columns
                if (last >= 0 && last >= rows) onLoadMore()
            }
    }

    // 海报行预解码下一行：以最后可见行为准（LazyColumn 0=横幅行、1=标题、2 起海报行），
    // 只备紧挨可见区的下一整行（限 6 张、并发≤2、与卡片同 480px 尺寸同缓存键）。
    // 防抖 400ms：上下键快速滚行时只解码停稳后的下一行，旧批次随 effect 重启取消；
    // 已备过的海报有界去重，上下反复不重复解码。只进 Coil 缓存，不抢焦点。
    var nextPosterRow by remember { mutableIntStateOf(-1) } // -1=尚未布局，不预解码
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { last -> if (last >= 0) nextPosterRow = (last - 1).coerceAtLeast(0) }
    }
    val nextRowItems = if (nextPosterRow < 0) emptyList()
        else items.drop(nextPosterRow * columns).take(columns)
    val prefetchedPosters = remember { LinkedHashSet<String>() }
    LaunchedEffect(nextRowItems.map { it.sourceKey + ":" + it.id + ":" + it.pic + ":" + it.backdrop }, pageVisible) {
        if (!pageVisible || nextRowItems.isEmpty()) return@LaunchedEffect
        delay(400)
        val pendingKeys = mutableListOf<String>()
        val requests = nextRowItems.mapNotNull { item ->
            val raw = if (tencent || emby) item.backdrop.ifBlank { item.pic } else item.pic.ifBlank { item.backdrop }
            if (raw.isBlank() || raw in prefetchedPosters) null
            // 腾讯卡同尺寸同缓存键预解码：640x360 铺满裁切（竖海报也铺满，Koh 定版）
            else if (tencent || emby) picPrefetchRequest(context, raw, 640, 360)
                ?.also { pendingKeys += raw }
            else picPrefetchRequestSquare(context, raw, 480)?.also { pendingKeys += raw }
        }
        prefetchPics(context, requests, maxCount = columns)
        // 整批跑完才记去重：被取消的批次下次停稳还能补
        prefetchedPosters += pendingKeys
        while (prefetchedPosters.size > columns * 12) {
            prefetchedPosters.remove(prefetchedPosters.first())
        }
    }

    fun focusItem(index: Int) {
        if (index !in items.indices) return
        pendingIndex = index
        focusJob[0]?.cancel()
        focusJob[0] = scope.launch {
            listState.scrollItemCentered(2 + index / columns)
            val req = requesterOf("item:$index")
            // 目标行刚滚入未必已组合：重试几次，落焦失败时旧卡被回收会触发焦点恢复乱跳
            var tries = 0
            while (pendingIndex == index &&
                !runCatching { req.requestFocus() }.getOrDefault(false) && tries < 4) {
                tries++
                delay(40)
            }
        }
    }

    // 海报行上下键：中间焦点规则（先滚目标行到中间再落焦）；首行上键回横幅
    fun movePoster(from: Int, delta: Int): Boolean {
        val base = if (pendingIndex >= 0) pendingIndex else from
        val target = base + delta * columns
        if (target < 0) {
            pendingIndex = -1
            focusJob[0]?.cancel()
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

    BoxWithConstraints(Modifier.fillMaxSize().then(if (emby) Modifier.background(EMBY_BG) else Modifier)) {
        val bannerHeight = when {
            tencent -> (maxHeight * 0.56f).coerceIn(200.dp, 280.dp)
            emby -> (maxHeight * 0.58f).coerceIn(210.dp, 300.dp)
            else -> (maxHeight * 0.52f).coerceIn(180.dp, 260.dp)
        }
        TvFastFocusScroll { LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero-row") {
                Row(
                    Modifier.fillMaxWidth().height(bannerHeight),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  Box(Modifier.weight(if (tencent) 1f else if (emby) 1.85f else 1.9f).fillMaxHeight()) {
                    HeroBanner(
                        item = heroItem,
                        backdropUrl = backdropOf(heroItem),
                        art = artOf(heroItem),
                        modifier = Modifier.fillMaxSize()
                            .focusRequester(requesterOf("hero"))
                            .onFocusChanged {
                                heroFocused = it.isFocused
                                if (it.isFocused) { lastFocusedKey = "hero"; pendingIndex = -1 }
                            }
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                    Key.DirectionUp -> onExitUp()
                                    Key.DirectionDown -> { focusItem(0); true }
                                    Key.DirectionLeft -> true
                                    Key.DirectionRight -> when {
                                        // 腾讯版一张大海报、无小窗：右键停住不逃焦
                                        tencent -> true
                                        emby && sideItems.isNotEmpty() -> {
                                            runCatching { requesterOf("side:0").requestFocus() }; true
                                        }
                                        else -> false
                                    }
                                    else -> false
                                }
                            },
                        onClick = { onItemTap(heroItem) },
                        onLongClick = { onItemLongPress(heroItem) },
                        tencent = tencent, emby = emby,
                    )
                  }
                    if (sideItems.isNotEmpty()) Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(if (emby) 10.dp else 16.dp),
                    ) {
                        if (emby) Row(
                            Modifier.fillMaxWidth().padding(start = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("接下来放映", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                color = Color.White, modifier = Modifier.weight(1f))
                            Text("QUEUE · 0${sideItems.size}", fontSize = 11.sp,
                                fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = EMBY_GREEN)
                        }
                        sideItems.forEachIndexed { i, side ->
                            if (emby) EmbyQueueCard(
                                item = side,
                                backdropUrl = backdropOf(side),
                                modifier = Modifier.weight(1f).fillMaxWidth().fillMaxHeight()
                                    .focusRequester(requesterOf("side:$i"))
                                    .onFocusChanged { if (it.isFocused) { lastFocusedKey = "side:$i"; pendingIndex = -1 } }
                                    .onPreviewKeyEvent { e ->
                                        if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                            Key.DirectionUp -> if (i == 0) onExitUp() else false
                                            Key.DirectionDown -> if (i == sideItems.lastIndex) {
                                                focusItem(minOf(columns - 1, items.lastIndex)); true
                                            } else false
                                            Key.DirectionLeft -> {
                                                runCatching { requesterOf("hero").requestFocus() }; true
                                            }
                                            Key.DirectionRight -> true
                                            else -> false
                                        }
                                    },
                                onClick = { onItemTap(side) },
                                onLongClick = { onItemLongPress(side) },
                            ) else SideRecommendCard(
                                item = side,
                                backdropUrl = backdropOf(side),
                                art = artOf(side),
                                modifier = Modifier.weight(1f).fillMaxWidth().fillMaxHeight()
                                    .focusRequester(requesterOf("side:$i"))
                                    .onFocusChanged { if (it.isFocused) { lastFocusedKey = "side:$i"; pendingIndex = -1 } }
                                    .onPreviewKeyEvent { e ->
                                        if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                            Key.DirectionUp -> if (i == 0) onExitUp() else false
                                            Key.DirectionDown -> if (i == sideItems.lastIndex) {
                                                focusItem(minOf(columns - 1, items.lastIndex)); true
                                            } else false
                                            Key.DirectionRight -> true
                                            else -> false
                                        }
                                    },
                                onClick = { onItemTap(side) },
                                onLongClick = { onItemLongPress(side) },
                            )
                        }
                    }
                }
            }
            item(key = "section-title") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 2.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        sectionTitle.ifBlank { "热播推荐" },
                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (tencent || emby) Text(
                        if (emby) "胶片轨道 · 左右选片" else "左右选片 · 下键翻行",
                        fontSize = 12.5.sp,
                        color = if (emby) EMBY_GREEN else scheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(items.chunked(columns), key = { row, _ -> "row:$row" }) { row, rowItems ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEachIndexed { col, item ->
                        val index = row * columns + col
                        if (emby) EmbyFilmCard(
                            item = item,
                            modifier = Modifier.weight(1f)
                                .focusRequester(requesterOf("item:$index"))
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        heroFocused = false
                                        lastFocusedKey = "item:$index"
                                        pendingIndex = index
                                        if (index >= items.size - columns * 2) onLoadMore()
                                    }
                                }
                                .tvCenteredVerticalMove { delta -> movePoster(index, delta) }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                        Key.DirectionLeft -> col == 0
                                        Key.DirectionRight -> col == columns - 1 || index == items.lastIndex
                                        else -> false
                                    }
                                },
                            onClick = { onItemTap(item) },
                            onLongClick = { onItemLongPress(item) },
                        ) else if (tencent) TencentPosterCard(
                            item = item,
                            modifier = Modifier.weight(1f)
                                .focusRequester(requesterOf("item:$index"))
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        heroFocused = false
                                        lastFocusedKey = "item:$index"
                                        pendingIndex = index
                                        if (index >= items.size - columns * 2) onLoadMore()
                                    }
                                }
                                .tvCenteredVerticalMove { delta -> movePoster(index, delta) }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                        Key.DirectionLeft -> col == 0
                                        Key.DirectionRight -> col == columns - 1 || index == items.lastIndex
                                        else -> false
                                    }
                                },
                            onClick = { onItemTap(item) },
                            onLongClick = { onItemLongPress(item) },
                        ) else QiyiguoPosterCard(
                            item = item,
                            modifier = Modifier.weight(1f)
                                .focusRequester(requesterOf("item:$index"))
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        lastFocusedKey = "item:$index"
                                        pendingIndex = index
                                        if (index >= items.size - columns * 2) onLoadMore()
                                    }
                                }
                                .tvCenteredVerticalMove { delta -> movePoster(index, delta) }
                                // 左右边界停住：几何搜索在首/末列会斜跳横幅/分类行（逃焦）
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                                        Key.DirectionLeft -> col == 0
                                        Key.DirectionRight -> col == columns - 1 || index == items.lastIndex
                                        else -> false
                                    }
                                },
                            onClick = { onItemTap(item) },
                            onLongClick = { onItemLongPress(item) },
                        )
                    }
                    repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (loadingMore) {
                item(key = "loading-more") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
            }
        } }
    }
}

/** 下方竖版海报列数：与原版海报墙同为 6 列，靠更小间距/无卡内边距让封面略大于原版 */
private const val QIYIGUO_COLUMNS = 6

/** Emby 影院胶片配色（预览定版）：深绿影院底 + 放映绿点缀 + 金色评分 */
private val EMBY_BG = Color(0xFF07130D)
private val EMBY_SURFACE = Color(0xFF0E2418)
private val EMBY_GREEN = Color(0xFF52B54B)
private val EMBY_GOLD = Color(0xFFF5BD55)

/**
 * 大横幅：整块一个焦点（白框），内容由外层慢速轮播切换（无淡入，图片 crossfade=0）。
 * 有横图（站源 backdrop / TMDB backdrop）才铺满裁切（Crop 等比，不拉伸）；
 * 只有竖海报时不硬裁：同图小尺寸解码拉大作模糊底（流畅版 TV 不做实时模糊，
 * 小图拉大即柔，与详情页同款），右侧放完整竖海报（Fit 不裁、按大图尺寸解码不糊）。
 * pic 本身是横图时（少数源）按横图铺满。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroBanner(
    item: VodItem,
    backdropUrl: String,
    art: RfwTmdbArt? = null,
    tencent: Boolean = false,
    emby: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    // pic 实际宽高比（解码后才知道）；>=1.2 视为横图铺满，否则竖海报走模糊底+完整海报
    var picLandscape by remember(item.pic) { mutableStateOf(false) }
    val fullBleed = backdropUrl.isNotBlank() || picLandscape
    Box(
        modifier
            .tvFocusHighlight(shape, scaleAmount = 1f)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        if (backdropUrl.isNotBlank()) {
            // 一张大海报铺满（腾讯版同款，不要小窗/前景小图）：横图 Crop 等比铺满
            SubcomposeAsyncImage(
                model = rememberPicModelLarge(backdropUrl, 1600, 900),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
            )
        } else if (item.pic.isNotBlank()) {
            if (picLandscape) {
                SubcomposeAsyncImage(
                    model = rememberPicModelLarge(item.pic, 1600, 900),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                    error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                )
            } else {
                // 模糊底：96px 小图等比裁切拉满 + 压暗，柔而不糊字
                SubcomposeAsyncImage(
                    model = rememberPicModel(item.pic, sizePx = 96),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                    error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                )
                Box(Modifier.fillMaxSize().background(Color(0x8C0B0E13)))
                // 完整竖海报：Fit 不裁切，右侧留边距，圆角+细边
                SubcomposeAsyncImage(
                    model = rememberPicModelFit(item.pic, 720, 1080), // Fit 解码不裁原图比例
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(top = 18.dp, bottom = 18.dp, end = 36.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp)), // 无灰边框
                    onSuccess = { state ->
                        val size = state.painter.intrinsicSize
                        if (size.width > 0f && size.height > 0f && size.width / size.height >= 1.2f) {
                            picLandscape = true
                        }
                    },
                    loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                    error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                )
            }
        }
        // 左下安全区压暗：横向左暗右透 + 纵向下暗上透叠加，文字只占左下角，
        // 图主体（通常居中/右侧）不被整幅压暗（旧版文字居中左侧+整幅横向渐变）
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    if (fullBleed) {
                        listOf(Color(0xCC0B0E13), Color(0x660B0E13), Color.Transparent)
                    } else {
                        listOf(Color(0xB30B0E13), Color(0x400B0E13), Color.Transparent)
                    },
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Color(0x990B0E13),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart)
                .padding(start = 36.dp, end = 24.dp, bottom = 26.dp)
                .fillMaxWidth(if (tencent) 0.52f else if (fullBleed) 0.60f else 0.56f),
        ) {
            if (emby) {
                // Emby 眉标：绿点 + EMBY · 今日放映（预览定版）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(999.dp)).background(EMBY_GREEN))
                    Spacer(Modifier.size(9.dp))
                    Text(
                        "EMBY · 今日放映", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp, color = EMBY_GREEN,
                    )
                }
            } else if (tencent) {
                // 腾讯版眉标：橙胶囊（文案只写真实的「今日推荐」，不冒充独播/VIP）
                Text(
                    "今日推荐", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(TENCENT_ORANGE)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                // 眉标：短 accent 竖线 + 字距拉开的小字，艺术字排版的起手
                Box(Modifier.size(width = 3.dp, height = 15.dp).clip(RoundedCornerShape(2.dp)).background(scheme.primary))
                Spacer(Modifier.size(9.dp))
                Text(
                    "今日推荐", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp, color = scheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            // 片名美化：TMDB 刮到官方标题 logo（透明 PNG 艺术字）就用 logo，
            // 没有才退回衬线艺术字文本（轻字距+柔影，长名降字号最多两行）
            val logoUrl = art?.logo.orEmpty()
            if (logoUrl.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModel(logoUrl, sizePx = 720),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.height(62.dp).fillMaxWidth(0.92f),
                    loading = { Box(Modifier.fillMaxSize()) },
                    error = { Box(Modifier.fillMaxSize()) },
                )
            } else {
                val titleSize = when {
                    item.name.length > 22 -> 27.sp
                    item.name.length > 13 -> 32.sp
                    else -> 39.sp
                }
                Text(
                    item.name, fontSize = titleSize, lineHeight = titleSize * 1.18f,
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 12f)),
                )
            }
            // 元信息优先 TMDB 刮削结果（评分/年份/类型/时长），站源字段兜底
            val rating = art?.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" } ?: item.note
            val meta = listOf(
                art?.year?.takeIf { it.isNotBlank() }
                    ?: item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
                art?.genres?.takeIf { it.isNotBlank() } ?: item.type,
                art?.runtime?.takeIf { it.isNotBlank() } ?: item.area,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (rating.isNotBlank() || meta.isNotBlank()) {
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (rating.isNotBlank()) {
                        Text(
                            rating, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = if (tencent) TENCENT_ORANGE else Color(0xFFF5BD55), maxLines = 1,
                        )
                    }
                    if (meta.isNotBlank()) {
                        if (rating.isNotBlank()) {
                            Text("  ·  ", fontSize = 14.sp, color = Color.White.copy(alpha = 0.55f))
                        }
                        Text(
                            meta, fontSize = 14.sp, color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            val intro = art?.tagline?.takeIf { it.isNotBlank() } ?: art?.overview.orEmpty()
            if (intro.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    intro, fontSize = 13.5.sp, lineHeight = 19.sp,
                    fontFamily = FontFamily.Serif,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 8f)),
                )
            }
        }
    }
}

/** 横幅右侧推荐卡（两张上下平分、与横幅等高对齐）：封面铺满整卡（同大海报），
 * 标题/评分/信息压图底渐变上，不再左图右文留空区；整卡一个焦点、确认进详情。
 * 标题与大横幅同款刮削：TMDB 有官方标题 logo（艺术字）就用 logo，没有退回衬线艺术字文本；
 * 评分/年份/类型/时长同样优先 TMDB 刮削结果，站源字段兜底（art 由外层与横幅一起查好传入）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideRecommendCard(
    item: VodItem,
    backdropUrl: String,
    art: RfwTmdbArt? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            // 右侧两卡焦点整卡左右填满：只白框圈整张卡，无阴影
            .tvImageFocusRing(shape, focused)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        // 封面铺满整卡：横图优先（卡面横版），没横图竖海报等比裁切铺满，不拉伸
        val raw = backdropUrl.ifBlank { item.pic }
        if (raw.isNotBlank()) {
            SubcomposeAsyncImage(
                model = rememberPicModel(raw, sizePx = 720),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
            )
        }
        // 图底压暗渐变：标题/评分压图上可读，图主体不整幅压暗
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.35f to Color.Transparent,
                    1f to Color(0xD90B0E13),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, bottom = 12.dp),
        ) {
            // 片名美化与大横幅同款：TMDB 刮到标题 logo 就压 logo 艺术字，
            // 没有（或 logo 加载失败）退回衬线艺术字文本，长名降字号最多两行
            val logoUrl = art?.logo.orEmpty()
            val titleText: @Composable () -> Unit = {
                val titleSize = when {
                    item.name.length > 18 -> 16.sp
                    item.name.length > 11 -> 18.sp
                    else -> 21.sp
                }
                Text(
                    item.name, fontSize = titleSize, lineHeight = titleSize * 1.18f,
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 8f)),
                )
            }
            if (logoUrl.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModel(logoUrl, sizePx = 480),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier.height(40.dp).fillMaxWidth(0.88f),
                    loading = { Box(Modifier.fillMaxSize()) },
                    error = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { titleText() } },
                )
            } else {
                titleText()
            }
            // 评分/元信息优先 TMDB 刮削结果，站源字段兜底，全部压图底渐变上
            val rating = art?.rating?.takeIf { it.isNotBlank() }?.let { "★ $it" } ?: item.note
            val meta = listOf(
                art?.year?.takeIf { it.isNotBlank() }
                    ?: item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
                art?.genres?.takeIf { it.isNotBlank() } ?: item.type,
                art?.runtime?.takeIf { it.isNotBlank() } ?: item.area,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (rating.isNotBlank() || meta.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (rating.isNotBlank()) {
                        Text(
                            rating, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = Color(0xFFF5BD55), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (meta.isNotBlank()) {
                        if (rating.isNotBlank()) {
                            Text("  ·  ", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.55f))
                        }
                        Text(
                            meta, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 下方海报行卡片：竖版 2:3 比例完整显示竖海报（旧版 16:9 横卡把竖图上下裁掉一大截）。
 * Crop 只裁与 2:3 的微小比例差，不拉伸；片名两行定高，长名不切、行高不跳。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QiyiguoPosterCard(
    item: VodItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            // 登记焦点记忆：不登记则下滑回收横幅时焦点被旧恢复逻辑拽回「精选」
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .tvImageFocusRing(shape, focused)
                .clip(shape)
                .background(scheme.surfaceContainerHighest),
        ) {
            // 卡宽约 1/6 屏，按 480px 解码够清晰且不给弱 GPU 喂大图
            if (item.pic.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModel(item.pic, sizePx = 480),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                    error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                )
            } else if (item.backdrop.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModel(item.backdrop, sizePx = 480),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                    error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                )
            }
            if (item.yearText.isNotBlank() || item.year > 0) {
                Text(
                    item.yearText.ifBlank { "${item.year}" },
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color(0x8C0B0E13))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (item.note.isNotBlank()) {
                Text(
                    item.note, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color(0x8C0B0E13))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.name, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold,
            color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().height(38.dp).padding(horizontal = 1.dp),
        )
    }
}

/** 腾讯风格橙（只作点缀：眉标/当前小图框/评分/选中分类；焦点仍统一白框） */
private val TENCENT_ORANGE = Color(0xFFFF7A1A)

/**
 * 腾讯版横幅右侧轮播小图：16:9 横图，当前张橙框、聚焦白框（焦点纪律不变）。
 * 聚焦即切横幅（外层处理），确认进该条目详情；小图按 480px 解码，不给弱 GPU 喂大图。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TencentPosterCard(
    item: VodItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .tvImageFocusRing(shape, focused)
                .clip(shape)
                .background(scheme.surfaceContainerHighest),
        ) {
            // 横图/竖海报一律 16:9 Crop 铺满整卡：竖图居中 Fit 两侧露紫底、显示不全（Koh 真机）
            val cardPic = item.backdrop.ifBlank { item.pic }
            if (cardPic.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModelLarge(cardPic, 640, 360),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                    error = { Box(Modifier.fillMaxSize().background(scheme.surfaceContainerHighest)) },
                )
            }
            // 图底渐变只压下沿，集数白字可读；静态渐变无动画
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.62f to Color.Transparent,
                        1f to Color(0xB30B0E13),
                    ),
                ),
            )
            if (item.note.isNotBlank()) {
                Text(
                    item.note, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            item.name, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
            color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp),
        )
        val sub = listOf(
            item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
            item.type, item.area,
        ).filter { it.isNotBlank() }.joinToString(" · ")
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = TENCENT_ORANGE,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp),
            )
        }
    }
}

/** 胶片齿孔行：静态小圆角孔，零动画零模糊（流畅优先） */
@Composable
private fun FilmSprockets(count: Int = 8) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        repeat(count) {
            Box(
                Modifier.size(width = 9.dp, height = 6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF2E4A38)),
            )
        }
    }
}

/**
 * Emby 放映队列卡：左 16:9 缩略图 + 片名/元信息 + 右侧胶片齿孔列。
 * 整卡一个焦点、白框只圈整卡、无阴影；确认进详情。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmbyQueueCard(
    item: VodItem,
    backdropUrl: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .tvImageFocusRing(shape, focused)
            .clip(shape)
            .background(EMBY_SURFACE)
            .combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val raw = backdropUrl.ifBlank { item.pic }
        Box(
            Modifier.weight(1.15f).aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF12291B)),
        ) {
            if (raw.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModelLarge(raw, 480, 270),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(Color(0xFF12291B))) },
                    error = { Box(Modifier.fillMaxSize().background(Color(0xFF12291B))) },
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val meta = listOf(
                item.note,
                item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
                item.type,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    meta, fontSize = 12.sp, color = EMBY_GOLD,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        // 右侧齿孔列
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxHeight()) {
            repeat(5) {
                Box(
                    Modifier.size(width = 7.dp, height = 10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF2E4A38)),
                )
            }
        }
    }
}

/**
 * Emby 胶片轨道卡：胶片框（上下齿孔行）+ 16:9 封面铺满 + 片名/元信息。
 * 数据是分类条目不是观看历史：不编造进度条/剩余时间（预览里的进度是示意）。
 * 焦点白框只圈封面图、无阴影。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmbyFilmCard(
    item: VodItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(Color(0xFF0A1F13))
                .border(1.dp, Color(0xFF23402E), shape)
                .padding(vertical = 6.dp),
        ) {
            FilmSprockets()
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp).aspectRatio(16f / 9f)
                    .tvImageFocusRing(RoundedCornerShape(8.dp), focused)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF12291B)),
            ) {
                val cardPic = item.backdrop.ifBlank { item.pic }
                if (cardPic.isNotBlank()) {
                    SubcomposeAsyncImage(
                        model = rememberPicModelLarge(cardPic, 640, 360),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = { Box(Modifier.fillMaxSize().background(Color(0xFF12291B))) },
                        error = { Box(Modifier.fillMaxSize().background(Color(0xFF12291B))) },
                    )
                }
                if (item.note.isNotBlank()) {
                    Text(
                        item.note, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 6.dp)
                            .clip(RoundedCornerShape(6.dp)).background(Color(0x8C07130D))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            FilmSprockets()
        }
        Spacer(Modifier.height(7.dp))
        Text(
            item.name, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
            color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp),
        )
        val sub = listOf(
            item.yearText.ifBlank { if (item.year > 0) "${item.year}" else "" },
            item.type, item.area,
        ).filter { it.isNotBlank() }.joinToString(" · ")
        if (sub.isNotBlank()) {
            Text(
                sub, fontSize = 12.sp, color = EMBY_GREEN.copy(alpha = 0.85f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp),
            )
        }
    }
}
