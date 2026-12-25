@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.github.tvbox.osc.mobile.ui.home

import androidx.compose.ui.graphics.luminance

import androidx.compose.runtime.collectAsState

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import com.github.tvbox.osc.mobile.ui.wallpaper.wallpaperSurface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.osc.mobile.data.CategoryItem
import com.github.tvbox.osc.mobile.data.HomeUiState
import com.github.tvbox.osc.mobile.data.ListDisplayStyle
import com.github.tvbox.osc.mobile.data.LoadPhase
import com.github.tvbox.osc.mobile.data.VodItem
import com.github.tvbox.osc.mobile.ui.adaptive.bottomNavClearance
import com.github.tvbox.osc.mobile.ui.adaptive.tabContentPadding
import com.github.tvbox.osc.mobile.ui.adaptive.windowLayout
import com.github.tvbox.osc.mobile.ui.component.StateHint
import com.github.tvbox.osc.mobile.ui.component.TvFastFocusScroll
import com.github.tvbox.osc.mobile.ui.component.TvWhitePillButton
import com.github.tvbox.osc.mobile.ui.theme.isModernUi
import com.github.tvbox.osc.mobile.ui.theme.isTvUi
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged

/** 列表滚到离底还有这么多项时开始加载下一页 */
private const val LOAD_MORE_AHEAD = 1

/** 内容区左右边距 */
private val ContentPadding = 16.dp

