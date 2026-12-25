package com.github.tvbox.osc.mobile.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.IconButton
import com.github.tvbox.osc.mobile.data.live.FAVORITES_GROUP
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.tvbox.osc.mobile.data.live.LiveEpgDay
import com.github.tvbox.osc.mobile.data.live.LiveEpgDays
import com.github.tvbox.osc.mobile.data.live.LiveEpgProgram
import com.github.tvbox.osc.mobile.data.live.LiveChannel
import com.github.tvbox.osc.mobile.data.live.LiveUiState
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.wallpaper.WallpaperStore
import com.github.tvbox.osc.mobile.ui.wallpaper.isActive
import com.github.tvbox.osc.mobile.ui.wallpaper.useLightText
import java.util.Date
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 列表配色：竖屏走 App 主题，全屏抽屉走暗色。@Immutable 让行组件能按参数跳过重组 */
@androidx.compose.runtime.Immutable
data class LivePalette(
    val surface: Color,
    val rail: Color,
    val card: Color,
    val selected: Color,
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val textSub: Color,
    val textHint: Color,
    val line: Color,
)

@Composable
fun themePalette(): LivePalette {
    val s = MaterialTheme.colorScheme
    val wallpaper by WallpaperStore.state.collectAsStateWithLifecycle()
    val wallpaperActive = wallpaper.isActive
    // 流畅版实心色板：原白8%~18%半透明叠层改 Material 实心容器色，滚动/焦点移动不再逐行 alpha 混合；
    // 壁纸模式保留透明（壁纸功能路径不动）
    val railTint = when {
        !wallpaperActive -> s.surfaceContainerHigh
        else -> Color.Transparent
    }
    val selectionTint = when {
        !wallpaperActive -> s.surfaceContainerHighest
        wallpaper.useLightText -> Color.White.copy(alpha = 0.16f)
        else -> Color.Black.copy(alpha = 0.12f)
    }
    // 同一实例复用：原每次重组新建色板，行组件参数永远「变了」、整列无法跳过重组
    return remember(s, wallpaperActive, wallpaper.useLightText) {
        LivePalette(
            surface = if (wallpaperActive) Color.Transparent else s.surfaceContainerHighest,
            rail = railTint,
            card = if (wallpaperActive) Color.White.copy(alpha = 0.11f) else s.surfaceContainerHigh,
            selected = selectionTint,
            accent = s.primary,
            onAccent = s.onPrimary,
            text = s.onSurface,
            textSub = s.onSurfaceVariant,
            textHint = s.outline,
            line = s.outlineVariant,
        )
    }
}

/** 全屏抽屉配色；关闭主题里的「保留模块品牌色」后蓝色强调换成主题强调色 */
val DarkPalette: LivePalette
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = LiveDarkBase.let { base ->
        if (com.github.tvbox.osc.mobile.ui.theme.LocalThemeConfig.current.brandColors) base
        else {
            val tones = com.github.tvbox.osc.mobile.ui.theme.LocalAccentTones.current
            base.copy(accent = tones.dark, onAccent = tones.onDark)
        }
    }

private val LiveDarkBase = LivePalette(
    surface = Color(0xFF26313E),
    rail = Color(0xFF11171F),
    card = Color(0xFF1A222C),
    selected = Color(0xFF26313E),
    accent = LiveDark.Accent,
    onAccent = Color(0xFF0B1220),
    text = LiveDark.Text,
    textSub = LiveDark.TextSub,
    textHint = LiveDark.TextHint,
    line = LiveDark.Line,
)

// ---------------------------------------------------------------- 分组 + 频道

/**
 * 分组侧栏 + 频道列表（竖屏主页面与全屏抽屉共用）。
 * 浏览分组与播放分组分离：点分组只换列表，点频道才换台。
 */
