package com.github.tvbox.osc.mobile.ui.shortdrama

import androidx.activity.compose.BackHandler
import com.github.tvbox.osc.mobile.ui.component.tvHasFocusRing
import com.github.tvbox.osc.mobile.ui.component.TvFastFocusScroll
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.component.tvImageFocusRing
import com.github.tvbox.osc.mobile.ui.component.TvFocusMemory
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.github.tvbox.osc.mobile.data.shortdrama.*
import com.github.tvbox.osc.mobile.ui.detail.VodLinkSpan
import com.github.tvbox.osc.mobile.ui.image.rememberPicModel
import com.github.tvbox.osc.mobile.ui.image.rememberPicModelFit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.ceil
import com.github.tvbox.osc.mobile.ui.adaptive.tabContentPadding
import com.github.tvbox.osc.mobile.ui.theme.isTvUi

/**
 * 短剧剧场 C 版（Koh 2026-12-25 选定）：分类+排序一行胶囊、大横幅轮播、
 * 热播推荐竖版海报行架。流畅优先：横幅切图无动画、聚焦时暂停轮播、
 * 海报行固定列数、焦点只圈图。
 */
@Composable
internal fun DramaTheater(
    state: DramaHomeState, bottomInset: Dp, onRetry: () -> Unit, onRefresh: () -> Unit,
    onLoadMore: () -> Unit, onSelectCategory: (String) -> Unit,
    onSelectFilter: (String, String) -> Unit, onBackFolder: () -> Unit, onItem: (DramaItem) -> Unit,
    onSearch: () -> Unit, onOpenApi: () -> Unit,
    onOpenDetails: (DramaItem) -> Unit, onToggleFavorite: (DramaItem, (Boolean) -> Unit) -> Unit,
) {
    val palette = dramaPalette()
    val horizontal = 28.dp
    Column(Modifier.fillMaxSize().statusBarsPadding().tabContentPadding()) {
        when {
            state.homeLoading -> DramaGridSkeleton(6, horizontal, palette)
            state.homeError.isNotEmpty() -> DramaEmpty(state.homeError, button = if (state.sources.isEmpty()) "配置接口" else "重试",
                onClick = if (state.sources.isEmpty()) onOpenApi else onRetry, icon = Icons.Rounded.CloudOff)
            state.categories.isEmpty() -> DramaEmpty("暂无分类数据", button = "刷新", onClick = onRetry)
            state.levels.isNotEmpty() -> {
                Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = horizontal), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.clip(CircleShape).background(palette.fill).tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp).clickable(onClick = onBackFolder)
                        .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, "返回上一级", Modifier.size(13.dp), tint = palette.text)
                        Spacer(Modifier.width(2.dp)); Text("返回", fontSize = 13.sp, color = palette.text)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(state.folderTitle, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.listLoading -> DramaListSkeleton(palette)
                        state.listError.isNotEmpty() && state.items.isEmpty() -> DramaEmpty(state.listError, button = "重试", onClick = onRefresh, icon = Icons.Rounded.CloudOff)
                        else -> DramaItemCollection(
                            items = state.items, folderMode = true, bottomInset = bottomInset,
                            loadingMore = state.loadingMore, hasMore = state.hasMore,
                            onRefresh = onRefresh, onMore = onLoadMore, onItem = onItem,
                            style = state.sourceStyle ?: state.categories.firstOrNull { it.id == state.selectedCategory }?.style
                                ?: state.items.firstOrNull { it.style != null }?.style,
                        )
                    }
                }
            }
            else -> {
                // 分类胶囊（左）+ 第一组筛选作排序胶囊（右）+ 搜索，同一行
                val sortFilter = state.filters.firstOrNull()
                Row(Modifier.fillMaxWidth().padding(start = horizontal, end = horizontal, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val tabs = rememberLazyListState()
                    LaunchedEffect(state.selectedCategory, state.categories) {
                        val index = state.categories.indexOfFirst { it.id == state.selectedCategory }
                        if (index > 0) tabs.scrollToItem(index, -160)
                    }
                    LazyRow(state = tabs, modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(state.categories, key = { index, item -> "${item.id}#$index" }) { _, category ->
                            DramaChip(category.name, selected = category.id == state.selectedCategory, sort = false) {
                                onSelectCategory(category.id)
                            }
                        }
                    }
                    if (sortFilter != null) {
                        Spacer(Modifier.width(16.dp))
                        val current = state.selectedFilters[sortFilter.key] ?: sortFilter.initial
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            sortFilter.options.forEach { option ->
                                DramaChip(option.name, selected = option.value == current, sort = true) {
                                    if (option.value != current) onSelectFilter(sortFilter.key, option.value)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    var searchFocused by remember { mutableStateOf(false) }
                    Box(Modifier.size(38.dp).clip(CircleShape)
                        .background(if (searchFocused) Color.White else DramaChipFill)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .clickable(onClick = onSearch), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Search, "搜索短剧", Modifier.size(19.dp),
                            tint = if (searchFocused) Color(0xFF0B1B2E) else Color.White)
                    }
                }
                // 其余筛选组各一行胶囊（源站真给了才出现）
                state.filters.drop(1).forEach { filter ->
                    val current = state.selectedFilters[filter.key] ?: filter.initial
                    LazyRow(Modifier.fillMaxWidth().padding(start = horizontal, end = horizontal, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(filter.options, key = { index, option -> "${option.value}#$index" }) { _, option ->
                            DramaChip(option.name, selected = option.value == current, sort = true) {
                                if (option.value != current) onSelectFilter(filter.key, option.value)
                            }
                        }
                    }
                }
                key(state.sourceKey, state.selectedCategory) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            state.listLoading -> DramaGridSkeleton(6, horizontal, palette)
                            state.listError.isNotEmpty() && state.items.isEmpty() -> DramaEmpty(state.listError, button = "重试", onClick = onRefresh, icon = Icons.Rounded.CloudOff)
                            state.items.isEmpty() -> DramaEmpty("暂无内容")
                            else -> DramaTheaterC(
                                state = state, horizontal = horizontal, bottomInset = bottomInset,
                                onLoadMore = onLoadMore, onItem = onItem,
                                onOpenDetails = onOpenDetails, onToggleFavorite = onToggleFavorite,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val DramaChipFill = Color(0xFF1C2F47)
private val DramaChipCyan = Color(0xFF3EC6E0)

/** C 版胶囊：分类选中青底、排序选中白底；聚焦统一白底深字+青边，与选中态可区分。 */
@Composable
private fun DramaChip(text: String, selected: Boolean, sort: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> Color.White
        selected && sort -> Color.White
        selected -> DramaChipCyan
        else -> DramaChipFill
    }
    val fg = if (focused || selected) Color(0xFF0B1B2E) else Color(0xFFD7E3F2)
    Text(text, Modifier.clip(CircleShape).background(bg)
        .then(if (focused) Modifier.border(2.dp, DramaChipCyan, CircleShape) else Modifier)
        .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 8.dp),
        fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1,
        fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Normal, color = fg)
}

@Composable
private fun DramaTheaterC(
    state: DramaHomeState, horizontal: Dp, bottomInset: Dp,
    onLoadMore: () -> Unit, onItem: (DramaItem) -> Unit,
    onOpenDetails: (DramaItem) -> Unit, onToggleFavorite: (DramaItem, (Boolean) -> Unit) -> Unit,
) {
    val palette = dramaPalette()
    val bannerItems = remember(state.items) { state.items.filter { !it.isFolder }.take(5) }
    // 横幅占掉的前几部不进海报行，避免同屏重复；片子太少时整表进
    val shelfItems = remember(state.items, bannerItems.size) {
        if (state.items.size > bannerItems.size + 4) state.items.drop(bannerItems.size) else state.items
    }
    val rows = remember(shelfItems) { shelfItems.chunked(8) }
    val listState = rememberLazyListState()
    val currentMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(rows.size, state.loadingMore, state.hasMore) {
        if (!state.hasMore || state.loadingMore) return@LaunchedEffect
        snapshotFlow {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            last != null && last >= rows.size - 1
        }.distinctUntilChanged().collect { if (it) currentMore() }
    }
    val categoryName = state.categories.firstOrNull { it.id == state.selectedCategory }?.name.orEmpty()
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = horizontal, end = horizontal, top = 2.dp, bottom = bottomInset + 16.dp)) {
        if (bannerItems.isNotEmpty()) item(key = "banner") {
            DramaBanner(bannerItems, categoryName, onItem, onOpenDetails, onToggleFavorite)
        }
        item(key = "shelf-title") {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("热播推荐", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = palette.text)
                Spacer(Modifier.weight(1f))
                Text("左右选片 · 下键翻行", fontSize = 13.sp, color = palette.tertiary)
            }
        }
        itemsIndexed(rows, key = { index, _ -> "row$index" }) { index, row ->
            if (index == 1) Text("全部短剧", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = palette.text,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { item ->
                    DramaShelfCard(item, palette, Modifier.weight(1f)) { onItem(item) }
                }
                repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (state.loadingMore) item(key = "more") { DramaMoreLoading(palette) }
        else if (!state.hasMore && shelfItems.size > 8) item(key = "end") { DramaEndFooter(palette) }
    }
}

/** 大横幅轮播：12 秒切一张、无淡入淡出；焦点在横幅内时暂停，不抢焦不换图。 */
@Composable
private fun DramaBanner(
    items: List<DramaItem>, categoryName: String, onItem: (DramaItem) -> Unit,
    onOpenDetails: (DramaItem) -> Unit, onToggleFavorite: (DramaItem, (Boolean) -> Unit) -> Unit,
) {
    var index by remember(items) { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    val item = items[index.coerceIn(0, items.lastIndex)]
    LaunchedEffect(index, focused, items.size) {
        if (focused || items.size < 2) return@LaunchedEffect
        delay(12_000)
        index = (index + 1) % items.size
    }
    // 预解码下一张（前景 Fit + 模糊底同请求），切图不闪
    val next = items[(index + 1) % items.size]
    if (next.pic.isNotBlank()) {
        AsyncImage(model = rememberPicModelFit(next.pic, 720, 1000), contentDescription = null,
            contentScale = ContentScale.Fit, modifier = Modifier.size(1.dp), alpha = 0f)
        AsyncImage(model = rememberPicModel(next.pic, 96), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.size(1.dp), alpha = 0f)
    }
    // pic 实际宽高比（解码后才知道）；>=1.2 视为横图铺满，否则竖封面不硬裁
    var picLandscape by remember(item.pic) { mutableStateOf(false) }
    val title = remember(item.name) { stripDramaHtml(item.name) }
    val typeName = remember(item.type) { stripDramaHtml(item.type) }
    val meta = remember(item.remarks, item.numericYear, item.type) {
        listOf(stripDramaHtml(item.remarks), item.numericYear, stripDramaHtml(item.type))
            .filter { it.isNotBlank() }.distinct().joinToString(" · ")
    }
    val desc = remember(item.content) { stripDramaHtml(item.content) }
    var favorite by remember(item.key) { mutableStateOf(ShortDramaRepository.isFavorite(item.sourceKey, item.id)) }
    Box(Modifier.fillMaxWidth().height(292.dp).clip(RoundedCornerShape(16.dp)).background(DramaChipFill)
        .onFocusChanged { focused = it.hasFocus }) {
        if (item.pic.isNotBlank()) {
            if (picLandscape) {
                // 横图才铺满裁切（等比不拉伸）
                AsyncImage(model = rememberPicModel(item.pic, 960), contentDescription = item.name,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                // 竖封面硬裁宽幅只剩中间一条、头和标题全切（Koh 真机「大海报剪切」）：
                // 同图 96px 小图拉大作模糊底+压暗，右侧放完整竖封面 Fit 不裁，
                // 与奇异果/腾讯横幅同款；流畅版不做实时模糊。
                AsyncImage(model = rememberPicModel(item.pic, 96), contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Color(0x8C0A1626)))
                AsyncImage(model = rememberPicModelFit(item.pic, 720, 1000), contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                        .padding(top = 18.dp, bottom = 18.dp, end = 36.dp)
                        .aspectRatio(.72f).clip(RoundedCornerShape(12.dp)),
                    onSuccess = { state ->
                        val size = state.painter.intrinsicSize
                        if (size.width > 0f && size.height > 0f && size.width / size.height >= 1.2f) {
                            picLandscape = true
                        }
                    })
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            listOf(Color(0xE60A1626), Color(0x990A1626), Color.Transparent))))
        Column(Modifier.align(Alignment.CenterStart).padding(start = 44.dp, end = 320.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(20.dp).background(DramaChipCyan))
                Spacer(Modifier.width(10.dp))
                Text(listOf("今日热播", categoryName.ifBlank { typeName })
                    .filter { it.isNotBlank() }.joinToString(" · "),
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DramaChipCyan, maxLines = 1)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontSize = 46.sp, lineHeight = 54.sp, fontWeight = FontWeight.Bold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(meta, fontSize = 16.sp, color = Color(0xFFF2C879), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (desc.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(desc, fontSize = 15.sp, color = Color.White.copy(alpha = .82f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DramaBannerButton("▶ 立即播放", primary = true) { onItem(item) }
                DramaBannerButton("选集", primary = false) { onOpenDetails(item) }
                DramaBannerButton(if (favorite) "♥ 已收藏" else "＋ 收藏", primary = false) {
                    onToggleFavorite(item) { favorite = it }
                }
            }
        }
        if (items.size > 1) Row(Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, _ ->
                Box(Modifier.height(7.dp).width(if (i == index) 22.dp else 7.dp).clip(CircleShape)
                    .background(if (i == index) Color.White else Color.White.copy(alpha = .45f)))
            }
        }
    }
}

@Composable
private fun DramaBannerButton(text: String, primary: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(text, Modifier.clip(CircleShape)
        .background(if (focused || primary) Color.White else Color(0xB31C2F47))
        .border(1.5.dp, if (focused) DramaChipCyan else Color.White.copy(alpha = .55f), CircleShape)
        .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick)
        .padding(horizontal = 30.dp, vertical = 11.dp),
        fontSize = 16.sp, lineHeight = 20.sp, maxLines = 1, fontWeight = FontWeight.Bold,
        color = if (focused || primary) Color(0xFF0B1B2E) else Color.White)
}

/** C 版海报卡：竖版封面、集数压图底、标题一行、类型·年份小字；白框只圈图。 */
@Composable
private fun DramaShelfCard(item: DramaItem, palette: DramaPalette, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val remarks = remember(item.remarks) { stripDramaHtml(item.remarks) }
    val title = remember(item.name) { stripDramaHtml(item.name) }
    val meta = remember(item.type, item.numericYear) {
        listOf(stripDramaHtml(item.type), item.numericYear).filter { it.isNotBlank() }.joinToString(" · ")
    }
    var focused by remember { mutableStateOf(false) }
    Column(modifier.clip(RoundedCornerShape(10.dp)).dramaCardFocus { focused = it }.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(.72f).tvImageFocusRing(RoundedCornerShape(10.dp), focused)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(palette.fill)) {
                DramaPoster(item, Modifier.fillMaxSize())
                if (remarks.isNotEmpty()) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .66f))))
                    .padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 7.dp)) {
                    Text(remarks, color = Color.White, fontSize = 12.sp, lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, style = DramaVideoText)
                }
            }
            if (item.yearTag.isNotEmpty()) DramaHotTag(item.yearTag, Modifier.align(Alignment.TopStart).padding(5.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
            color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(meta.ifEmpty { " " }, fontSize = 12.5.sp, lineHeight = 16.sp, color = palette.tertiary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DramaItemCollection(
    items: List<DramaItem>, folderMode: Boolean, bottomInset: Dp,
    loadingMore: Boolean, hasMore: Boolean, onRefresh: () -> Unit, onMore: () -> Unit, onItem: (DramaItem) -> Unit,
    style: DramaStyle? = null, firstFocus: FocusRequester? = null,
) {
    // 列数按实际可用宽度算：横屏让出侧栏后剩下多少就排多少
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val width = maxWidth.value.toInt()
    val large = width >= 600
    val palette = dramaPalette()
    val horizontal = if (large) 20.dp else 16.dp
    val grid = rememberLazyGridState()
    val currentMore by rememberUpdatedState(onMore)
    val listMode = folderMode || style?.isList == true
    LaunchedEffect(items.size, loadingMore, hasMore, listMode) {
        if (!hasMore || loadingMore) return@LaunchedEffect
        snapshotFlow {
            val last = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            last != null && last >= items.size - 5
        }.distinctUntilChanged().collect { if (it) currentMore() }
    }
    PullToRefreshBox(isRefreshing = false, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        when {
            items.isEmpty() -> DramaEmpty("暂无内容", subtitle = "下拉刷新试试")
            // 列表样式：宽屏两列并排，窄屏单列
            listMode -> TvFastFocusScroll { LazyVerticalGrid(state = grid, columns = GridCells.Fixed(if (width >= 760) 2 else 1), modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = horizontal, end = horizontal, top = 6.dp, bottom = bottomInset + 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                gridItemsIndexed(items, key = { index, item -> "${item.key}#$index" }) { index, item ->
                    DramaListTile(item, onClick = { onItem(item) }, ratio = dramaRatio(item.style ?: style),
                        modifier = if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                }
                if (loadingMore) item(span = { GridItemSpan(maxLineSpan) }) { DramaMoreLoading(palette) }
                else if (!hasMore && items.size > 8) item(span = { GridItemSpan(maxLineSpan) }) { DramaEndFooter(palette) }
            } }
            else -> {
                val ratio = dramaRatio(style)
                val oval = style?.isOval == true
                // Wide posters need fewer, wider columns. Oval avatars use a fixed count: three per row on
                // phones, since a ceil-based count gives four and the circles end up too small.
                val maximum = when {
                    ratio > 1.2f -> when { width >= 1200 -> 320; width >= 760 -> 280; else -> 200 }
                    else -> when { width >= 1200 -> 200; width >= 900 -> 180; width >= 600 -> 160; else -> 130 }
                }
                val columns = if (oval) when { width >= 900 -> 6; width >= 600 -> 5; else -> 3 }
                    else ceil((width - horizontal.value * 2) / maximum).toInt().coerceAtLeast(1)
                TvFastFocusScroll { LazyVerticalGrid(state = grid, columns = GridCells.Fixed(columns), modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = horizontal, end = horizontal, top = 6.dp, bottom = bottomInset + 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (large) 14.dp else 10.dp), verticalArrangement = Arrangement.spacedBy(if (large) 18.dp else 14.dp)) {
                    gridItemsIndexed(items, key = { index, item -> "${item.key}#$index" }) { _, item ->
                        // An item's own style refines the shape, but the column count stays per category.
                        val itemStyle = item.style?.takeUnless { it.isList } ?: style
                        DramaPosterCard(item, palette, ratio = dramaRatio(itemStyle), oval = itemStyle?.isOval == true, onClick = { onItem(item) })
                    }
                    if (loadingMore) item(span = { GridItemSpan(maxLineSpan) }) { DramaMoreLoading(palette) }
                    else if (!hasMore && items.size > 9) item(span = { GridItemSpan(maxLineSpan) }) { DramaEndFooter(palette) }
                } }
            }
        }
    }
    }
}

/** Short-drama posters default to a tall 0.72 cover; oval is always 1:1. */
private const val DRAMA_POSTER_RATIO = .72f
private fun dramaRatio(style: DramaStyle?): Float = when {
    style == null -> DRAMA_POSTER_RATIO
    style.isOval -> 1f
    style.ratio > 0f -> style.ratio
    else -> DRAMA_POSTER_RATIO
}

@Composable
private fun DramaEndFooter(palette: DramaPalette) {
    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.width(28.dp).height(.5.dp).background(palette.tertiary.copy(alpha = .5f)))
        Text("已经到底了", Modifier.padding(horizontal = 10.dp), fontSize = 12.sp, color = palette.tertiary)
        Box(Modifier.width(28.dp).height(.5.dp).background(palette.tertiary.copy(alpha = .5f)))
    }
}