/** 网格/列表底部的留白，避开底部导航 */
private val ListBottomPadding = 100.dp

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onGoSettings: () -> Unit,
    onOpenApi: () -> Unit,
    onRefreshApi: () -> Unit,
    onOpenFolder: (VodItem) -> Unit,
    onFolderBack: () -> Unit,
    onOpenDetail: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit = {},
    onSelectCategory: (String) -> Unit,
    onSelectFilter: (String, String) -> Unit,
    onToggleFilters: () -> Unit,
    onCycleStyle: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchSite: (String) -> Unit,
    onReorderSites: (List<String>) -> Unit = {},
    onPinSite: (String) -> Unit = {},
    onDeleteSite: (String, () -> Unit) -> Unit = { _, _ -> },
    onSearch: () -> Unit = {},
    onPush: () -> Unit,
    onHistory: () -> Unit = {},
    onFavorite: () -> Unit = {},
    onEnsureSections: () -> Unit = {},
    onSubPageChanged: (Boolean) -> Unit = {},
) {
    // 自定义 .rfwtxt 主题优先：按 DIY 里的规则（接口/站源/分类/横竖屏/设备/深浅色/时段）选出生效主题；
    // 首次加载中也交给主题：喂一份占位数据，画成主题自己版式的骨架（见 RfwSkeleton）；出错、没配接口、主题解析失败仍走原生首页
    // 流畅版 TV 固定原生海报墙、永不渲染 RFW 主题：连 resolve/compile 都不做。
    // 原写法进首页先在主线程同步读 18 套内置主题文件+用户/外置目录+Hawk 规则再编译命中主题，
    // 且每 30s 分钟跳变整页重组一次，全是白干的进页卡顿。
    val tvHome = isTvUi()
    val rfwContext = androidx.compose.ui.platform.LocalContext.current
    val rfwRevision by com.github.tvbox.osc.mobile.ui.home.rfw.RfwThemeStore.revision.collectAsState()
    val rfwLayout = windowLayout()
    val rfwDark = androidx.compose.material3.MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var rfwMinute by remember { mutableStateOf(com.github.tvbox.osc.mobile.ui.home.rfw.RfwContext.nowMinute()) }
    LaunchedEffect(tvHome) {
        if (tvHome) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(30_000)
            rfwMinute = com.github.tvbox.osc.mobile.ui.home.rfw.RfwContext.nowMinute()
        }
    }
    val rfwEnv = if (tvHome) null else com.github.tvbox.osc.mobile.ui.home.rfw.RfwContext(
        apiUrl = com.github.tvbox.osc.mobile.ui.home.rfw.RfwThemeStore.currentApiUrl(),
        siteKey = state.sourceKey,
        categoryName = state.classes.firstOrNull { it.id == state.selectedTypeId }?.name,
        inFolder = state.canGoBack,
        landscape = rfwLayout.landscape,
        tablet = minOf(rfwLayout.widthDp, rfwLayout.heightDp) >= 600,
        dark = rfwDark,
        minuteOfDay = rfwMinute,
    )
    val rfwResolved = remember(rfwRevision, rfwEnv) {
        rfwEnv?.let { env ->
            com.github.tvbox.osc.mobile.ui.home.rfw.RfwThemeStore.resolve(rfwContext, env)?.let { (rule, theme) ->
                com.github.tvbox.osc.mobile.ui.home.rfw.RfwThemeStore.compile(theme)?.let { rule to it }
            }
        }
    }
    if (state.phase == LoadPhase.Ready) {
        androidx.compose.runtime.SideEffect { com.github.tvbox.osc.mobile.ui.home.rfw.RfwThemeStore.latestHomeState = state }
    }
    val rfwCompiled = rfwResolved?.second
    // TV 上跳过 RFW 自定义主题：首页 DIY 主题是手机版式，会盖掉方案C的 TV 首页（顶部导航行+分类行+海报墙）
    if (!isTvUi() && rfwCompiled != null && (state.phase == LoadPhase.Ready || state.phase == LoadPhase.Loading)) {
        val booting = state.phase == LoadPhase.Loading
        val themeState = if (booting) {
            remember(state.sourceKey, state.sourceName, state.apiLogo, state.classes, state.displayStyle, state.sites) {
                com.github.tvbox.osc.mobile.ui.home.rfw.RfwSkeleton.state(state)
            }
        } else state
        var rfwSites by remember { mutableStateOf(false) }
        var rfwCategories by remember { mutableStateOf(false) }
        var rfwFilterKey by remember { mutableStateOf<String?>(null) }
        com.github.tvbox.osc.mobile.ui.home.rfw.RfwHomeContent(
            compiled = rfwCompiled,
            state = themeState,
            callbacks = com.github.tvbox.osc.mobile.ui.home.rfw.RfwHomeCallbacks(
                onOpenApi = onOpenApi,
                onOpenSitePicker = { rfwSites = true },
                // 骨架里的分类、条目、筛选都是占位，点了没有意义；换接口、换站源、搜索、历史这些照常能用
                onOpenCategoryPicker = { if (!booting) rfwCategories = true },
                onOpenFilterPicker = { key -> if (!booting) rfwFilterKey = key },
                onSelectCategory = { if (!booting) onSelectCategory(it) },
                onSelectFilter = { k, v -> if (!booting) onSelectFilter(k, v) },
                onToggleFilters = { if (!booting) onToggleFilters() },
                onCycleStyle = { if (!booting) onCycleStyle() },
                onShowStylePicker = { if (!booting) onCycleStyle() },
                onShowNativeAppBar = onOpenApi,
                onLoadMore = { if (!booting) onLoadMore() },
                onRefresh = { if (!booting) onRefresh() },
                onOpenItem = { item ->
                    if (!booting && !com.github.tvbox.osc.mobile.ui.home.rfw.RfwSkeleton.isPlaceholder(item)) {
                        if (item.isCategoryEntry) onOpenFolder(item) else onOpenDetail(item)
                    }
                },
                onLongPressItem = { item -> if (!booting && !com.github.tvbox.osc.mobile.ui.home.rfw.RfwSkeleton.isPlaceholder(item)) onItemLongPress(item) },
                onFolderBack = onFolderBack,
                onSearch = onSearch,
                onPush = onPush,
                onHistory = onHistory,
                onFavorite = onFavorite,
                onEnsureSections = { if (!booting) onEnsureSections() },
                onSubPage = onSubPageChanged,
                onRefreshApi = onRefreshApi,
            ),
            modifier = Modifier.fillMaxSize(),
            options = com.github.tvbox.osc.mobile.ui.home.rfw.RfwHostOptions(
                lockedStyle = rfwResolved?.first?.lockedStyle,
                barIcons = rfwResolved?.first?.barIcons ?: com.github.tvbox.osc.mobile.ui.home.rfw.RfwBarIcons.Auto,
                booting = booting,
            ),
        )
        if (rfwSites) {
            SitePickerDialog(
                sites = state.sites,
                activeKey = state.sourceKey,
                canManage = state.canManageSites,
                onPick = { key ->
                    rfwSites = false
                    onSwitchSite(key)
                },
                onReorder = onReorderSites,
                onPin = onPinSite,
                onDelete = { key -> onDeleteSite(key) { rfwSites = false } },
                onDismiss = { rfwSites = false },
            )
        }
        if (rfwCategories) {
            CategorySheet(
                classes = state.classes,
                selectedTypeId = state.selectedTypeId,
                onPick = { typeId ->
                    rfwCategories = false
                    if (typeId != state.selectedTypeId) onSelectCategory(typeId)
                },
                onDismiss = { rfwCategories = false },
            )
        }
        val filterGroup = rfwFilterKey?.let { key -> state.filters.firstOrNull { it.key == key } }
        if (filterGroup != null) {
            FilterGroupSheet(
                group = filterGroup,
                currentValue = state.selectedFilters[filterGroup.key].orEmpty(),
                onPick = { value ->
                    rfwFilterKey = null
                    onSelectFilter(filterGroup.key, value)
                },
                onDismiss = { rfwFilterKey = null },
            )
        }
        return
    }
    // TV 走方案C骨架（顶部导航+分类行+海报墙），现代首页只留给手机
    val tvUi = isTvUi()
    if (isModernUi() && !tvUi) {
        com.github.tvbox.osc.mobile.ui.modern.ModernHomeScreen(
            state = state,
            onRetry = onRetry,
            onGoSettings = onGoSettings,
            onOpenApi = onOpenApi,
            onRefreshApi = onRefreshApi,
            onFolderBack = onFolderBack,
            onOpenDetail = onOpenDetail,
            onItemLongPress = onItemLongPress,
            onSelectCategory = onSelectCategory,
            onSelectFilter = onSelectFilter,
            onToggleFilters = onToggleFilters,
            onCycleStyle = onCycleStyle,
            onLoadMore = onLoadMore,
            onRefresh = onRefresh,
            onSwitchSite = onSwitchSite,
            onReorderSites = onReorderSites,
            onPinSite = onPinSite,
            onDeleteSite = onDeleteSite,
            onSearch = onSearch,
            onPush = onPush,
            onHistory = onHistory,
            onFavorite = onFavorite,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var showSites by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    var showTopBar by remember { mutableStateOf(true) }
    val statusTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    // 顶栏整块高度：展开是状态栏 + 56dp，收起只剩状态栏高度，和页签栏之间不留缝
    // TV 顶部已有导航行，接口/站源/推送并入分类行（见 CategoryBar），不再单占一行
    val topAreaHeight by animateDpAsState(
        targetValue = if (tvUi) 0.dp else if (showTopBar) statusTop + TopBarHeight else statusTop,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "topArea",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(wallpaperSurface(scheme.surface))
            // 横屏让出左侧导航栏与挖孔，背景仍铺满
            .tabContentPadding(ignoreVisibility = true),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(topAreaHeight)
                .clipToBounds(),
        ) {
            if (!tvUi) Box(Modifier.align(Alignment.BottomCenter)) {
                HomeTopBar(
                    sourceName = state.sourceName,
                    logoUrl = state.apiLogo,
                    onLogoClick = onOpenApi,
                    onLogoLongClick = onRefreshApi,
                    onTitleClick = { showSites = true },
                    onSearch = onSearch,
                    onPush = onPush,
                    onHistory = onHistory,
                    onFavorite = onFavorite,
                )
            }
        }
        val bodyModifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        when (state.phase) {
            LoadPhase.Loading -> Box(bodyModifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = scheme.primary)
            }

            LoadPhase.NeedApi -> Box(bodyModifier, contentAlignment = Alignment.Center) {
                StateHint(
                    title = "还没有配置接口",
                    detail = "去设置里填入一个 TVBox 接口地址就能开始",
                    action = {
                        HomeEmptyActionButton("去设置", onGoSettings, claimFocus = true)
                    },
                )
            }

            LoadPhase.Error -> ErrorBody(
                message = state.message,
                onRetry = onRetry,
                onSwitchSite = { showSites = true },
                onOpenApi = onOpenApi,
                modifier = bodyModifier,
            )

            LoadPhase.Empty, LoadPhase.Ready -> HomeBody(
                state = state,
                modifier = bodyModifier,
                tvUi = tvUi,
                onOpenApi = onOpenApi,
                onRefreshApi = onRefreshApi,
                onOpenSites = { showSites = true },
                onPush = onPush,
                onSelectCategory = onSelectCategory,
                onSelectFilter = onSelectFilter,
                onToggleFilters = onToggleFilters,
                onCycleStyle = onCycleStyle,
                onLoadMore = onLoadMore,
                onRefresh = onRefresh,
                onOpenCategories = { showCategories = true },
                onOpenFolder = onOpenFolder,
                onFolderBack = onFolderBack,
                onOpenDetail = onOpenDetail,
                onItemLongPress = { item ->
                    // 长按卡片：震动 + 带片名跳搜索
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onItemLongPress(item)
                },
                onScroll = { _, delta ->
                    if (delta > 5) showTopBar = false
                    else if (delta < -5) showTopBar = true
                },
            )
        }
    }

    if (showSites) {
        SitePickerDialog(
            sites = state.sites,
            activeKey = state.sourceKey,
            canManage = state.canManageSites,
            onPick = { key ->
                showSites = false
                onSwitchSite(key)
            },
            onReorder = onReorderSites,
            onPin = onPinSite,
            onDelete = { key -> onDeleteSite(key) { showSites = false } },
            onDismiss = { showSites = false },
        )
    }

    if (showCategories) {
        CategorySheet(
            classes = state.classes,
            selectedTypeId = state.selectedTypeId,
            onPick = { typeId ->
                showCategories = false
                if (typeId != state.selectedTypeId) onSelectCategory(typeId)
            },
            onDismiss = { showCategories = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeBody(
    state: HomeUiState,
    modifier: Modifier,
    tvUi: Boolean,
    onOpenApi: () -> Unit,
    onRefreshApi: () -> Unit,
    onOpenSites: () -> Unit,
    onPush: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectFilter: (String, String) -> Unit,
    onToggleFilters: () -> Unit,
    onCycleStyle: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCategories: () -> Unit,
    onScroll: (Boolean, Int) -> Unit,
    onOpenFolder: (VodItem) -> Unit,
    onFolderBack: () -> Unit,
    onOpenDetail: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val themeConfig by com.github.tvbox.osc.mobile.ui.theme.ThemeState.config.collectAsState()
    val tencentHome = tvUi && themeConfig.homeLayout == com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.TENCENT_HOME
    val embyHome = tvUi && themeConfig.homeLayout == com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.EMBY_CINEMA
    // 星河共影/设置中心类站源（直播聚合/工具源，条目是主播/设置项不是影视）：
    // 不要横幅布局、不用 TMDB 刮削，用原版海报墙（Koh 定版）
    val utilitySource = run {
        val names = state.classes.map { it.name }
        state.sourceName.contains("星河") || state.sourceName.contains("共影") ||
            state.sourceName.contains("设置中心") ||
            (names.any { it.contains("站点设置") || it.contains("设置中心") } &&
                names.any { it.contains("我的关注") || it.contains("观看历史") })
    }
    // 焦点交接链（原生海报墙 <-> Compose 分类行）：海报首行上键经回调落当前分类 chip，
    // 分类行下键经句柄交回海报墙落原列海报；分类上键/导航下键走 Compose 几何搜索
    val categoryFocusRequester = remember { FocusRequester() }
    val categoryFocusHandle = remember { CategoryFocusHandle() }
    val posterFocusHandle = remember { FluentGridFocusHandle() }
    // 保活后首页不销毁：从详情/别的 tab 回来时，原靠重组触发的焦点恢复不会再跑，
    // 改按可见性恢复——离开时在分类行就回分类行，否则回原海报；历史/收藏返回的
    // 导航待恢复焦点优先，不抢。
    val homeVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    var homeHasFocus by remember { mutableStateOf(false) }
    var homeWasVisible by remember { mutableStateOf(homeVisible) }
    LaunchedEffect(homeVisible) {
        val returning = homeVisible && !homeWasVisible
        homeWasVisible = homeVisible
        if (!returning || !tvUi) return@LaunchedEffect
        kotlinx.coroutines.delay(90)
        if (homeHasFocus) return@LaunchedEffect
        if (com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()) return@LaunchedEffect
        if (TvFocusRestore.pendingKey != null) {
            // 离开时焦点在分类行某个 chip/logo/站源/右侧图标：让 tvFocusRestore
            // 把焦点还给原元素（约 250ms），不能在这里清掉 pending 改落选中分类。
            // 原元素已滚出 LazyRow 未组合时恢复不发生，700ms 后兜底落选中分类。
            kotlinx.coroutines.delay(700)
            if (homeHasFocus) return@LaunchedEffect
            if (com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()) return@LaunchedEffect
            if (TvFocusRestore.pendingKey != null) {
                TvFocusRestore.pendingKey = null
                if (!categoryFocusHandle.requestFocus()) posterFocusHandle.requestFocus()
            }
        } else {
            posterFocusHandle.requestFocus()
        }
    }

    // TV 左右安全边距 32dp（overscan 余量，左右对称）：分类行与海报墙同宽同边，
    // 海报墙内再加 8dp padding + 4dp 卡内缩，首/末列卡边离屏边 44dp，不贴边被裁
    Column(
        modifier
            .onFocusChanged { homeHasFocus = it.hasFocus }
            .padding(horizontal = if (tvUi) 32.dp else ContentPadding),
    ) {
        CategoryBar(
            classes = state.classes,
            selectedTypeId = state.selectedTypeId,
            displayStyle = state.displayStyle,
            showFilters = state.showFilters,
            hasFilters = state.filters.isNotEmpty(),
            canGoBack = state.canGoBack,
            onSelect = onSelectCategory,
            onRefreshCategory = onRefreshApi, // 长按分类=刷新整个接口（Koh 澄清），非只刷当前分类
            onBack = onFolderBack,
            onCycleStyle = onCycleStyle,
            onToggleFilters = onToggleFilters,
            onOpenPicker = onOpenCategories,
            // TV 没有单独顶栏：接口/站源/推送并到分类行左侧与右侧
            tvSourceName = if (tvUi) state.sourceName else null,
            tvLogoUrl = state.apiLogo,
            onTvLogoClick = onOpenApi,
            onTvLogoLongClick = onRefreshApi,
            onTvTitleClick = onOpenSites,
            onTvPush = if (tvUi) onPush else null,
            selectedFocusRequester = if (tvUi) categoryFocusRequester else null,
            focusHandle = if (tvUi) categoryFocusHandle else null,
            onExitDown = { posterFocusHandle.requestFocus() },
            orangeSelected = tencentHome && !utilitySource,
        )
        if (state.showFilters && state.filters.isNotEmpty()) {
            FilterBar(
                groups = state.filters,
                selected = state.selectedFilters,
                onSelect = onSelectFilter,
                // 筛选末行下键显式交回原生海报墙（几何搜索进不了 RecyclerView，
                // 旧版末行下键死键、展开筛选后海报永远够不着）
                onExitDown = { posterFocusHandle.requestFocus() },
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                // TV 海报墙视口硬边界：只占分类行以下区域，绝不外溢盖导航行/分类行；
                // 焦点描边在卡内 + 墙内 padding 已留足，clip 不会裁到焦点框
                .then(if (tvUi) Modifier.clipToBounds() else Modifier),
        ) {
            // 指示器至少转一会儿，结束后列表按行淡入：数据没变也看得出刷新过
            val refreshFeedback = rememberRefreshFeedback(state.refreshing)
            val listContent: @Composable () -> Unit = {
                androidx.compose.runtime.CompositionLocalProvider(LocalRefreshPulse provides refreshFeedback.pulse) {
                when {
                    state.listPhase == LoadPhase.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = scheme.primary)
                    }

                    state.listPhase == LoadPhase.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.listMessage.ifBlank { "加载失败" },
                                color = scheme.onSurface,
                            )
                            HomeRetryButton(onRefresh)
                        }
                    }

                    state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (tvUi) "暂无数据，长按上方分类刷新接口" else "暂无数据", color = scheme.onSurface)
                            Spacer(Modifier.height(10.dp))
                            HomeRetryButton(onRefresh)
                        }
                    }

                    else -> {
                        // TV 首页布局选项：现行海报墙 / 奇异果大横幅 / 腾讯风格（设置·主题与外观切换）
                        if (tvUi && !utilitySource &&
                            state.items.take(7).none { it.isCategoryEntry || !it.action.isNullOrBlank() } &&
                            themeConfig.homeLayout != com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.POSTER_WALL) {
                            QiyiguoHome(
                                tencent = tencentHome, emby = embyHome,
                                items = state.items,
                                sectionTitle = state.classes.firstOrNull { it.id == state.selectedTypeId }?.name ?: "热播推荐",
                                loadingMore = state.loadingMore,
                                onLoadMore = onLoadMore,
                                onItemTap = onOpenDetail,
                                onItemLongPress = onItemLongPress,
                                onExitUp = { categoryFocusHandle.requestFocus() },
                                focusHandle = posterFocusHandle,
                            )
                        } else {
                            HomeItemList(
                                state = state,
                                onLoadMore = onLoadMore,
                                onItemTap = onOpenDetail,
                                onItemLongPress = onItemLongPress,
                                onScroll = onScroll,
                                onPosterExitUp = { categoryFocusHandle.requestFocus() },
                                posterFocusHandle = posterFocusHandle,
                            )
                        }
                    }
                }
                }
            }
            if (tvUi) {
                // TV 无触摸下拉刷新：不走 PullToRefreshBox 的嵌套滚动/位移层，
                // 原生海报墙直接占满分类行以下区域，位置与高度不被刷新层带偏
                Box(Modifier.fillMaxSize()) {
                    listContent()
                    if (state.refreshing || refreshFeedback.holding) {
                        Row(
                            Modifier.align(Alignment.TopCenter).padding(top = 10.dp)
                                .clip(RoundedCornerShape(999.dp)).background(Color(0xCC171C24))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("正在刷新…", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = state.refreshing || refreshFeedback.holding,
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .swipeToSwitchCategory(state.classes, state.selectedTypeId, onSelectCategory),
                ) { listContent() }
            }
        }
    }
}