@Composable
fun ChannelBrowser(
    state: LiveUiState,
    palette: LivePalette,
    onBrowseGroup: (Int) -> Unit,
    onSelectChannel: (Int, Int) -> Unit,
    onToggleFavorite: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    railWidth: Dp = 92.dp,
    bottomPadding: Dp = 12.dp,
    dense: Boolean = false,
    /** TV 三栏骨架：显式左右换栏焦点链；手机/全屏抽屉传 false 保持原样 */
    tvFocus: Boolean = false,
    /** 频道栏右键去处，TV 三栏时由 LiveScreen 传入；镜像布局频道在最右，传 null 停住 */
    rightFocus: FocusRequester? = null,
    /** 分组栏左键去处（左栏预览/节目单），镜像布局时传入 */
    leftFocus: FocusRequester? = null,
    /** 频道栏落点（正在播/首行）：进页与全屏返回时 LiveScreen 用它恢复焦点 */
    channelFocus: FocusRequester? = null,
    /** 落点行焦点变化回报：LiveScreen 靠它确认焦点真落上、被导航抢走后补回 */
    onChannelFocusChanged: ((Boolean) -> Unit)? = null,
) {
    // 分组栏每行一个请求器（0=我的收藏，其后各分组），频道栏左键回当前浏览分组行
    val groupRequesters = remember(state.groups.size) { List(state.groups.size + 1) { FocusRequester() } }
    val ownChannelTarget = remember { FocusRequester() }
    val channelTarget = channelFocus ?: ownChannelTarget
    val browseRow = if (state.browseGroup == FAVORITES_GROUP) 0 else state.browseGroup + 1
    // 加密分组时频道栏是 LockedHint、channelTarget 没挂节点：分组右键必须改指向解锁钮，
    // 否则右键落空、解锁钮永远够不着
    val unlockFocus = remember { FocusRequester() }
    Row(modifier) {
        GroupRail(
            state, palette, onBrowseGroup,
            Modifier.width(railWidth).fillMaxHeight(), bottomPadding,
            tvFocus = tvFocus,
            requesters = groupRequesters,
            rightFocus = if (state.browseLocked) unlockFocus else channelTarget,
            leftFocus = leftFocus,
        )
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (state.browseLocked) {
                LockedHint(palette, unlockFocus, groupRequesters.getOrNull(browseRow)) { onBrowseGroup(state.browseGroup) }
            } else {
                ChannelList(
                    state, palette, onSelectChannel, onToggleFavorite, bottomPadding, dense,
                    tvFocus = tvFocus,
                    leftFocus = groupRequesters.getOrNull(browseRow),
                    rightFocus = rightFocus,
                    targetFocus = channelTarget,
                    onTargetFocusChanged = onChannelFocusChanged,
                )
            }
        }
    }
}

/**
 * 长列表滚动规则（Koh 定版）：焦点停中间为标准，往下翻列表跟着滚（焦点不动、内容动），
 * 翻到底（或顶）列表滚不动了焦点才接着往下（上）走。scrollToItem 把落点行对到视口
 * 中间，靠近首尾时滚动量被列表自动钳制，焦点自然在视口内移动，不用另写分支。
 * 首次进列表（last=-1）不滚，避免退全屏/开面板落焦时列表先跳一下；
 * 之后列表内每次焦点移动都居中。瞬时滚动无动画，弱盒子不掉帧。
 */
@Composable
private fun rememberCenterScroller(listState: LazyListState, enabled: Boolean): (Int) -> Unit {
    val scope = rememberCoroutineScope()
    val lastFocused = remember(listState) { intArrayOf(-1) }
    val scrollJob = remember(listState) { arrayOfNulls<Job>(1) }
    return remember(listState, enabled, scope) {
        { row: Int ->
            if (enabled && lastFocused[0] != -1 && lastFocused[0] != row) {
                val info = listState.layoutInfo
                val viewport = info.viewportEndOffset - info.viewportStartOffset
                if (viewport > 0) {
                    val itemSize = info.visibleItemsInfo.firstOrNull { it.index == row }?.size ?: 0
                    val offset = -(viewport / 2 - itemSize / 2)
                    // 长按连发时只认最后一次，免得排队滚动把列表拽回旧行
                    scrollJob[0]?.cancel()
                    scrollJob[0] = scope.launch { listState.scrollToItem(row, offset) }
                }
            }
            lastFocused[0] = row
        }
    }
}

