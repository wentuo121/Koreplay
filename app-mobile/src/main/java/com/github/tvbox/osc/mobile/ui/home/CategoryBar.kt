package com.github.tvbox.osc.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.github.tvbox.osc.mobile.data.CategoryItem
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.component.tvFocusMemoryRegister
import com.github.tvbox.osc.mobile.ui.image.rememberPicModel
import com.github.tvbox.osc.mobile.ui.modern.ModernIcons
import com.github.tvbox.osc.mobile.ui.theme.isTvUi
import com.github.tvbox.osc.mobile.ui.theme.LocalThemeConfig
import com.github.tvbox.osc.mobile.ui.wallpaper.WallpaperStore
import com.github.tvbox.osc.mobile.ui.wallpaper.isActive
import com.github.tvbox.osc.mobile.ui.wallpaper.useLightText
import com.github.tvbox.osc.mobile.ui.wallpaper.textColor
import com.github.tvbox.osc.mobile.ui.wallpaper.iconColor
import com.github.tvbox.osc.mobile.ui.wallpaper.wallpaperSurface
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.tvbox.osc.mobile.data.ListDisplayStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/**
 * 焦点恢复（稳定 key 版）：元素正被聚焦时离开组合（进详情/搜索、切页），
 * 记下它的 key；回来重组后把焦点还给它。滚动出屏的未聚焦元素不记，不会抢焦点。
 * TvFocusMemory 用一次性 key，页面重组后 requester 已换，靠它恢复不到原海报/分类。
 */
internal object TvFocusRestore {
    var pendingKey: String? = null
}

internal fun Modifier.tvFocusRestore(key: String): Modifier = composed {
    val requester = androidx.compose.runtime.remember { FocusRequester() }
    var wasFocused by androidx.compose.runtime.remember { mutableStateOf(false) }
    var focusLostAt by androidx.compose.runtime.remember { mutableStateOf(0L) }
    DisposableEffect(key) {
        onDispose {
            // 进详情时焦点先被详情页拿走、本元素才销毁：失焦 1 秒内销毁也算「聚焦时离开」
            val now = System.currentTimeMillis()
            if (wasFocused && (focusLostAt == 0L || now - focusLostAt < 1_000)) {
                TvFocusRestore.pendingKey = key
            }
        }
    }
    val restoreVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    LaunchedEffect(key, restoreVisible) {
        if (!restoreVisible) return@LaunchedEffect
        if (TvFocusRestore.pendingKey != key) return@LaunchedEffect
        // 从导航进的页出来回原导航项：分类行延迟恢复不能把焦点抢回首页
        if (com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()) {
            TvFocusRestore.pendingKey = null
            return@LaunchedEffect
        }
        repeat(3) {
            delay(if (it == 0) 250 else 350)
            if (com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()) {
                TvFocusRestore.pendingKey = null
                return@LaunchedEffect
            }
            if (TvFocusRestore.pendingKey != key) return@LaunchedEffect
            if (runCatching { requester.requestFocus() }.getOrDefault(false)) {
                TvFocusRestore.pendingKey = null
                return@LaunchedEffect
            }
        }
        if (TvFocusRestore.pendingKey == key) TvFocusRestore.pendingKey = null
    }
    this.focusRequester(requester).onFocusChanged {
        if (it.isFocused) {
            wasFocused = true
            focusLostAt = 0L
            // 用户已经自己落了焦点，别再把 pending 的恢复抢回来
            if (TvFocusRestore.pendingKey != key) TvFocusRestore.pendingKey = null
        } else if (wasFocused) {
            focusLostAt = System.currentTimeMillis()
        }
    }
}

/**
 * 遥控确认键长按：combinedClickable 的 onLongClick 只认触摸指针，
 * 遥控 DPAD_CENTER/ENTER 按住再久也只在抬起时触发一次 click（真机长按刷新没生效的根因）。
 * 这里在 preview 阶段接管确认键：按下起 550ms 计时（不依赖遥控是否发 repeat），
 * 到时触发长按并吞掉抬起的 click；短按抬起时补发 click，行为与原来一致。
 */