/** 列表本体：按站源/用户样式排版，滚动位移回报给顶栏收起逻辑（经典与现代首页共用） */
@Composable
internal fun HomeItemList(
    state: HomeUiState,
    onLoadMore: () -> Unit,
    onItemTap: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
    onScroll: (Boolean, Int) -> Unit,
    onPosterExitUp: () -> Boolean = { false },
    posterFocusHandle: FluentGridFocusHandle? = null,
) {
    // 站源在接口里声明了 style（rect/oval/list）时按它排版；用户手动切过就听用户的
    val forced = state.sourceStyle.takeIf { !state.manualStyle }
    val effectiveStyle = when {
        forced == null -> state.displayStyle
        forced.type.equals("list", true) -> ListDisplayStyle.List
        else -> ListDisplayStyle.Grid
    }
    // 比例始终按源声明的走（手动切只换排版），条目自己带 style 时按条目
    val posterRatio = state.sourceStyle?.ratio?.takeIf { it > 0f } ?: POSTER_RATIO
    val oval = state.sourceStyle?.type.equals("oval", true)
    key(state.selectedTypeId, effectiveStyle, posterRatio, oval) {
        // 所有样式都走网格（列表样式在宽屏上并排多列），滚动位置统一读网格
        // saveable：进详情再返回时海报墙停在离开的位置，焦点才还得到原海报上；
        // 外层 key 含分类/样式，切分类照常回顶部
        val gridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }
        com.github.tvbox.osc.mobile.ui.adaptive.NavigationScrollToTop(gridState)
        LaunchedEffect(gridState) {
            var last = -1
            snapshotFlow {
                gridState.firstVisibleItemIndex * 10000 + gridState.firstVisibleItemScrollOffset
            }.collect { now ->
                val delta = if (last < 0) 0 else now - last
                last = now
                onScroll(now == 0, delta)
            }
        }
        ContentByStyle(
            state = state,
            style = effectiveStyle,
            posterRatio = posterRatio,
            oval = oval,
            onLoadMore = onLoadMore,
            gridState = gridState,
            onItemTap = onItemTap,
            onItemLongPress = onItemLongPress,
            onPosterExitUp = onPosterExitUp,
            posterFocusHandle = posterFocusHandle,
        )
    }
}