@Composable
private fun GroupRail(
    state: LiveUiState,
    palette: LivePalette,
    onBrowseGroup: (Int) -> Unit,
    modifier: Modifier,
    bottomPadding: Dp,
    tvFocus: Boolean = false,
    requesters: List<FocusRequester> = emptyList(),
    rightFocus: FocusRequester? = null,
    leftFocus: FocusRequester? = null,
) {
    val listState = rememberLazyListState()
    com.github.tvbox.osc.mobile.ui.adaptive.NavigationScrollToTop(listState)
    val centerRow = rememberCenterScroller(listState, tvFocus)
    // 稳定回调：行组件参数不变时可跳过重组（父级每次重组新建 lambda 会让整列失效）
    val latestBrowse by rememberUpdatedState(onBrowseGroup)
    val stableBrowse = remember { { index: Int -> latestBrowse(index) } }
    // 浏览分组被对齐到播放分组（全屏返回/面板打开）时把该组滚进可见区；
    // 焦点在分组栏内逐行移动时该行本就可见，不滚、不和焦点抢滚动
    LaunchedEffect(state.groups, state.browseGroup) {
        val row = if (state.browseGroup == FAVORITES_GROUP) 0 else state.browseGroup + 1
        val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == row }
        if (!visible && row > 2) listState.scrollToItem((row - 2).coerceAtLeast(0))
    }
    LazyColumn(
        modifier.clip(RoundedCornerShape(18.dp)).background(palette.rail).border(1.dp, palette.line, RoundedCornerShape(18.dp)),
        state = listState,
        contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
    ) {
        item(key = "favorite-channels") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (tvFocus) 46.dp else 46.dp)
                    .then(
                        if (tvFocus) {
                            Modifier
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .then(requesters.getOrNull(0)?.let { Modifier.focusRequester(it) } ?: Modifier)
                                .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                                .focusProperties {
                                    left = leftFocus ?: requesters.getOrNull(0) ?: FocusRequester.Default
                                    if (rightFocus != null) right = rightFocus
                                }
                                .onFocusChanged {
                                    if (it.isFocused) centerRow(0)
                                    if (it.hasFocus && state.browseGroup != FAVORITES_GROUP) {
                                        onBrowseGroup(FAVORITES_GROUP)
                                    }
                                }
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onBrowseGroup(FAVORITES_GROUP) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "我的收藏",
                    color = if (state.browseGroup == FAVORITES_GROUP) palette.text else palette.textSub,
                    fontSize = if (tvFocus) 15.sp else 13.sp,
                    fontWeight = if (state.browseGroup == FAVORITES_GROUP) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
        itemsIndexed(state.groups, key = { i, g -> "$i:${g.name}" }) { index, group ->
            GroupRow(
                name = group.name,
                index = index,
                selected = index == state.browseGroup,
                playing = index == state.playGroup,
                locked = state.isLocked(index),
                palette = palette,
                tvFocus = tvFocus,
                requester = requesters.getOrNull(index + 1),
                rightFocus = rightFocus,
                leftFocus = leftFocus,
                onBrowse = stableBrowse,
                onFocused = centerRow,
            )
        }
    }
}