/**
 * 短剧卡片焦点登记：整卡可聚焦并登记 TvFocusMemory（播放页返回时焦点回原封面），
 * 白框由调用方用 tvImageFocusRing 只画在封面图上，不圈标题。
 */
@Composable
private fun Modifier.dramaCardFocus(onFocused: (Boolean) -> Unit): Modifier {
    val key = remember { Any() }
    val requester = remember { FocusRequester() }
    var registered by remember { mutableStateOf(false) }
    DisposableEffect(key) { onDispose { if (registered) TvFocusMemory.disposed(key) } }
    return this.focusRequester(requester).onFocusChanged {
        onFocused(it.isFocused)
        if (it.isFocused) {
            if (!registered) { registered = true; TvFocusMemory.requesters[key] = requester }
            TvFocusMemory.focused(key)
        }
    }
}

@Composable
private fun DramaPosterCard(item: DramaItem, palette: DramaPalette, ratio: Float, oval: Boolean, onClick: () -> Unit) {
    val width = LocalConfiguration.current.screenWidthDp
    val large = width >= 600
    val remarks = stripDramaHtml(item.remarks)
    val shape = if (oval) CircleShape else RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).dramaCardFocus { focused = it }.clickable(onClick = onClick),
        horizontalAlignment = if (oval) Alignment.CenterHorizontally else Alignment.Start) {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).tvImageFocusRing(shape, focused)) {
            Box(Modifier.fillMaxSize().clip(shape).background(palette.fill)) {
                DramaPoster(item, Modifier.fillMaxSize())
                // A strip across a circle crops badly, so oval cards move the remark under the name.
                if (remarks.isNotEmpty() && !oval) {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .66f))))
                        .padding(start = 7.dp, end = 7.dp, top = 22.dp, bottom = 6.dp)) {
                        Text(remarks, color = Color.White, fontSize = if (large) 11.sp else 10.5.sp, lineHeight = 13.sp,
                            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, style = DramaVideoText)
                    }
                }
            }
            if (item.yearTag.isNotEmpty()) DramaHotTag(item.yearTag, Modifier.align(Alignment.TopStart).then(if (oval) Modifier else Modifier.padding(5.dp)))
            if (item.numericYear.isNotEmpty() && !oval) Text(item.numericYear, Modifier.align(Alignment.TopEnd).padding(5.dp)
                .clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = .5f)).padding(horizontal = 4.dp, vertical = 1.dp),
                color = Color.White, fontSize = 9.5.sp, lineHeight = 12.sp)
        }
        Spacer(Modifier.height(7.dp))
        Text(stripDramaHtml(item.name), fontSize = when { width >= 1200 -> 15.sp; large -> 14.sp; else -> 13.5.sp },
            lineHeight = if (large) 19.sp else 18.sp, fontWeight = FontWeight.Medium, color = palette.text,
            maxLines = if (oval) 1 else 2, minLines = if (oval) 1 else 2, overflow = TextOverflow.Ellipsis,
            textAlign = if (oval) TextAlign.Center else TextAlign.Start, modifier = Modifier.padding(horizontal = 1.dp))
        if (oval && remarks.isNotEmpty()) Text(remarks, fontSize = 11.5.sp, lineHeight = 14.sp, color = palette.tertiary,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Highlight tag for a non-numeric vod_year such as "爆剧" / "新剧", in the red short-drama gradient. */
@Composable
internal fun DramaHotTag(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp))
        .background(Brush.horizontalGradient(DramaGradient)).padding(horizontal = 5.dp, vertical = 1.5.dp),
        color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