@Composable
private fun ContentByStyle(
    state: HomeUiState,
    style: ListDisplayStyle,
    posterRatio: Float,
    oval: Boolean,
    onLoadMore: () -> Unit,
    gridState: LazyGridState,
    onItemTap: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
    onPosterExitUp: () -> Boolean = { false },
    posterFocusHandle: FluentGridFocusHandle? = null,
) {
    when (style) {
        ListDisplayStyle.Grid -> PosterGrid(
            state = state,
            isLarge = false,
            ratio = posterRatio,
            oval = oval,
            onLoadMore = onLoadMore,
            gridState = gridState,
            onItemTap = onItemTap,
            onItemLongPress = onItemLongPress,
            onPosterExitUp = onPosterExitUp,
            posterFocusHandle = posterFocusHandle,
        )

        ListDisplayStyle.LargeGrid -> PosterGrid(
            state = state,
            isLarge = true,
            ratio = posterRatio,
            oval = oval,
            onLoadMore = onLoadMore,
            gridState = gridState,
            onItemTap = onItemTap,
            onItemLongPress = onItemLongPress,
            onPosterExitUp = onPosterExitUp,
            posterFocusHandle = posterFocusHandle,
        )

        ListDisplayStyle.Banner -> BannerGrid(state, onLoadMore = onLoadMore, gridState = gridState, onItemTap = onItemTap, onItemLongPress = onItemLongPress)
        ListDisplayStyle.List -> CardList(state, onLoadMore = onLoadMore, gridState = gridState) { item, modifier ->
            ListCard(item, modifier = modifier, onClick = { onItemTap(item) }, onLongClick = { onItemLongPress(item) })
        }

        ListDisplayStyle.List2 -> CardList(state, onLoadMore = onLoadMore, gridState = gridState) { item, modifier ->
            CompactCard(item, modifier = modifier, onClick = { onItemTap(item) }, onLongClick = { onItemLongPress(item) })
        }

        ListDisplayStyle.TextList -> CardList(state, onLoadMore = onLoadMore, gridState = gridState, minCardWidth = 300.dp) { item, modifier ->
            TextListCard(item, modifier = modifier, onClick = { onItemTap(item) }, onLongClick = { onItemLongPress(item) })
        }

        ListDisplayStyle.Card -> CardList(state, onLoadMore = onLoadMore, gridState = gridState) { item, modifier ->
            LargeCard(
                item,
                modifier = modifier.padding(bottom = 16.dp),
                onClick = { onItemTap(item) },
                onLongClick = { onItemLongPress(item) },
            )
        }
    }
}