internal fun Modifier.tvConfirmLongPress(
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = composed {
    if (!enabled) {
        this
    } else {
        val scope = rememberCoroutineScope()
        var job by remember { mutableStateOf<Job?>(null) }
        var down by remember { mutableStateOf(false) }
        var longFired by remember { mutableStateOf(false) }
        DisposableEffect(Unit) { onDispose { job?.cancel() } }
        this
            .onFocusChanged { if (!it.isFocused) { job?.cancel(); down = false } }
            .onPreviewKeyEvent { event ->
                if (event.key != Key.DirectionCenter && event.key != Key.Enter && event.key != Key.NumPadEnter) {
                    false
                } else when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (!down) {
                            down = true
                            longFired = false
                            job?.cancel()
                            job = scope.launch {
                                delay(550)
                                if (down) {
                                    longFired = true
                                    onLongClick()
                                }
                            }
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        val wasDown = down
                        down = false
                        job?.cancel()
                        if (wasDown && !longFired) onClick()
                        longFired = false
                        true
                    }
                    else -> true
                }
            }
    }
}

/**
 * 分类行焦点句柄：海报墙首行上键经它落当前分类 chip。
 * 选中 chip 若已被横滚出屏（未组合），先滚回完整可见再落焦，不让上键落空。
 */
class CategoryFocusHandle {
    internal var action: (() -> Boolean)? = null
    fun requestFocus(): Boolean = action?.invoke() ?: false
}