@Composable
internal fun DramaPoster(item: DramaItem, modifier: Modifier = Modifier, folderIcon: Boolean = false) {
    val palette = dramaPalette()
    // The cover always wins; the folder icon is only the placeholder when a folder has no picture.
    val folderPlaceholder = item.isFolder && folderIcon
    Box(modifier.background(palette.fill), contentAlignment = Alignment.Center) {
        Icon(if (folderPlaceholder) Icons.Rounded.Folder else Icons.Outlined.MovieFilter, null,
            Modifier.size(if (folderIcon) 28.dp else 30.dp), tint = if (folderPlaceholder) palette.accent else palette.tertiary.copy(alpha = .6f))
        if (item.pic.isNotBlank()) AsyncImage(
            model = rememberPicModel(item.pic), contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun DramaListTile(item: DramaItem, onClick: () -> Unit, search: Boolean = false, ratio: Float = DRAMA_POSTER_RATIO, modifier: Modifier = Modifier) {
    val palette = dramaPalette()
    val shape = RoundedCornerShape(12.dp)
    val oval = item.style?.isOval == true
    var focused by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().clip(shape)
        .then(if (search && palette.wallpaper) Modifier.background(palette.card) else Modifier)
        .dramaCardFocus { focused = it }.clickable(onClick = onClick)
        .padding(horizontal = if (search && palette.wallpaper) 10.dp else 2.dp, vertical = if (search) 10.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        // Height stays fixed so wide or square covers in a list do not change the row rhythm.
        val coverHeight = if (search) 108.dp else 92.dp
        Box(Modifier.height(coverHeight).width((coverHeight * ratio).coerceIn(56.dp, 164.dp))
            .tvImageFocusRing(if (oval) CircleShape else RoundedCornerShape(8.dp), focused)) {
            DramaPoster(item, Modifier.fillMaxSize().clip(if (oval) CircleShape else RoundedCornerShape(8.dp)), folderIcon = !search)
            if (item.yearTag.isNotEmpty()) DramaHotTag(item.yearTag, Modifier.align(Alignment.TopStart))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stripDramaHtml(item.name), fontSize = if (search) 16.sp else 15.sp, lineHeight = if (search) 21.sp else 20.sp,
                fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOf(stripDramaHtml(item.remarks), item.numericYear, item.type.takeIf { search }.orEmpty())
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(meta, fontSize = 12.5.sp, color = palette.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (search) {
                val content = stripDramaHtml(item.content)
                if (content.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(content, fontSize = 12.sp, lineHeight = 17.sp, color = palette.tertiary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        when {
            item.isFolder -> Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = palette.tertiary)
            search -> DramaPillButton("播放", onClick, compact = true, icon = Icons.Rounded.PlayArrow, focusable = false) // 与整行同动作，不单独停焦
            else -> Icon(Icons.Rounded.PlayCircleOutline, null, Modifier.size(22.dp), tint = palette.tertiary)
        }
    }
}

@Composable
internal fun DramaSearchScreen(sourceKey: String, initial: String, onBack: () -> Unit, onItem: (DramaItem) -> Unit) {
    val scope = rememberCoroutineScope()
    var keyword by remember(sourceKey) { mutableStateOf(initial) }
    var searched by remember(sourceKey) { mutableStateOf(false) }
    var loading by remember(sourceKey) { mutableStateOf(false) }
    var error by remember(sourceKey) { mutableStateOf("") }
    var results by remember(sourceKey) { mutableStateOf<List<DramaItem>>(emptyList()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var request by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun search() {
        val query = keyword.trim()
        if (query.isEmpty()) return
        keyboard?.hide()
        job?.cancel()
        val generation = ++request
        searched = true; loading = true; error = ""
        job = scope.launch {
            try {
                val page = ShortDramaRepository.search(sourceKey, query, 1)
                if (generation == request) results = page.items
            } catch (failure: Throwable) {
                if (failure is CancellationException) throw failure
                if (generation == request) error = failure.message ?: "搜索失败"
            } finally { if (generation == request) loading = false }
        }
    }
    LaunchedEffect(sourceKey) { if (initial.isNotBlank()) search() else { delay(100); focus.requestFocus() } }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }
    BackHandler(onBack = onBack)
    DramaPageBackdrop {
        val palette = dramaPalette()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.tvHasFocusRing(CircleShape)) { Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, "返回", Modifier.size(20.dp), tint = palette.text) }
                Row(Modifier.weight(1f).height(38.dp).tvHasFocusRing(CircleShape).clip(CircleShape).background(palette.fill).padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(19.dp), tint = palette.tertiary)
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (keyword.isEmpty()) Text("搜索短剧名称", fontSize = 14.sp, color = palette.tertiary, maxLines = 1)
                        BasicTextField(value = keyword, onValueChange = { keyword = it }, singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = palette.text), cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus))
                    }
                    if (keyword.isNotEmpty()) Box(Modifier.size(30.dp).clip(CircleShape).tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp).clickable { keyword = "" }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Cancel, "清空关键词", Modifier.size(17.dp), tint = palette.tertiary)
                    }
                }
                Text("搜索", Modifier.clip(CircleShape).tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp).clickable { search() }.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (keyword.isBlank()) palette.tertiary else palette.accent)
                Text("取消", Modifier.clip(CircleShape).tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp).clickable(onClick = onBack).padding(start = 2.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    fontSize = 15.sp, color = palette.secondary)
            }
            when {
                loading -> DramaListSkeleton(palette)
                error.isNotEmpty() -> DramaEmpty(error, button = "重试", onClick = { search() }, icon = Icons.Rounded.CloudOff)
                !searched -> DramaEmpty("搜索你想看的短剧", subtitle = "输入剧名后点击键盘上的搜索", icon = Icons.Rounded.Search)
                results.isEmpty() -> DramaEmpty("未找到相关短剧", subtitle = "换个关键词试试", icon = Icons.Rounded.SearchOff)
                else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (palette.wallpaper) 10.dp else 2.dp)) {
                    item {
                        Text("共找到 ${results.size} 部相关短剧", fontSize = 12.5.sp, color = palette.tertiary,
                            modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 6.dp))
                    }
                    itemsIndexed(results, key = { index, item -> "${item.key}#$index" }) { _, item -> DramaListTile(item, onClick = { onItem(item) }, search = true) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DramaFolderScreen(folder: DramaItem, onBack: () -> Unit, onItem: (DramaItem) -> Unit) {
    DramaResultScreen(
        title = stripDramaHtml(folder.name),
        load = { page -> ShortDramaRepository.category(folder.sourceKey, folder.id, page) },
        onBack = onBack, onItem = onItem,
    )
}

/** 简介超链接的分类列表：有分类 id 拉该分类（带筛选），只有名字就退回关键词搜索 */
@Composable
internal fun DramaLinkScreen(sourceKey: String, span: VodLinkSpan, onBack: () -> Unit, onItem: (DramaItem) -> Unit) {
    val name = span.categoryName.ifBlank { span.text }
    key(sourceKey, span.categoryId, name) {
        DramaResultScreen(
            title = name,
            load = { page ->
                if (span.categoryId.isBlank()) ShortDramaRepository.search(sourceKey, name, page)
                else ShortDramaRepository.category(sourceKey, span.categoryId, page, span.filters)
            },
            onBack = onBack, onItem = onItem,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DramaResultScreen(title: String, load: suspend (Int) -> DramaPage, onBack: () -> Unit, onItem: (DramaItem) -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember(title) { mutableStateOf<List<DramaItem>>(emptyList()) }
    var loading by remember(title) { mutableStateOf(true) }
    var more by remember(title) { mutableStateOf(false) }
    var error by remember(title) { mutableStateOf("") }
    var page by remember(title) { mutableIntStateOf(0) }
    var hasMore by remember(title) { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    fun loadMore(append: Boolean = false) {
        if (append && (loading || more || !hasMore)) return
        job?.cancel()
        val request = ++generation
        val next = if (append) page + 1 else 1
        loading = !append; more = append; error = ""
        job = scope.launch {
            try {
                val result = load(next)
                if (generation != request) return@launch
                items = if (append) (items + result.items).distinctBy { it.key } else result.items
                page = next
                hasMore = result.items.isNotEmpty() && (result.pageCount <= 0 || next < result.pageCount)
            } catch (failure: Throwable) {
                if (failure is CancellationException) throw failure
                if (generation == request) error = failure.message ?: "加载失败"
            } finally { if (generation == request) { loading = false; more = false } }
        }
    }
    val firstFocus = remember(title) { FocusRequester() }
    val backFocus = remember(title) { FocusRequester() }
    var claimed by remember(title) { mutableStateOf(false) }
    LaunchedEffect(loading, items.isEmpty(), error) {
        if (claimed || loading) return@LaunchedEffect
        delay(200)
        val target = if (items.isNotEmpty()) firstFocus else backFocus
        if (runCatching { target.requestFocus() }.getOrDefault(false)) claimed = true
    }
    LaunchedEffect(title) { loadMore() }
    DisposableEffect(title) { onDispose { job?.cancel() } }
    BackHandler(onBack = onBack)
    DramaPageBackdrop {
        val palette = dramaPalette()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.focusRequester(backFocus).tvHasFocusRing(CircleShape)) { Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, "返回", Modifier.size(20.dp), tint = palette.text) }
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (items.isNotEmpty()) Text("${items.size}${if (hasMore) "+" else ""} 部", fontSize = 11.sp, color = palette.tertiary)
                }
            }
            when {
                loading -> DramaListSkeleton(palette)
                error.isNotEmpty() && items.isEmpty() -> DramaEmpty(error, button = "重试", onClick = { loadMore() }, icon = Icons.Rounded.CloudOff)
                items.isEmpty() -> DramaEmpty("没有找到相关内容", icon = Icons.Rounded.MovieFilter)
                else -> DramaItemCollection(items, folderMode = true, bottomInset = 8.dp, loadingMore = more, hasMore = hasMore,
                    onRefresh = { loadMore() }, onMore = { loadMore(true) }, onItem = onItem, firstFocus = firstFocus)
            }
        }
    }
}

internal fun stripDramaHtml(text: String): String = android.text.Html.fromHtml(text, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim()