@Composable
private fun PosterGrid(
    state: HomeUiState,
    isLarge: Boolean,
    ratio: Float,
    oval: Boolean,
    onLoadMore: () -> Unit,
    gridState: LazyGridState,
    onItemTap: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
    onPosterExitUp: () -> Boolean = { false },
    posterFocusHandle: FluentGridFocusHandle? = null,
) {
    val modern = isModernUi()
    LoadMoreEffect(
        state = state,
        lastVisibleIndex = { gridState.lastVisibleIndex() },
        onLoadMore = onLoadMore,
    )
    val tvUi = isTvUi()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    // 按实际可用宽度算列数：横屏/平板自动加列，侧边导航让出的宽度不算
    // TV 海报墙约 6 列封顶（蜂蜜骨架），4K 高密度屏也不再摊薄成 7-8 列
    val columns = gridColumns(
        screenWidthDp = listWidthDp(maxWidth, modern),
        style = if (isLarge) ListDisplayStyle.LargeGrid else ListDisplayStyle.Grid,
        isWide = ratio > 1.2f,
    ).let { if (tvUi) it.coerceAtMost(6) else it }
    // 流畅版 TV 首页海报墙走原生 RecyclerView（见 FluentPosterGrid），不走 Compose 网格重组
    if (tvUi) {
        FluentPosterGrid(
            items = state.items,
            columns = columns,
            ratio = ratio,
            loadingMore = state.loadingMore,
            onLoadMore = onLoadMore,
            onItemTap = onItemTap,
            onItemLongPress = onItemLongPress,
            // 明确宽高（不用 fillMaxSize 猜）：海报墙严格等于分类行以下可用区，
            // 列宽在墙内按此宽度精确算，6 列完整在屏内
            modifier = Modifier.width(maxWidth).height(maxHeight),
            onExitUp = onPosterExitUp,
            focusHandle = posterFocusHandle,
            restoreScope = state.selectedTypeId,
        )
        return@BoxWithConstraints
    }
    val itemKeys = remember(state.items) { uniqueKeysOf(state.items) }
    TvFastFocusScroll { LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        // 现代首页外层不加左右边距，边距放进列表里，滚动时内容贴边更通透
        contentPadding = PaddingValues(start = modernInset(modern), end = modernInset(modern), top = 8.dp, bottom = bottomNavClearance(ListBottomPadding, ignoreVisibility = true)),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (modern) 16.dp else 12.dp),
    ) {
        gridItemsIndexed(state.items, key = { index, _ -> itemKeys[index] }) { index, item ->
            val itemOval = item.style?.type.equals("oval", true) ||
                (item.style == null && oval)
            RefreshEntrance(index, columns, gridState) {
                PosterCard(
                    item,
                    modifier = Modifier.tvFocusRestore("home-item:" + itemKeys[index])
                        ,
                    // oval holder 始终按 1:1 裁切，不能沿用海报比例导致椭圆。
                    ratio = if (itemOval) 1f else item.style?.ratio?.takeIf { it > 0f } ?: ratio,
                    oval = itemOval,
                    onClick = { onItemTap(item) },
                    onLongClick = { onItemLongPress(item) },
                )
            }
        }
        if (state.loadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) { LoadingMoreRow() }
        }
    } }
    }
}