/** 分组行：参数全为稳定值，浏览分组变化时只有新旧选中两行重组，其余跳过 */
@Composable
private fun GroupRow(
    name: String,
    index: Int,
    selected: Boolean,
    playing: Boolean,
    locked: Boolean,
    palette: LivePalette,
    tvFocus: Boolean,
    requester: FocusRequester?,
    rightFocus: FocusRequester?,
    leftFocus: FocusRequester? = null,
    onBrowse: (Int) -> Unit,
    onFocused: ((Int) -> Unit)? = null,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (tvFocus) 46.dp else 46.dp)
            .then(if (tvFocus) Modifier.padding(horizontal = 6.dp, vertical = 2.dp) else Modifier)
            // 直接换色不做颜色动画：原 animateColorAsState 每次切分组逐帧重绘整行
            .background(
                if (selected) palette.surface.takeIf { it.alpha > 0f } ?: palette.selected else Color.Transparent,
                if (tvFocus) RoundedCornerShape(12.dp) else RoundedCornerShape(0.dp),
            )
            .then(
                if (tvFocus) {
                    Modifier
                        .then(requester?.let { Modifier.focusRequester(it) } ?: Modifier)
                        .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        .focusProperties {
                            left = leftFocus ?: requester ?: FocusRequester.Default
                            if (rightFocus != null) right = rightFocus
                        }
                        .onFocusChanged {
                            if (it.isFocused) onFocused?.invoke(index + 1)
                            // 焦点落到分组即换频道列表；加密分组只在确认时弹密码，不在路过时弹
                            if (it.hasFocus && !selected && !locked) {
                                onBrowse(index)
                            }
                        }
                } else {
                    Modifier
                },
            )
            .clickable { onBrowse(index) },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(palette.accent),
            )
        }
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name,
                color = if (selected) palette.text else palette.textSub,
                fontSize = if (tvFocus) 15.sp else 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (locked) {
                Spacer(Modifier.width(2.dp))
                Icon(Icons.Rounded.Lock, null, tint = palette.textHint, modifier = Modifier.size(11.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelList(
    state: LiveUiState,
    palette: LivePalette,
    onSelectChannel: (Int, Int) -> Unit,
    onToggleFavorite: (Int, Int) -> Unit,
    bottomPadding: Dp,
    dense: Boolean,
    tvFocus: Boolean = false,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    targetFocus: FocusRequester? = null,
    onTargetFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val browsingFavorites = state.browseGroup == FAVORITES_GROUP
    val favorites = remember(browsingFavorites, state.groups, state.unlocked, state.favoriteKeys) {
        if (browsingFavorites) state.favoriteChannels() else emptyList()
    }
    val channelCount = if (browsingFavorites) favorites.size else state.browsing?.channels?.size ?: 0
    if (channelCount == 0) {
        // 空分组不吃焦点（原整块空区一个巨大白框）；焦点停在分组行，右键无频道可进
        Box(
            Modifier.fillMaxSize().padding(10.dp).focusProperties { canFocus = false },
            contentAlignment = Alignment.Center,
        ) {
            Text(if (browsingFavorites) "暂无收藏频道" else "当前分组暂无频道", color = palette.textSub, fontSize = 13.sp)
        }
        return
    }
    val listState = rememberLazyListState()
    com.github.tvbox.osc.mobile.ui.adaptive.NavigationScrollToTop(listState)
    val centerRow = rememberCenterScroller(listState, tvFocus)
    val playingHere = state.browseGroup == state.playGroup
    val targetRow = when {
        browsingFavorites -> favorites.indexOfFirst { it.first == state.playGroup && it.second == state.playChannel }
            .takeIf { it >= 0 } ?: 0
        playingHere -> state.playChannel.coerceIn(0, (channelCount - 1).coerceAtLeast(0))
        else -> 0
    }
    // 落点行必须真组合出来焦点才落得上：全屏上下切台时主列表常驻隐藏，
    // 目标行滚出可见区就不再组合，退全屏请求焦点必然落空。目标不在可见区才滚，
    // 用户在列表里手动移动焦点时目标行可见，不抢滚动。
    LaunchedEffect(state.browseGroup, state.groups, targetRow) {
        val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetRow }
        if (!visible) listState.scrollToItem((targetRow - 2).coerceAtLeast(0))
    }
    val latestSelect by rememberUpdatedState(onSelectChannel)
    val stableSelect = remember { { g: Int, c: Int -> latestSelect(g, c) } }
    val latestFavorite by rememberUpdatedState(onToggleFavorite)
    val stableFavorite = remember { { g: Int, c: Int -> latestFavorite(g, c) } }
    val currentTitle = remember(state.programs) { state.currentProgram()?.title.orEmpty() }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(channelCount, key = { i ->
            if (browsingFavorites) "fav:$i:${favorites.getOrNull(i)?.first}:${favorites.getOrNull(i)?.second}" else "${state.browseGroup}:$i"
        }) { row ->
            val group = if (browsingFavorites) favorites.getOrNull(row)?.first ?: return@items else state.browseGroup
            val index = if (browsingFavorites) favorites.getOrNull(row)?.second ?: return@items else row
            val channel = state.groups.getOrNull(group)?.channels?.getOrNull(index) ?: return@items
            val current = group == state.playGroup && index == state.playChannel
            ChannelRow(
                channel = channel,
                group = group,
                index = index,
                logoUrl = if (current) state.logo.ifBlank { channel.logo } else channel.logo,
                current = current,
                favorite = state.favoriteKey(group, index) in state.favoriteKeys,
                subTitle = if (current) currentTitle else "",
                darkLogo = state.darkLogo,
                palette = palette,
                dense = dense,
                tvFocus = tvFocus,
                listRow = row,
                onRowFocused = centerRow,
                targetFocus = if (row == targetRow) targetFocus else null,
                onTargetFocusChanged = if (row == targetRow) onTargetFocusChanged else null,
                leftFocus = leftFocus,
                rightFocus = rightFocus,
                onSelect = stableSelect,
                onToggleFavorite = stableFavorite,
            )
        }
    }
}

/**
 * 频道行：固定行高 + 稳定参数。状态变化（EPG 到达/收藏/换台）时只有相关行重组，
 * 不再整列失效；固定高也免了当前行副标题出现时整列跳动与逐行测量。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    channel: LiveChannel,
    group: Int,
    index: Int,
    logoUrl: String,
    current: Boolean,
    favorite: Boolean,
    subTitle: String,
    darkLogo: Boolean,
    palette: LivePalette,
    dense: Boolean,
    tvFocus: Boolean,
    listRow: Int = 0,
    onRowFocused: ((Int) -> Unit)? = null,
    targetFocus: FocusRequester?,
    onTargetFocusChanged: ((Boolean) -> Unit)? = null,
    leftFocus: FocusRequester?,
    rightFocus: FocusRequester?,
    onSelect: (Int, Int) -> Unit,
    onToggleFavorite: (Int, Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (dense) 40.dp else if (tvFocus) 50.dp else 52.dp)
            .clip(RoundedCornerShape(12.dp))
            // 直接换色不做颜色动画（原 animateColorAsState 逐帧重绘）
            .background(if (current) palette.selected else Color.Transparent)
            .then(
                if (tvFocus) {
                    Modifier
                        .then(
                            if (targetFocus != null) {
                                Modifier.focusRequester(targetFocus)
                            } else {
                                Modifier
                            },
                        )
                        .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) onRowFocused?.invoke(listRow)
                            onTargetFocusChanged?.invoke(focusState.isFocused)
                        }
                        .focusProperties {
                            if (leftFocus != null) left = leftFocus
                            if (rightFocus != null) right = rightFocus
                        }
                        .onPreviewKeyEvent { e ->
                            if (e.type == KeyEventType.KeyDown && e.key == Key.Menu) {
                                onToggleFavorite(group, index); true
                            } else false
                        }
                        // TV 无爱心按钮抢焦点：长按/菜单键频道行收藏/取消
                        .combinedClickable(
                            onClick = { onSelect(group, index) },
                            onLongClick = { onToggleFavorite(group, index) },
                        )
                } else {
                    Modifier.clickable { onSelect(group, index) }
                },
            )
            .padding(horizontal = 8.dp, vertical = if (dense) 5.dp else if (tvFocus) 7.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(
            url = logoUrl,
            name = channel.name,
            height = if (dense) 28.dp else 32.dp,
            dark = darkLogo,
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (channel.numberLabel.isNotEmpty()) {
                    Text(
                        channel.numberLabel,
                        color = if (current) palette.accent else palette.textHint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    channel.name,
                    color = if (current) palette.accent else palette.text,
                    fontSize = if (tvFocus) 15.5.sp else 13.5.sp,
                    letterSpacing = (-0.2).sp,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (channel.urls.size > 1) {
                    Spacer(Modifier.width(4.dp))
                    TinyTag("${channel.urls.size}线", palette.textHint)
                }
                if (channel.catchup != null) {
                    Spacer(Modifier.width(4.dp))
                    TinyTag("回看", palette.accent)
                }
            }
            if (subTitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subTitle,
                    color = palette.textSub,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (current) {
            Spacer(Modifier.width(6.dp))
            PlayingBars(palette.accent)
        }
        if (tvFocus) {
            if (favorite) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.Favorite, "已收藏", tint = palette.accent, modifier = Modifier.size(18.dp))
            }
        } else {
            IconButton(onClick = { onToggleFavorite(group, index) }, modifier = Modifier.size(36.dp)) {
                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favorite) "取消收藏${channel.name}" else "收藏${channel.name}",
                    tint = if (favorite) palette.accent else palette.textHint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun LockedHint(palette: LivePalette, unlockFocus: FocusRequester, leftFocus: FocusRequester?, onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Lock, null, tint = palette.textHint, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(10.dp))
        Text("该分组已加密", color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("输入密码后查看频道", color = palette.textHint, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Text(
            "输入密码",
            color = palette.onAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .focusRequester(unlockFocus)
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft && leftFocus != null) {
                        runCatching { leftFocus.requestFocus() }; true
                    } else false
                }
                .tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.accent)
                .clickable(onClick = onUnlock)
                .padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

// ---------------------------------------------------------------- 线路

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LineList(
    state: LiveUiState,
    palette: LivePalette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** 全屏抽屉里遥控选线路：白焦点 + 打开时落当前线路行 */
    tvFocus: Boolean = false,
    targetFocus: FocusRequester? = null,
) {
    val channel = state.channel
    if (channel == null || channel.urls.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("当前频道暂无可切换线路", color = palette.textHint, fontSize = 13.sp)
        }
        return
    }
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(channel.urls, key = { index, url -> "$index:$url" }) { index, url ->
            val current = index == state.playLine
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (current) palette.selected else palette.card)
                    .then(if (current) Modifier.border(1.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)) else Modifier)
                    .then(
                        if (tvFocus) {
                            Modifier
                                .then(if (current && targetFocus != null) Modifier.focusRequester(targetFocus) else Modifier)
                                .tvFocusHighlight(RoundedCornerShape(14.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (current) palette.accent else palette.line),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${index + 1}",
                        color = if (current) palette.onAccent else palette.textSub,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.lineNames.getOrNull(index).orEmpty().ifBlank { "线路 ${index + 1}" },
                        color = if (current) palette.accent else palette.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(lineHost(url), color = palette.textHint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (current) Icon(Icons.Rounded.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun lineHost(url: String): String {
    val scheme = url.substringBefore("://", "")
    val host = url.substringAfter("://").substringBefore('/').substringBefore('?')
    val ext = url.substringBefore('?').substringAfterLast('.', "").takeIf { it.length in 2..5 }?.uppercase()
    return listOfNotNull(scheme.uppercase().takeIf { it.isNotEmpty() }, host.takeIf { it.isNotEmpty() }, ext).joinToString(" · ")
}

// ---------------------------------------------------------------- 节目单

/**
 * 时间轴节目单：顶部按天切换（今天 / 昨天 / 具体日期），
 * 左侧状态色条 + 时间列 + 标题，当前节目带进度；
 * 支持回看时已结束节目可点。
 */
@Composable
fun ProgramList(
    programs: List<LiveEpgProgram>,
    epgLoading: Boolean,
    epgDay: String,
    replay: LiveEpgProgram?,
    supportsCatchup: Boolean,
    palette: LivePalette,
    onReplay: (LiveEpgProgram) -> Unit,
    onResumeLive: () -> Unit,
    onSelectDay: (String) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 8.dp,
    /** TV 三栏左栏：节目行可聚焦、右键回频道、左键全屏；手机/抽屉传 false 保持原样 */
    tvFocus: Boolean = false,
    /** 节目单落点（直播中/回看中那行） */
    firstFocus: FocusRequester? = null,
    /** 落点行焦点变化回报：退全屏守卫靠它确认焦点真落回节目行 */
    onFirstFocusChanged: ((Boolean) -> Unit)? = null,
    leftFocus: FocusRequester? = null,
    /** 节目行右键去处（右栏频道），镜像布局时传入 */
    rightFocus: FocusRequester? = null,
    /** TV 三栏：节目单左键去预览窗口并全屏放大 */
    onLeftExit: (() -> Unit)? = null,
) {
    if (programs.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
            // 静态文案不用转圈：Material 不定进度动画 60fps 无限重绘，
            // 与小窗视频抢合成，EPG 加载期间导航肉眼掉帧（流畅优先）
            Text(
                if (epgLoading) "节目单加载中…" else "当前线路暂无可展示的节目单",
                color = palette.textHint, fontSize = 13.sp,
            )
        }
        return
    }
    val today = remember(programs) { Date() }
    val days = remember(programs) { LiveEpgDays.groups(programs) }
    // 没选过、或选中的那天这个频道没节目，就先看最新的一天
    val selected = epgDay.takeIf { key -> days.any { it.key == key } }
        ?: days.firstOrNull()?.key
        ?: LiveEpgDays.key(today)

    val latestReplay by rememberUpdatedState(onReplay)
    val stableReplay = remember { { program: LiveEpgProgram -> latestReplay(program) } }
    val latestResume by rememberUpdatedState(onResumeLive)
    val stableResume = remember { { latestResume() } }
    val latestSelectDay by rememberUpdatedState(onSelectDay)
    val stableSelectDay = remember { { day: String -> latestSelectDay(day) } }
    Column(modifier.fillMaxSize()) {
        DayBar(days, selected, today, palette, onSelect = stableSelectDay, tvFocus = tvFocus, leftFocus = leftFocus, rightFocus = rightFocus, onLeftExit = onLeftExit)
        ProgramTimeline(
            day = days.first { it.key == selected },
            today = today,
            replay = replay,
            supportsCatchup = supportsCatchup,
            palette = palette,
            onReplay = stableReplay,
            onResumeLive = stableResume,
            bottomPadding = bottomPadding,
            tvFocus = tvFocus,
            firstFocus = firstFocus,
            onFirstFocusChanged = onFirstFocusChanged,
            leftFocus = leftFocus,
            rightFocus = rightFocus,
            onLeftExit = onLeftExit,
        )
    }
}

@Composable
private fun DayBar(
    days: List<LiveEpgDay>,
    selected: String,
    today: Date,
    palette: LivePalette,
    onSelect: (String) -> Unit,
    tvFocus: Boolean = false,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onLeftExit: (() -> Unit)? = null,
) {
    LazyRow(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = if (tvFocus) 4.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(days, key = { _, day -> day.key }) { index, day ->
            OptionChip(
                LiveEpgDays.label(day.key, today), day.key == selected, palette,
                modifier = if (tvFocus) {
                    Modifier
                        .tvFocusHighlight(RoundedCornerShape(10.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        .focusProperties {
                            if (index == 0 && leftFocus != null) left = leftFocus
                            if (index == days.lastIndex && rightFocus != null) right = rightFocus
                        }
                        .then(
                            if (index == 0 && onLeftExit != null) Modifier.onPreviewKeyEvent { e ->
                                if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) { onLeftExit(); true } else false
                            } else Modifier,
                        )
                } else {
                    Modifier
                },
            ) { onSelect(day.key) }
        }
    }
}

@Composable
private fun ProgramTimeline(
    day: LiveEpgDay,
    today: Date,
    replay: LiveEpgProgram?,
    supportsCatchup: Boolean,
    palette: LivePalette,
    onReplay: (LiveEpgProgram) -> Unit,
    onResumeLive: () -> Unit,
    bottomPadding: Dp,
    tvFocus: Boolean = false,
    firstFocus: FocusRequester? = null,
    onFirstFocusChanged: ((Boolean) -> Unit)? = null,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onLeftExit: (() -> Unit)? = null,
) {
    val programs = day.programs
    val listState = rememberLazyListState()
    com.github.tvbox.osc.mobile.ui.adaptive.NavigationScrollToTop(listState)
    val target = remember(day.key, programs, replay) {
        when {
            day.key != LiveEpgDays.key(today) -> 0
            replay != null -> programs.indexOfFirst { it == replay }.coerceAtLeast(0)
            else -> programs.indexOfFirst { it.isCurrent(today) }.takeIf { it >= 0 }
                ?: programs.indexOfFirst { it.isUpcoming(today) }.takeIf { it >= 0 }
                ?: programs.lastIndex.coerceAtLeast(0)
        }
    }
    LaunchedEffect(day.key, target) { listState.scrollToItem((target - 2).coerceAtLeast(0)) }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(programs, key = { _, program -> "${program.start.time}:${program.title}" }) { index, program ->
            val current = program.isCurrent(today)
            ProgramRow(
                program = program,
                now = today,
                current = current,
                upcoming = program.isUpcoming(today),
                replaying = replay == program,
                // supportsCatchup 已是起播时算好的回看支持结论；原逐行再调
                // replayReason 重算 supported（含 Pattern.compile 正则），每行每次重组都编译
                canReplay = supportsCatchup && !program.isUpcoming(today),
                hasReplay = replay != null,
                supportsCatchup = supportsCatchup,
                palette = palette,
                onReplay = onReplay,
                onResumeLive = onResumeLive,
                tvFocus = tvFocus,
                focusRequester = if (index == target) firstFocus else null,
                onFocusChanged = if (index == target) onFirstFocusChanged else null,
                leftFocus = leftFocus,
                rightFocus = rightFocus,
                onLeftExit = onLeftExit,
            )
        }
    }
}

@Composable
private fun ProgramRow(
    program: LiveEpgProgram,
    now: Date,
    current: Boolean,
    upcoming: Boolean,
    replaying: Boolean,
    canReplay: Boolean,
    hasReplay: Boolean,
    supportsCatchup: Boolean,
    palette: LivePalette,
    onReplay: (LiveEpgProgram) -> Unit,
    onResumeLive: () -> Unit,
    tvFocus: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onLeftExit: (() -> Unit)? = null,
) {
    val selfFocus = remember { FocusRequester() }
    val barColor = when {
        replaying || current -> palette.accent
        upcoming -> palette.textHint.copy(alpha = 0.5f)
        else -> palette.textHint
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // 实心行底（原白6%~16%半透明逐行混合）
            .background(if (replaying || current) palette.selected else palette.card)
            .then(
                if (tvFocus) {
                    Modifier
                        .focusRequester(focusRequester ?: selfFocus)
                        .onFocusChanged { onFocusChanged?.invoke(it.isFocused) }
                        .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        .focusProperties {
                            // 镜像布局：左栏节目单左键停住、右键回频道；旧布局传 leftFocus 则左键回频道
                            if (rightFocus != null) { left = focusRequester ?: selfFocus; right = rightFocus }
                            else { if (leftFocus != null) left = leftFocus; right = focusRequester ?: selfFocus }
                        }
                        .then(
                            if (onLeftExit != null) Modifier.onPreviewKeyEvent { e ->
                                if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) { onLeftExit(); true } else false
                            } else Modifier,
                        )
                } else {
                    Modifier
                },
            )
            // TV 上每行都可停焦点看节目单；不可回看的行确认无动作，不改变原回看逻辑
            .clickable(enabled = tvFocus || canReplay || (current && hasReplay)) {
                when {
                    canReplay -> onReplay(program)
                    current && hasReplay -> onResumeLive()
                    else -> Unit
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(barColor),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(78.dp)) {
            Text(
                LiveEpgProgram.hourMinute(program.start),
                color = if (current || replaying) palette.accent else if (upcoming) palette.text else palette.textSub,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                when {
                    replaying -> "回看中"
                    current -> "直播中"
                    upcoming -> "即将播出"
                    else -> "已结束"
                },
                color = if (current || replaying) palette.accent else palette.textHint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                program.title,
                color = if (upcoming) palette.text else if (current || replaying) palette.text else palette.textSub,
                fontSize = 14.sp,
                fontWeight = if (current || replaying) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (current) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { program.progress(now) },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = palette.accent,
                    trackColor = palette.line,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }
        if (supportsCatchup) {
            Spacer(Modifier.width(8.dp))
            val label = when {
                replaying -> "回看中"
                current && canReplay -> "从头看"
                canReplay -> "回看"
                upcoming -> "未开播"
                else -> ""
            }
            if (label.isNotEmpty()) {
                Text(
                    label,
                    color = if (canReplay || replaying) palette.accent else palette.textHint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(0.8.dp, (if (canReplay || replaying) palette.accent else palette.textHint).copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- 播放设置

data class LiveSettingsModel(
    val scale: Int,
    val decoder: Int,
    val timeout: Int,
    val speed: Float,
    val showSpeed: Boolean,
    val url: String,
)

private val LiveSpeeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * 播放设置：每项一张卡片，选项用等宽分段控件铺满一行，不再换行堆按钮。
 * 竖屏底部弹层和全屏右侧抽屉共用，配色由 [palette] 决定。
 */
@Composable
fun LiveSettingsContent(
    model: LiveSettingsModel,
    palette: LivePalette,
    onScale: (Int) -> Unit,
    onDecoder: (Int) -> Unit,
    onTimeout: (Int) -> Unit,
    onSpeed: (Float) -> Unit,
    onCopyUrl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingCard("画面比例", LiveScaleLabels[model.scale.coerceIn(0, LiveScaleLabels.lastIndex)], palette) {
            Segmented(LiveScaleLabels, model.scale, palette, onScale)
        }
        SettingCard("解码方式", LiveDecoderLabels[model.decoder.coerceIn(0, LiveDecoderLabels.lastIndex)], palette, hint = "画面卡顿或黑屏时换一个试试") {
            Segmented(LiveDecoderLabels, model.decoder, palette, onDecoder)
        }
        SettingCard("超时换源", LiveTimeoutLabels[model.timeout.coerceIn(0, LiveTimeoutLabels.lastIndex)], palette, hint = "连接超过这个时间自动切下一条线路") {
            Segmented(LiveTimeoutLabels, model.timeout, palette, onTimeout)
        }
        if (model.showSpeed) {
            SettingCard("播放倍速", formatSpeed(model.speed), palette) {
                Segmented(LiveSpeeds.map(::formatSpeed), LiveSpeeds.indexOf(model.speed), palette) { onSpeed(LiveSpeeds[it]) }
            }
        }
        if (model.url.isNotBlank()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .tvFocusHighlight(RoundedCornerShape(16.dp), scaleAmount = 1f, outlineInset = 2.dp)
                    .clickable(onClick = onCopyUrl)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("播放地址", color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(model.url, color = palette.textHint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "复制",
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.accent.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SettingCard(
    title: String,
    value: String,
    palette: LivePalette,
    hint: String = "",
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(value, color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (hint.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(hint, color = palette.textHint, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** 等宽分段选择：选中项是浮起的白块，其余平铺在浅底上（iOS 分段控件风格） */
@Composable
private fun Segmented(labels: List<String>, selected: Int, palette: LivePalette, onSelect: (Int) -> Unit) {
    val dark = palette.surface == Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.card)
            .padding(3.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val bg = when {
                !on -> Color.Transparent
                dark -> palette.accent
                else -> palette.surface
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .tvFocusHighlight(RoundedCornerShape(8.dp), scaleAmount = 1f, outlineInset = 1.dp)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = when {
                        on && dark -> palette.onAccent
                        on -> palette.accent
                        else -> palette.textSub
                    },
                    fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun OptionChip(
    label: String,
    selected: Boolean,
    palette: LivePalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = if (selected) palette.onAccent else palette.text,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.accent else palette.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

internal fun formatSpeed(v: Float): String =
    (if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString().trimEnd('0')) + "x"

private fun Modifier.focusableEmpty(): Modifier = this.focusable()