/**
 * 分类栏：果冻质感页签 + 筛选/样式/分类弹窗三个入口。
 * TV（方案C）：行固定在顶部导航下，行高/字号放大；没有单独顶栏，
 * 接口 logo、站源名、推送并进这一行（[tvSourceName] 非空时），搜索/历史/收藏在顶部导航。
 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun CategoryBar(
    classes: List<CategoryItem>,
    selectedTypeId: String,
    displayStyle: ListDisplayStyle,
    showFilters: Boolean,
    hasFilters: Boolean,
    canGoBack: Boolean,
    onSelect: (String) -> Unit,
    /** 长按分类 chip 刷新当前分类（Koh：光标在分类上长按确认=刷新） */
    onRefreshCategory: () -> Unit = {},
    onBack: () -> Unit,
    onCycleStyle: () -> Unit,
    onToggleFilters: () -> Unit,
    onOpenPicker: () -> Unit,
    tvSourceName: String? = null,
    tvLogoUrl: String = "",
    onTvLogoClick: () -> Unit = {},
    onTvLogoLongClick: () -> Unit = {},
    onTvTitleClick: () -> Unit = {},
    onTvPush: (() -> Unit)? = null,
    /** 海报墙首行上键的落点：挂在当前选中分类 chip 上 */
    selectedFocusRequester: FocusRequester? = null,
    focusHandle: CategoryFocusHandle? = null,
    /** 分类行下键出口：返回 true 表示已交回海报墙（落原列海报） */
    onExitDown: () -> Boolean = { false },
    /** 腾讯风格首页：选中分类橙胶囊（聚焦仍白底深字，焦点纪律不变） */
    orangeSelected: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val tvUi = isTvUi()
    val rowHeight = if (tvUi) 58.dp else 50.dp
    // 壁纸模式：行底透明、图标切壁纸色
    val wallpaper by WallpaperStore.state.collectAsStateWithLifecycle()
    val hasWallpaper = wallpaper.isActive
    // saveable：进详情再返回时分类行停在离开的位置，焦点还得到原 chip
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    androidx.compose.runtime.SideEffect {
        focusHandle?.action = {
            val index = classes.indexOfFirst { it.id == selectedTypeId }
            val requester = selectedFocusRequester
            when {
                index < 0 || requester == null -> false
                else -> {
                    val info = listState.layoutInfo
                    val visible = info.visibleItemsInfo.firstOrNull { it.index == index }
                    val fullyVisible = visible != null &&
                        visible.offset >= info.viewportStartOffset &&
                        visible.offset + visible.size <= info.viewportEndOffset
                    if (fullyVisible) {
                        runCatching { requester.requestFocus() }.getOrDefault(false)
                    } else {
                        scope.launch {
                            centerLazyItem(listState, index, animate = false)
                            delay(60)
                            runCatching { requester.requestFocus() }
                        }
                        true
                    }
                }
            }
        }
    }
    DisposableEffect(focusHandle) {
        onDispose { focusHandle?.action = null }
    }
    // 分类行左右键显式逐个移焦：几何搜索在 LazyRow 里会跳过/落空
    // （星河共影虎牙/斗鱼/抖音/快手那排够不着），目标未组合先滚到位再落焦
    val chipRequesters = remember(classes.map { it.id }) { classes.map { FocusRequester() } }
    fun moveChip(from: Int, delta: Int): Boolean {
        val target = from + delta
        if (target !in classes.indices) return false
        val requester = chipRequesters.getOrNull(target) ?: return false
        if (runCatching { requester.requestFocus() }.getOrDefault(false)) return true
        scope.launch {
            centerLazyItem(listState, target, animate = false)
            delay(60)
            runCatching { requester.requestFocus() }
        }
        return true
    }
    // 已对齐过的分类：返回页面时选中分类没变就别再把行拽回中央；真换分类才滚
    var centeredTypeId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedTypeId, classes.size) {
        val index = classes.indexOfFirst { it.id == selectedTypeId }
        if (index < 0 || centeredTypeId == selectedTypeId) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        when {
            // 首次进来且行还在起点：直接就位（无动画）
            centeredTypeId == null && listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset == 0 -> listState.scrollToItem(index)
            // 恢复了离开时的滚动位置：不拽
            centeredTypeId == null -> Unit
            else -> centerLazyItem(listState, index, animate = true)
        }
        centeredTypeId = selectedTypeId
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .background(wallpaperSurface(scheme.surface))
            // 分类行上下交接（整行统一，chip/站源/右侧图标都适用）：
            // 上键几何直达顶部导航行；下键显式交回原生海报墙落原列海报
            // （Compose 焦点搜索进不了原生 RecyclerView，必须回调交接）。
            // 筛选行展开时下键先去筛选行（同为 Compose，几何搜索可达）。
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.DirectionUp -> {
                        focusManager.moveFocus(FocusDirection.Up)
                        true
                    }
                    Key.DirectionDown -> {
                        if (showFilters && hasFilters) {
                            focusManager.moveFocus(FocusDirection.Down)
                        } else if (!onExitDown()) {
                            focusManager.moveFocus(FocusDirection.Down)
                        }
                        true
                    }
                    else -> false
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tvSourceName != null) {
            TvSourceCluster(
                sourceName = tvSourceName,
                logoUrl = tvLogoUrl,
                onLogoClick = onTvLogoClick,
                onLogoLongClick = onTvLogoLongClick,
                onTitleClick = onTvTitleClick,
            )
            Spacer(Modifier.width(10.dp))
        }
        // 从文件夹进来的，前面给一个返回上一层的箭头
        if (canGoBack) {
            BarIcon(
                icon = Icons.AutoMirrored.Rounded.ArrowBackIos,
                contentDescription = "返回上一级",
                tint = if (hasWallpaper) wallpaper.iconColor(isPrimary = false) else scheme.onSurfaceVariant,
                onClick = onBack,
                size = 18.dp,
            )
            Spacer(Modifier.width(4.dp))
        }
        Row(
            Modifier
                .weight(1f)
                .height(rowHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                state = listState,
                modifier = Modifier.weight(1f).height(rowHeight),
                contentPadding = PaddingValues(start = 6.dp, end = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(LocalThemeConfig.current.homeCategorySpacingDp.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 站源分类 id 可能重复（node 源多分类同名），key 附索引防崩溃
                itemsIndexed(classes, key = { index, item -> "${item.id}#$index" }) { index, item ->
                    CategoryChip(
                        name = item.name,
                        selected = item.id == selectedTypeId,
                        orangeSelected = orangeSelected,
                        restoreKey = "home-cat:${item.id}#$index",
                        focusRequester = if (item.id == selectedTypeId) selectedFocusRequester else null,
                        chipFocusRequester = chipRequesters.getOrNull(index),
                        onMove = { delta -> moveChip(index, delta) },
                        onClick = { onSelect(item.id) },
                        onLongClick = { if (item.id == selectedTypeId) onRefreshCategory() else onSelect(item.id) },
                        onFocused = {
                            // 焦点落到半截出屏的 chip 时滚动对齐到完整可见（已完整可见不动，避免抖动）
                            val info = listState.layoutInfo
                            val visible = info.visibleItemsInfo.firstOrNull { it.index == index }
                            val viewport = info.viewportEndOffset - info.viewportStartOffset
                            val margin = with(density) { 28.dp.roundToPx() }
                            if (visible == null || visible.offset < info.viewportStartOffset + margin ||
                                visible.offset + visible.size > info.viewportStartOffset + viewport - margin
                            ) {
                                scope.launch { centerLazyItem(listState, index, animate = true) }
                            }
                        },
                    )
                }
            }
            Row(
                Modifier
                    .height(rowHeight)
                    .padding(start = 2.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // TV 推送入口（悬浮推送开着时与手机顶栏一致不重复给）
                val floatingPush by HomePushPreferences.floating.collectAsStateWithLifecycle()
                if (onTvPush != null && !floatingPush) {
                    BarIcon(
                        icon = ModernIcons.Push,
                        contentDescription = "推送",
                        tint = if (hasWallpaper) wallpaper.iconColor(isPrimary = false) else scheme.onSurfaceVariant,
                        onClick = onTvPush,
                    )
                }
                if (hasFilters) {
                    BarIcon(
                        icon = if (showFilters) Icons.Rounded.FilterAlt else Icons.Rounded.FilterAltOff,
                        contentDescription = if (showFilters) "隐藏筛选" else "显示筛选",
                        tint = if (hasWallpaper) {
                            if (showFilters) wallpaper.iconColor() else wallpaper.iconColor(isPrimary = false)
                        } else if (showFilters) scheme.primary else scheme.onSurfaceVariant,
                        onClick = onToggleFilters,
                    )
                }
                BarIcon(
                    icon = styleIcon(displayStyle),
                    contentDescription = displayStyle.label,
                    tint = if (hasWallpaper) wallpaper.iconColor(isPrimary = false) else scheme.onSurfaceVariant,
                    onClick = onCycleStyle,
                )
                if (classes.size > 5) {
                    BarIcon(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "全部分类",
                        tint = if (hasWallpaper) wallpaper.iconColor(isPrimary = false) else scheme.onSurfaceVariant,
                        onClick = onOpenPicker,
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun CategoryChip(
    name: String,
    selected: Boolean,
    orangeSelected: Boolean = false,
    restoreKey: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onFocused: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    chipFocusRequester: FocusRequester? = null,
    onMove: (Int) -> Boolean = { false },
) {
    val scheme = MaterialTheme.colorScheme
    val tvUi = isTvUi()
    var chipFocused by remember { mutableStateOf(false) }
    // 壁纸模式：分类 chip 使用半透明玻璃样式
    val wallpaper by WallpaperStore.state.collectAsStateWithLifecycle()
    val hasWallpaper = wallpaper.isActive
    val shape = RoundedCornerShape(20.dp)
    val isLight = scheme.onSurface.luminance() < 0.5f // 玻璃色板 surface 半透明白，靠文字色判明暗
    val useLightText = wallpaper.useLightText
    // 壁纸下选中 chip 反色（浅字模式=白玻璃黑字，深字模式=黑玻璃白字），未选中随文字模式
    val jellyBg = when {
        hasWallpaper && selected ->
            if (useLightText) Color.White.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.35f)
        hasWallpaper ->
            if (useLightText) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.12f)
        selected -> scheme.primary.copy(alpha = 0.38f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    val jellyBorder = when {
        hasWallpaper && selected ->
            if (useLightText) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.45f)
        hasWallpaper ->
            if (useLightText) Color.White.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.35f)
        selected -> scheme.primary.copy(alpha = 0.75f)
        else -> Color.White.copy(alpha = 0.35f)
    }
    val topLight = Color.White.copy(alpha = if (selected) 0.28f else 0.22f)
    // 焦点单层：聚焦实心白深字；选中未聚焦淡底无粗边（精选不再双层粗圈）
    val effBg = when {
        chipFocused -> Color.White
        selected && orangeSelected -> Color(0xFFFF7A1A)
        selected -> Color.White.copy(alpha=0.18f)
        else -> jellyBg
    }
    val effBorder = if (chipFocused) Color.Transparent else Color.White.copy(alpha=0.14f)
    val effText = if (chipFocused) Color(0xFF141433) else Color.White
    val textColor = when {
        hasWallpaper && selected -> if (useLightText) Color.Black.copy(alpha = 0.87f) else Color.White
        hasWallpaper -> wallpaper.textColor()
        selected -> scheme.onPrimaryContainer
        else -> scheme.onSurface
    }
    // 壁纸白字加轻阴影：浅色区域也清晰；仅白字时加
    val whiteTextShadow = hasWallpaper && (useLightText != selected)
    Box(
        Modifier
            .widthIn(max = 220.dp)
            .heightIn(min = if (tvUi) 40.dp else 32.dp)
            .onFocusChanged {
                chipFocused = it.hasFocus
                if (it.isFocused) {
                    // 焦点已回分类行：之后切分类新海报墙不许抢焦（进文件夹才落卡）
                    FluentGridMemory.gridOwnsFocus = false
                    onFocused()
                }
            }
            // 选中 chip 同时挂外部 requester（海报墙上键落点）与焦点恢复：
            // 旧版选中 chip 没有恢复登记，从详情返回落点被改成海报而不是原分类。
            // 两个 requester 挂同一节点都有效；再登记焦点记忆供弹窗关闭恢复。
            .tvFocusMemoryRegister()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (chipFocusRequester != null) Modifier.focusRequester(chipFocusRequester) else Modifier)
            .onPreviewKeyEvent { event ->
                if (!tvUi || event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.DirectionLeft -> onMove(-1)
                    Key.DirectionRight -> onMove(1)
                    else -> false
                }
            }
            .tvFocusRestore(restoreKey)
            .clip(shape)
            .background(effBg)
            .border(width = 0.8.dp, color = effBorder, shape = shape)
            .tvConfirmLongPress(enabled = tvUi, onClick = onClick, onLongClick = onLongClick)
            .combinedClickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = if (tvUi) 16.dp else 12.dp, vertical = if (tvUi) 8.dp else 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            fontSize = if (tvUi) 17.sp else 15.sp,
            // 裁掉 CJK 字体上下边距，使文字视觉大小与右侧 20dp 图标协调
            style = androidx.compose.ui.text.TextStyle(
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                shadow = if (whiteTextShadow) {
                    androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.26f),
                        blurRadius = 1.5f,
                        offset = Offset(0f, 0.5f),
                    )
                } else null,
            ),
            fontWeight = if (selected || chipFocused) FontWeight.Bold else FontWeight.Normal,
            color = effText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** TV 分类行左侧：接口 logo（点开接口、长按刷新）+ 站源名（点开换站源），原手机顶栏的入口 */
@Composable
private fun TvSourceCluster(
    sourceName: String,
    logoUrl: String,
    onLogoClick: () -> Unit,
    onLogoLongClick: () -> Unit,
    onTitleClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val tvUi = isTvUi()
    val shape = RoundedCornerShape(10.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(38.dp)
                .tvFocusRestore("home-tv-logo")
                .tvFocusHighlight(shape)
                .clip(shape)
                .then(if (logoUrl.isNotBlank()) Modifier else Modifier.background(scheme.primaryContainer))
                .tvConfirmLongPress(
                    enabled = tvUi,
                    onClick = onLogoClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLogoLongClick()
                    },
                )
                .combinedClickable(
                    onClick = onLogoClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLogoLongClick()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (logoUrl.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = rememberPicModel(logoUrl, sizePx = 120),
                    contentDescription = "接口配置",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    loading = { },
                    error = {
                        Icon(Icons.Rounded.LiveTv, contentDescription = "接口配置", tint = scheme.primary, modifier = Modifier.size(22.dp))
                    },
                )
            } else {
                Icon(Icons.Rounded.LiveTv, contentDescription = "接口配置", tint = scheme.primary, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .widthIn(max = 200.dp)
                .tvFocusRestore("home-tv-source")
                .tvFocusHighlight(shape)
                .clip(shape)
                .background(scheme.surfaceVariant)
                .clickable(onClick = onTitleClick)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = sourceName.ifBlank { "T4" },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun styleIcon(style: ListDisplayStyle): ImageVector = when (style) {
    ListDisplayStyle.Grid -> Icons.Rounded.GridView
    ListDisplayStyle.LargeGrid -> Icons.Rounded.ViewModule
    ListDisplayStyle.Banner -> Icons.Rounded.Slideshow
    ListDisplayStyle.List -> Icons.AutoMirrored.Rounded.ViewList
    ListDisplayStyle.List2 -> Icons.Rounded.ViewAgenda
    ListDisplayStyle.TextList -> Icons.AutoMirrored.Rounded.FormatListBulleted
    ListDisplayStyle.Card -> Icons.Rounded.CropLandscape
}

/** 把 index 项滚到视口中央 */
internal suspend fun centerLazyItem(listState: androidx.compose.foundation.lazy.LazyListState, index: Int, animate: Boolean) {
    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    val viewport = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
    if (info != null && viewport > 0) {
        val delta = (info.offset + info.size / 2f) - viewport / 2f
        if (kotlin.math.abs(delta) < 1f) return
        if (animate) listState.animateScrollBy(delta) else listState.scrollBy(delta)
    } else {
        if (animate) listState.animateScrollToItem(index) else listState.scrollToItem(index)
    }
}