/**
 * 非网格样式（横幅/列表）进文件夹层落焦：与原生海报墙同一标志——
 * 焦点原归卡片区（点文件夹进来）才落首卡出白框，分类行切分类不抢焦。
 */
@Composable
private fun FolderEntryFocus(firstFocus: FocusRequester, typeId: String, hasItems: Boolean) {
    LaunchedEffect(typeId, hasItems) {
        if (!hasItems || !isTvUi() || !FluentGridMemory.gridOwnsFocus) return@LaunchedEffect
        kotlinx.coroutines.delay(90)
        if (FluentGridMemory.gridOwnsFocus) runCatching { firstFocus.requestFocus() }
    }
}

/** 卡片获焦即标记焦点归卡片区（进下一层文件夹时靠它落首卡） */
private fun Modifier.markGridFocus(): Modifier =
    onFocusChanged { if (it.hasFocus) FluentGridMemory.gridOwnsFocus = true }

@Composable
private fun BannerGrid(
    state: HomeUiState,
    onLoadMore: () -> Unit,
    gridState: LazyGridState,
    onItemTap: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
) {
    val modern = isModernUi()
    LoadMoreEffect(
        state = state,
        lastVisibleIndex = { gridState.lastVisibleIndex() },
        onLoadMore = onLoadMore,
    )
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val columns = gridColumns(listWidthDp(maxWidth, modern), ListDisplayStyle.Banner)
    val itemKeys = remember(state.items) { uniqueKeysOf(state.items) }
    val firstFocus = remember { FocusRequester() }
    FolderEntryFocus(firstFocus, state.selectedTypeId, state.items.isNotEmpty())
    TvFastFocusScroll { LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = modernInset(modern), end = modernInset(modern), top = 8.dp, bottom = bottomNavClearance(ListBottomPadding, ignoreVisibility = true)),
        horizontalArrangement = Arrangement.spacedBy(if (modern) 12.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (modern) 14.dp else 2.dp),
    ) {
        gridItemsIndexed(state.items, key = { index, _ -> itemKeys[index] }) { index, item ->
            RefreshEntrance(index, columns, gridState) {
                BannerCard(item, modifier = Modifier.markGridFocus()
                    .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                    .tvFocusRestore("home-item:" + itemKeys[index]), onClick = { onItemTap(item) }, onLongClick = { onItemLongPress(item) })
            }
        }
        if (state.loadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) { LoadingMoreRow() }
        }
    } }
    }
}

@Composable
private fun CardList(
    state: HomeUiState,
    onLoadMore: () -> Unit,
    gridState: LazyGridState,
    /** 单列卡片在宽屏上的最小卡宽：放得下两张就并排，竖屏手机保持单列 */
    minCardWidth: androidx.compose.ui.unit.Dp = 340.dp,
    itemContent: @Composable (VodItem, Modifier) -> Unit,
) {
    LoadMoreEffect(
        state = state,
        lastVisibleIndex = { gridState.lastVisibleIndex() },
        onLoadMore = onLoadMore,
    )
    val modern = isModernUi()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val inner = maxWidth - modernInset(modern) * 2
        val columns = if (maxWidth < 600.dp) 1 else com.github.tvbox.osc.mobile.ui.adaptive.adaptiveColumns(inner, minCardWidth, 12.dp, max = 4)
        val itemKeys = remember(state.items) { uniqueKeysOf(state.items) }
        val firstFocus = remember { FocusRequester() }
        FolderEntryFocus(firstFocus, state.selectedTypeId, state.items.isNotEmpty())
        TvFastFocusScroll { LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = modernInset(modern), end = modernInset(modern), top = 8.dp, bottom = bottomNavClearance(ListBottomPadding, ignoreVisibility = true)),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            gridItemsIndexed(state.items, key = { index, _ -> itemKeys[index] }) { index, item ->
                RefreshEntrance(index, columns, gridState) {
                    itemContent(item, Modifier.markGridFocus()
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .tvFocusRestore("home-item:" + itemKeys[index]))
                }
            }
            if (state.loadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }) { LoadingMoreRow() }
            }
        } }
    }
}

/** 网格列数用的「屏宽」：经典首页外层已有左右 16 边距，现代首页边距在列表里 */
private fun listWidthDp(maxWidth: androidx.compose.ui.unit.Dp, modern: Boolean): Int =
    (maxWidth.value + if (modern) 0f else 32f).toInt()

private fun modernInset(modern: Boolean) = if (modern) ContentPadding else 0.dp

@Composable
private fun LoadingMoreRow() {
    if (isModernUi()) {
        com.github.tvbox.osc.mobile.ui.modern.ModernLoadingMore()
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 2.dp,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 滚动到接近末尾时请求下一页 */
@Composable
private fun LoadMoreEffect(
    state: HomeUiState,
    lastVisibleIndex: () -> Int,
    onLoadMore: () -> Unit,
) {
    // 分类切换时即使条数和 hasMore 恰好相同，也要重新检查当前滚动位置。
    LaunchedEffect(state.selectedTypeId, state.items.size, state.hasMore) {
        snapshotFlow { lastVisibleIndex() }
            .distinctUntilChanged()
            .collect { last ->
                if (last >= 0 && last >= state.items.size - 1 - LOAD_MORE_AHEAD) onLoadMore()
            }
    }
}

private fun LazyGridState.lastVisibleIndex(): Int =
    layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1

private fun VodItem.keyOf(): String = id.ifEmpty { name + pic }

/** 站源列表可能出现完全相同的条目（node 源聚合常见），key 重复会崩 LazyList —— 附首个索引去重 */
private fun uniqueKeysOf(items: List<VodItem>): List<String> {
    val seen = HashMap<String, Int>(items.size)
    return items.map { item ->
        val base = item.keyOf()
        val count = seen.getOrDefault(base, 0)
        seen[base] = count + 1
        if (count == 0) base else "$base#$count"
    }
}

private fun gridColumns(
    screenWidthDp: Int,
    style: ListDisplayStyle,
    isWide: Boolean = false,
): Int {
    val available = screenWidthDp - 32
    // 源给了横图比例时按宽卡片排，手机上两列才不会挤成小横条
    if (isWide && (style == ListDisplayStyle.Grid || style == ListDisplayStyle.LargeGrid)) {
        return when {
            available >= 1200 -> 4
            available >= 760 -> 3
            else -> 2
        }
    }
    return when (style) {
        ListDisplayStyle.Grid -> com.github.tvbox.osc.mobile.ui.adaptive.standardPosterColumns(available)

        ListDisplayStyle.LargeGrid -> when {
            available >= 1000 -> 6
            available >= 800 -> 5
            available >= 600 -> 4
            available >= 400 -> 3
            else -> 2
        }

        ListDisplayStyle.Banner -> when {
            screenWidthDp >= 1200 -> 5
            screenWidthDp >= 900 -> 4
            screenWidthDp >= 700 -> 3
            else -> 2
        }

        else -> 1
    }
}

/** 左右快速滑动切换上下一个分类 */
internal fun Modifier.swipeToSwitchCategory(
    classes: List<CategoryItem>,
    selectedTypeId: String,
    onSelect: (String) -> Unit,
): Modifier = pointerInput(classes, selectedTypeId) {
    val tracker = VelocityTracker()
    detectHorizontalDragGestures(
        onDragStart = { tracker.resetTracking() },
        onHorizontalDrag = { change, _ ->
            tracker.addPosition(change.uptimeMillis, change.position)
        },
        onDragEnd = {
            val velocityX = tracker.calculateVelocity().x
            val index = classes.indexOfFirst { it.id == selectedTypeId }
            if (abs(velocityX) >= 200f && index >= 0) {
                if (velocityX < 0f && index < classes.lastIndex) {
                    onSelect(classes[index + 1].id)
                } else if (velocityX > 0f && index > 0) {
                    onSelect(classes[index - 1].id)
                }
            }
        },
    )
}

@Composable
private fun ErrorBody(
    message: String,
    onRetry: () -> Unit,
    onSwitchSite: () -> Unit,
    onOpenApi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "重试: ${message.ifBlank { "接口加载失败" }}",
            color = scheme.onSurface,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeEmptyActionButton("重试", onRetry, claimFocus = true)
            TvWhitePillButton("切换站源", onSwitchSite)
            TvWhitePillButton("切换接口", onOpenApi)
        }
    }
}


/** 刷新结束时按行淡入上浮；没有刷新反馈（LocalRefreshPulse 为空）时原样放内容 */
@Composable
private fun RefreshEntrance(index: Int, columns: Int, grid: LazyGridState, content: @Composable () -> Unit) {
    val pulse = LocalRefreshPulse.current
    if (pulse == null) {
        content()
        return
    }
    Box(Modifier.refreshEntrance(pulse, index, columns, grid), propagateMinConstraints = true) { content() }
}


/**
 * 首页空状态主按钮（去设置/重试）：统一白焦点；TV 页面可见时落焦，
 * 但历史/收藏/设置返回的导航待恢复焦点优先，不抢（抢了返回落点就乱）。
 * 空状态时 HomeBody 不组合，分类/海报句柄都落空，没这记落焦整页无焦点。
 */
@Composable
private fun HomeEmptyActionButton(text: String, onClick: () -> Unit, claimFocus: Boolean = false) {
    val requester = remember { FocusRequester() }
    val visible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    var wasVisible by remember { mutableStateOf(visible) }
    LaunchedEffect(visible, claimFocus) {
        // 只在从隐藏变可见（切 tab 回来/二级页返回）时落焦，冷启动不和导航初始焦点抢
        val returning = visible && !wasVisible
        wasVisible = visible
        if (!claimFocus || !returning || !isTvUi()) return@LaunchedEffect
        kotlinx.coroutines.delay(150)
        if (com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()) return@LaunchedEffect
        runCatching { requester.requestFocus() }
    }
    TvWhitePillButton(text, onClick, Modifier.focusRequester(requester))
}

/** 加载失败/暂无数据重试：TV 自动落焦（分类下键也可达）、白底深字焦点、上键几何回分类 */
@Composable
private fun HomeRetryButton(onRefresh: () -> Unit) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (isTvUi()) {
            kotlinx.coroutines.delay(200)
            runCatching { requester.requestFocus() }
        }
    }
    Box(
        Modifier.focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(999.dp))
            .background(if (focused) Color.White else Color(0xFF1F2631))
            .clickable { onRefresh() }
            .padding(horizontal = 26.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("重试", color = if (focused) Color(0xFF10141A) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
