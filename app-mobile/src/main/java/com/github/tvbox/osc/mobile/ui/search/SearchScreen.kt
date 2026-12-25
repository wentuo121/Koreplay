@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.github.tvbox.osc.mobile.ui.search

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.github.tvbox.osc.mobile.ui.component.tvCenteredVerticalMove
import com.github.tvbox.osc.mobile.ui.component.TvFastFocusScroll
import com.github.tvbox.osc.mobile.ui.component.scrollItemCentered
import com.github.tvbox.osc.mobile.ui.component.TvWhitePillButton
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.github.tvbox.osc.mobile.ui.adaptive.horizontalSafePadding
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewCompact
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.mobile.ui.wallpaper.BaseThemeOverlay
import com.github.tvbox.osc.mobile.data.SearchUiState
import com.github.tvbox.osc.mobile.data.SearchViewModel
import com.github.tvbox.osc.mobile.data.TrendingItem
import com.github.tvbox.osc.mobile.data.VodItem
import com.github.tvbox.osc.mobile.data.visibleSources
import com.github.tvbox.osc.mobile.ui.image.rememberPicModel
import com.github.tvbox.osc.mobile.ui.theme.isTvUi
import com.orhanobut.hawk.Hawk
import com.github.tvbox.osc.mobile.ui.component.tvImageFocusRing
import com.github.tvbox.osc.mobile.ui.component.tvFocusMemoryRegister

/** 搜索页尺寸：safeSpace 12 / cardSpace 8 / mdRadius 12 / 卡片最大宽 240*0.6 */
private val SafeSpace = 12.dp
private val CardSpace = 8.dp
private val MdRadius = 12.dp
private const val CardMaxExtent = 144f

/**
 * 搜索焦点记忆（进程内）：焦点落在来源行/结果海报时记下，详情/文件夹返回重组后
 * 回原行/原海报，不再重置键盘 A。词变了/清空就失效，首次进搜索才落 A。
 * kind: 1=来源行 2=海报
 */
private object SearchFocusMemory {
    var keyword: String = ""
    var kind: Int = 0
    var sourceKey: String = ""
    var itemKey: String = ""
    fun clear() { keyword = ""; kind = 0; sourceKey = ""; itemKey = "" }
}

private fun searchItemKey(item: VodItem): String = item.sourceKey + ":" + item.id
// 历史词单个 chip 最大宽，超长片名省略
private val HistoryChipMaxWidth = 220.dp

private val TrendingCategories = listOf(1 to "电影", 2 to "剧集", 3 to "综艺", 4 to "少儿")

/**
 * 搜索页：无关键词时展示搜索历史 + 热搜（榜单A/B/C）；
 * 搜索后左右分栏（左站源/右结果）。
 */
@Composable
fun SearchScreen(
    vm: SearchViewModel,
    onBack: () -> Unit,
    onOpenItem: (VodItem) -> Unit,
) {
    if (com.github.tvbox.osc.mobile.ui.theme.isModernUi() && !com.github.tvbox.osc.mobile.ui.theme.isTvUi()) { // 流畅版TV固定拼音键盘骨架
        com.github.tvbox.osc.mobile.ui.modern.ModernSearchScreen(vm, onBack, onOpenItem)
        return
    }
    val state by vm.state.collectAsState()
    val scheme = MaterialTheme.colorScheme
    // 按窗口宽高比判横屏：平板横放、折叠屏展开后的横向窗口都算
    val isLandscape = com.github.tvbox.osc.mobile.ui.adaptive.windowLayout().landscape
    var showFilterSheet by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val tv = isTvDevice()
    // 方案C蜂蜜骨架（仅TV）：左拼音键盘、右结果区常驻分栏，键盘不再占上半屏；
    // 进页初始焦点落键盘首键（TvPinyinKeyboard 内请求）；页内发起搜索出结果后
    // 焦点落第一张海报，左键经来源栏回键盘改词，右键回结果。
    val tvUi = isTvUi()
    val keyboardFocus = remember { FocusRequester() }
    val firstCardFocus = remember { FocusRequester() }
    val sourceFocus = remember { FocusRequester() }
    val restorePosterFocus = remember { FocusRequester() }
    val restoreSourceFocus = remember { FocusRequester() }
    // 进页快照：同词且有记忆（从详情/文件夹退回）恢复原来源行/原海报，键盘不抢 A；
    // 无记忆/换词/清空（首次进搜索）才落 A
    val restoreKind = remember {
        if (tvUi && state.hasKeyword && SearchFocusMemory.keyword == state.keyword) SearchFocusMemory.kind else 0
    }
    val restoreSourceKeyRaw = remember { if (restoreKind != 0) SearchFocusMemory.sourceKey else "" }
    // 恢复行就是当前选中行时直接用 sourceFocus（键盘右键出口也走它），一节点只挂一个 requester
    val restoreIsSelected = remember {
        restoreSourceKeyRaw.isNotEmpty() &&
            state.tabs.getOrNull(state.selectedTab)?.first == restoreSourceKeyRaw
    }
    val restoreSourceKey = if (restoreIsSelected) "" else restoreSourceKeyRaw
    val restoreItemKey = remember { if (restoreKind == 2) SearchFocusMemory.itemKey else "" }
    LaunchedEffect(state.keyword) {
        if (state.keyword.isEmpty()) SearchFocusMemory.clear()
    }
    LaunchedEffect(Unit) {
        if (restoreKind == 0) return@LaunchedEffect
        val primary = when {
            restoreKind == 2 -> restorePosterFocus
            restoreIsSelected -> sourceFocus
            else -> restoreSourceFocus
        }
        for (wait in listOf(0L, 120L, 300L, 600L)) {
            if (wait > 0) kotlinx.coroutines.delay(wait)
            if (runCatching { primary.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
        // 原海报/原行已不在（结果变了）：退到当前来源行，再不行回键盘，不丢焦
        if (!runCatching { sourceFocus.requestFocus() }.getOrDefault(false)) {
            runCatching { keyboardFocus.requestFocus() }
        }
    }
    val hotFocus = remember { FocusRequester() }
    val suggestFocus = remember { FocusRequester() }
    LaunchedEffect(state.hasKeyword) {
        if (!state.hasKeyword && !tv) runCatching { focusRequester.requestFocus() }
    }

    // 进页时已带词（详情页「搜索剧」预置词、详情返回时保留的结果）不算页内发起：
    // 结果区不许抢首海报、也不许 clearFocus 清掉刚落键盘的焦点，初始焦点只落键盘，
    // 用户右键再进来源栏/结果。只有页内新发起的搜索才武装 armedKeyword 出结果抢海报。
    // 判据：词与进页词不同（热搜/历史/改词新搜），或进页稳定后 searching 由停转跑
    // （同词重搜）；进页 700ms 内的 searching 跳变是详情返回的 resumeSearch 续跑，不武装。
    val entryKeyword = remember { state.keyword }
    var armedKeyword by remember { mutableStateOf<String?>(null) }
    var wasSearching by remember { mutableStateOf(state.searching) }
    var entrySettled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(700); entrySettled = true }

    // 页内搜索一发起就收键盘放焦点，结果直接可看可点；清空关键词才重新聚焦。
    // TV 带词进页/续跑不放焦点，保住键盘初始焦点。
    LaunchedEffect(state.searching, state.keyword) {
        if (state.searching && state.keyword.isNotEmpty() &&
            (state.keyword != entryKeyword || (!wasSearching && entrySettled))
        ) {
            armedKeyword = state.keyword
        }
        wasSearching = state.searching
        if (state.searching && (!tvUi || armedKeyword == state.keyword)) {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }

    Box(Modifier.fillMaxSize().background(scheme.background)) {
        Column(Modifier.fillMaxSize().horizontalSafePadding()) {
            SearchTopBar(
                state = state,
                isLandscape = isLandscape,
                focusRequester = focusRequester,
                onBack = onBack,
                onInput = vm::onInput,
                onSubmit = { vm.hideSuggestions(); vm.search() },
                onClear = { vm.clearInput() },
                tvEditWord = if (tvUi && state.hasKeyword) {
                    { runCatching { keyboardFocus.requestFocus() } }
                } else null,
                onOpenFilter = { showFilterSheet = true },
                onToggleViewMode = vm::toggleResultViewMode,
            )
            val content: @Composable () -> Unit = {
                Box(Modifier.fillMaxSize()) {
                    when {
                        // TV 右栏较窄，热搜用竖排滚动版；结果固定来源栏176dp+海报网格分栏
                        tvUi && !state.hasKeyword -> PortraitTrendingView(state, vm, confirmClear = { confirmClearHistory = true })
                        // tvFocusFirst 只对页内发起的搜索武装：带词进页/详情返回时结果不抢焦，焦点留在键盘
                        tvUi -> LandscapeResultsView(state, vm, onOpenItem, tvFocusFirst = armedKeyword != null && armedKeyword == state.keyword, forceSideBySide = true, firstCardFocus = firstCardFocus, leftExitFocus = keyboardFocus, sourceFocus = sourceFocus, restoreSourceKey = restoreSourceKey, restoreSourceFocus = restoreSourceFocus, restoreItemKey = restoreItemKey, restorePosterFocus = restorePosterFocus)
                        !state.hasKeyword && isLandscape -> LandscapeTrendingView(state, vm, confirmClear = { confirmClearHistory = true })
                        !state.hasKeyword -> PortraitTrendingView(state, vm, confirmClear = { confirmClearHistory = true })
                        isLandscape -> LandscapeResultsView(state, vm, onOpenItem, tvFocusFirst = false)
                        else -> PortraitResultsView(state, vm, onOpenItem, tvFocusFirst = false)
                    }
                    if (state.showSuggestions) {
                        SuggestionsOverlay(state, vm, firstFocus = suggestFocus, leftExitFocus = keyboardFocus)
                    }
                }
            }
            if (tvUi) {
                Row(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(
                        Modifier.width(396.dp).fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF171C24))
                            .border(1.dp, Color(0xFF2C3542), RoundedCornerShape(22.dp))
                            .padding(vertical = 8.dp),
                    ) {
                        // weight(1f) 给键盘有界高度（扣除下方提示行），键盘按此反算键高整键盘可见
                        Box(Modifier.weight(1f).focusRequester(keyboardFocus).focusGroup()) {
                            TvPinyinKeyboard(
                                autoFocus = restoreKind == 0,
                                input = state.input, onInput = vm::onInput,
                                onSubmit = { vm.hideSuggestions(); vm.search() },
                                onExitRight = {
                                    // 最右列右键：无词→热搜；有结果→来源栏选中行；有词无栏→首海报
                                    // 出口降级链：目标未组合/已滚出时依次试下一个，不死键
                                    val targets = when {
                                        // 联想词浮层开着时右键先去联想列表，选词确认直搜、左键回键盘
                                        state.showSuggestions && state.suggestions.isNotEmpty() -> listOf(suggestFocus, sourceFocus, firstCardFocus, hotFocus)
                                        !state.hasKeyword -> listOf(hotFocus, firstCardFocus)
                                        state.tabs.isNotEmpty() -> listOf(sourceFocus, firstCardFocus, hotFocus)
                                        else -> listOf(firstCardFocus, hotFocus)
                                    }
                                    for (t in targets) {
                                        if (runCatching { t.requestFocus() }.getOrDefault(false)) break
                                    }
                                },
                            )
                        }
                        Text(
                            "键盘最右列右键进来源栏 · 来源栏左键回键盘、右键进海报",
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 2.dp),
                        )
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF12161D))
                            .border(1.dp, Color(0xFF2C3542), RoundedCornerShape(22.dp))
                            .focusRequester(hotFocus)
                            // 热搜区左键直达键盘组（几何搜索可能斜跳顶栏返回钮）；
                            // 有词时不加：结果区左键要先去来源栏，不能被整区出口截胡
                            .then(
                                if (!state.hasKeyword) Modifier.focusProperties {
                                    exit = { direction ->
                                        if (direction == androidx.compose.ui.focus.FocusDirection.Left) keyboardFocus
                                        else androidx.compose.ui.focus.FocusRequester.Default
                                    }
                                } else Modifier
                            )
                            .focusGroup(),
                    ) { content() }
                }
            } else {
                content()
            }
        }
    }

    if (showFilterSheet) {
        // 面板要压住壁纸：恢复原主题取实底配色
        BaseThemeOverlay {
            SourceFilterSheet(
                state = state,
                onDismiss = { showFilterSheet = false },
                onSelectAll = { vm.setAllSourcesBlocked(false) },
                onDeselectAll = { vm.setAllSourcesBlocked(true) },
                onToggleSource = vm::toggleSourceBlocked,
                onOnlyDefault = vm::setOnlyDefaultSource,
            )
        }
    }

    if (confirmClearHistory) {
        BaseThemeOverlay {
        val scheme = MaterialTheme.colorScheme
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            containerColor = scheme.surface,
            title = { Text("确定清空搜索历史？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearHistory = false
                    vm.clearHistory()
                }) { Text("确定", color = scheme.primary) }
            },
            dismissButton = { TextButton(onClick = { confirmClearHistory = false }) { Text("取消") } },
        )
        }
    }
}

// ---- 顶栏：返回 | 输入框（清空按钮）| 指定搜索源 | 搜索 | 视图切换 ----

@Composable
private fun SearchTopBar(
    state: SearchUiState,
    isLandscape: Boolean,
    focusRequester: FocusRequester,
    onBack: () -> Unit,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onOpenFilter: () -> Unit,
    onToggleViewMode: () -> Unit,
    tvEditWord: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var sideBySide by remember { mutableStateOf(Hawk.get("mobile_search_side_by_side", false)) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(scheme.background)
            .statusBarsPadding()
            .height(56.dp)
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarIconButton(onClick = onBack) {
            Icon(Icons.Outlined.ArrowBack, contentDescription = "返回", tint = scheme.onSurface, modifier = Modifier.size(22.dp))
        }
        Box(
            Modifier
                .weight(1f)
                .height(40.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = state.input,
                onValueChange = onInput,
                singleLine = true,
                readOnly = isTvDevice(),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    color = scheme.onSurface,
                ),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Box(
                            Modifier.fillMaxWidth().padding(end = 40.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (state.input.isEmpty()) {
                                Text(
                                    "搜索视频...",
                                    fontSize = 15.sp,
                                    color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            }
                            inner()
                        }
                        if (state.input.isNotEmpty()) {
                            Box(Modifier.align(Alignment.CenterEnd)) {
                                ToolbarIconButton(onClick = onClear) {
                                    Icon(
                                        Icons.Outlined.Clear,
                                        contentDescription = "清空",
                                        tint = scheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties { canFocus = false }
                    .focusRequester(focusRequester),
            )
        }
        if (tvEditWord != null) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(scheme.primaryContainer)
                    .tvFocusHighlight(RoundedCornerShape(999.dp))
                    .clickable(onClick = tvEditWord)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    "改词",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        ToolbarIconButton(onClick = onOpenFilter) {
            Icon(Icons.Outlined.FilterList, contentDescription = "指定搜索源", tint = scheme.onSurface, modifier = Modifier.size(21.dp))
        }
        ToolbarIconButton(onClick = onSubmit) {
            Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = scheme.onSurface, modifier = Modifier.size(21.dp))
        }
        if (state.hasKeyword && state.tabs.isNotEmpty()) {
            if (isLandscape && !isTvDevice()) {
                ToolbarIconButton(
                    onClick = {
                        sideBySide = !sideBySide
                        Hawk.put("mobile_search_side_by_side", sideBySide)
                    },
                ) {
                    Icon(
                        if (sideBySide) Icons.Outlined.ViewAgenda else Icons.Outlined.ViewSidebar,
                        contentDescription = if (sideBySide) "切换到上下布局" else "切换到左右布局",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            ToolbarIconButton(onClick = onToggleViewMode) {
                Icon(
                    if (state.resultViewMode == 0) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                    contentDescription = if (state.resultViewMode == 0) "切换到列表视图" else "切换到网格视图",
                    tint = scheme.onSurface,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

/** 40dp 的方形工具栏图标按钮 */
@Composable
private fun ToolbarIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .tvFocusHighlight(RoundedCornerShape(21.dp), scaleAmount = 1f)
            .clip(RoundedCornerShape(21.dp))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null, onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ---- 搜索建议浮层（贴顶栏下沿，底部圆角 16，限高 400） ----

@Composable
private fun SuggestionsOverlay(state: SearchUiState, vm: SearchViewModel, firstFocus: FocusRequester? = null, leftExitFocus: FocusRequester? = null) {
    if (!state.suggestionsLoading && state.suggestions.isEmpty()) return
    // 浮层要压住下面的历史卡/热搜，壁纸模式下也得实底：恢复原主题取色
    BaseThemeOverlay {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { vm.hideSuggestions() }
            },
    ) {
        Surface(
            color = scheme.surfaceContainerHigh,
            shadowElevation = 0.dp, // 全局无阴影：浮层只靠实底区分
            shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (state.suggestionsLoading && state.suggestions.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .heightIn(max = 400.dp),
                    ) {
                        state.suggestions.forEachIndexed { sugIndex, suggestion ->
                            var sugFocused by remember { mutableStateOf(false) }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (sugIndex == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                                    .focusProperties {
                                        if (leftExitFocus != null) left = leftExitFocus
                                        // 联想浮层是覆盖层：右/首行上/末行下停住，
                                        // 不逃到浮层下面的热搜/结果/顶栏
                                        right = androidx.compose.ui.focus.FocusRequester.Cancel
                                        if (sugIndex == 0) up = androidx.compose.ui.focus.FocusRequester.Cancel
                                        if (sugIndex == state.suggestions.lastIndex) down = androidx.compose.ui.focus.FocusRequester.Cancel
                                    }
                                    .onFocusChanged { sugFocused = it.isFocused }
                                    .background(if (sugFocused) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { vm.onSuggestionSelected(suggestion) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = if (sugFocused) Color(0xFF141433) else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    suggestion,
                                    color = if (sugFocused) Color(0xFF141433) else scheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    Icons.Outlined.CallMerge,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp).rotate(-45f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

// ---- 热搜（竖屏）：历史卡 + 分类分段 + 小类 chips + 内容 ----

@Composable
private fun PortraitTrendingView(state: SearchUiState, vm: SearchViewModel, confirmClear: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (state.trending.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = scheme.onSurfaceVariant)
        }
        return
    }
    if (state.trending.error || state.trending.groups.isEmpty()) {
        TrendingFailureView(onReload = { vm.loadTrending(forceRefresh = true) })
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(SafeSpace),
    ) {
        if (state.history.isNotEmpty()) {
            Surface(
                color = scheme.surfaceContainerHigh,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("搜索历史", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .tvFocusHighlight(RoundedCornerShape(20.dp), scaleAmount = 1f)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(onClick = confirmClear)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ClearAll,
                                contentDescription = "清空",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("清空", fontSize = 14.sp, color = scheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HistoryChipWrap(history = state.history, onOpen = { vm.search(it) }, onDelete = { vm.deleteHistoryItem(it) })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("热搜", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = vm::cycleTrendingViewMode, modifier = Modifier.tvFocusHighlight(androidx.compose.foundation.shape.CircleShape, scaleAmount = 1f)) {
                Icon(
                    trendingViewIcon(state.trendingViewMode),
                    contentDescription = trendingViewTooltip(state.trendingViewMode),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        TrendingToolbar(state, vm)
        Spacer(Modifier.height(14.dp))
        TrendingContentSection(state, vm, isLandscape = false)
        Spacer(Modifier.height(96.dp))
    }
}

/** 历史词 chips：竖屏 SearchText 样式（onInverseSurface 底、6dp 圆角），长按删除 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryChipWrap(history: List<String>, onOpen: (String) -> Unit, onDelete: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CardSpace),
        verticalArrangement = Arrangement.spacedBy(CardSpace),
    ) {
        history.forEach { word ->
            Box(
                Modifier
                    .widthIn(max = HistoryChipMaxWidth)
                    .tvFocusHighlight(RoundedCornerShape(8.dp), scaleAmount = 1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.surfaceVariant)
                    .combinedClickable(onClick = { onOpen(word) }, onLongClick = { onDelete(word) })
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Text(word, fontSize = 14.sp, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 分类分段条 + 小类 chips + 计数 */
@Composable
private fun TrendingToolbar(state: SearchUiState, vm: SearchViewModel) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = scheme.outlineVariant.copy(alpha = 0.14f)
    Column {
        Surface(
            color = scheme.surfaceVariant.copy(alpha = 0.28f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(4.dp)) {
                TrendingCategories.forEach { (cat, label) ->
                    val selected = state.trendingCat == cat
                    val bg by animateColorAsState(
                        if (selected) scheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(180),
                        label = "catBg",
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .clickable { vm.selectTrendingCat(cat) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(CardSpace),
            ) {
                items(state.trending.groups) { group ->
                    val selected = state.trendingGroupKey == group.key
                    val bg by animateColorAsState(
                        if (selected) scheme.secondaryContainer else Color(0xFF23233F).copy(alpha = 0.92f),
                        animationSpec = tween(180),
                        label = "groupBg",
                    )
                    Box(
                        Modifier
                            .tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg)
                            .border(
                                1.dp,
                                if (selected) scheme.secondary.copy(alpha = 0.22f) else borderColor.copy(alpha = 0.35f),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { vm.selectTrendingGroup(group.key) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            group.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(scheme.surfaceVariant.copy(alpha = 0.2f))
                    .border(1.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    "${currentTrendingItems(state).size} 项",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun currentTrendingItems(state: SearchUiState): List<TrendingItem> {
    val groups = state.trending.groups
    if (groups.isEmpty()) return emptyList()
    val key = state.trendingGroupKey
    if (key.isEmpty()) return groups.first().items
    return groups.firstOrNull { it.key == key }?.items ?: emptyList()
}

/** 切换分类时内容变暗 0.42 + 「正在切换分类」胶囊 */
@Composable
private fun TrendingContentSection(state: SearchUiState, vm: SearchViewModel, isLandscape: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box {
        val alpha by animateFloatAsState(if (state.trendingSwitching) 0.42f else 1f, label = "trendingAlpha")
        Column(Modifier.fillMaxWidth().alpha(alpha)) {
            TrendingContent(currentTrendingItems(state), vm, state.trendingViewMode, isLandscape)
        }
        if (state.trendingSwitching) {
            Box(Modifier.fillMaxWidth().padding(vertical = 60.dp), contentAlignment = Alignment.Center) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF23233F).copy(alpha = 0.92f))
                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("正在切换分类", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun TrendingContent(items: List<TrendingItem>, vm: SearchViewModel, viewMode: Int, isLandscape: Boolean) {
    // 热搜是非懒加载滚动 Column：原进搜索页一次组合全部条目+全部封面请求，
    // 屏外条目也抢首帧。先只组合首屏量，首帧后补齐其余（视觉无变化）。
    var expanded by remember(items, viewMode) { mutableStateOf(false) }
    LaunchedEffect(items, viewMode) {
        if (!expanded) {
            kotlinx.coroutines.delay(160)
            expanded = true
        }
    }
    val shown = if (expanded) items else items.take(12)
    when (viewMode) {
        0 -> TrendingGrid(shown, vm, isLandscape)
        1 -> Column { shown.forEach { TrendingListCard(it, vm) } }
        2 -> Column { shown.forEach { TrendingCompactCard(it, vm) } }
        else -> Column { shown.forEach { TrendingTitleRow(it, vm) } }
    }
}

private fun trendingViewIcon(mode: Int): ImageVector = when (mode) {
    0 -> Icons.Outlined.GridView
    1 -> Icons.Outlined.ViewList
    2 -> Icons.Outlined.ViewCompact
    else -> Icons.Outlined.Title
}

private fun trendingViewTooltip(mode: Int) = when (mode) {
    0 -> "网格视图"; 1 -> "列表视图"; 2 -> "紧凑列表"; else -> "仅标题"
}

// ---- 热搜条目四种视图 ----

/** 热搜网格：floor(可用宽/144).coerceIn(2,4) 列，图 0.75 + 50dp 文字区 */
@Composable
private fun TrendingGrid(items: List<TrendingItem>, vm: SearchViewModel, isLandscape: Boolean) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val columns = with(density) {
        val screenWidth = configuration.screenWidthDp.dp.toPx()
        val available = if (isLandscape) {
            screenWidth - 280.dp.toPx() - SafeSpace.toPx() * 2 - CardSpace.toPx()
        } else {
            screenWidth - SafeSpace.toPx() * 2
        }
        (available / CardMaxExtent.dp.toPx()).toInt().coerceIn(2, 4)
    }
    Column(verticalArrangement = Arrangement.spacedBy(CardSpace)) {
        items.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(CardSpace)) {
                rowItems.forEach { item ->
                    Box(Modifier.weight(1f)) { TrendingGridCard(item, vm) }
                }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TrendingGridCard(item: TrendingItem, vm: SearchViewModel) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .clip(RoundedCornerShape(MdRadius))
            .clickable { vm.search(item.title) },
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    // 白框只圈封面图，标题/热度在框外（旧版热搜卡完全无焦点框）
                    .tvImageFocusRing(RoundedCornerShape(MdRadius), focused)
                    .clip(RoundedCornerShape(MdRadius)),
            ) {
                if (item.cover.isNotEmpty()) {
                    AsyncImage(
                        model = rememberPicModel(item.cover),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(scheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Movie,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(start = 4.dp, top = 5.dp, bottom = 3.dp),
            ) {
                Column {
                    Text(
                        item.title,
                        letterSpacing = 0.3.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 14.sp,
                    )
                    if (item.pv.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(item.pv, maxLines = 1, fontSize = 11.sp, color = scheme.outline)
                    }
                }
            }
        }
    }
}

/** 列表卡：80x100 封面 + 标题/短评/来源/热度 */
@Composable
private fun TrendingListCard(item: TrendingItem, vm: SearchViewModel) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .clip(RoundedCornerShape(MdRadius))
            // 无灰色衬底：整卡透明，白框只圈封面（无图行整行白框）
            .clickable { vm.search(item.title) },
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            CoverBox(cover = item.cover, width = 80.dp, height = 100.dp, corner = 8.dp, focused = focused)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.comment.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.comment,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.upinfo.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(item.upinfo, style = MaterialTheme.typography.bodySmall, color = scheme.primary)
                }
                if (item.pv.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(item.pv, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 紧凑卡：48x64 封面 + 标题 + 热度 */
@Composable
private fun TrendingCompactCard(item: TrendingItem, vm: SearchViewModel) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .clip(RoundedCornerShape(MdRadius))
            // 无灰色衬底：整卡透明，白框只圈封面（无图行整行白框）
            .clickable { vm.search(item.title) },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverBox(cover = item.cover, width = 48.dp, height = 64.dp, corner = 6.dp, iconSize = 20.dp, focused = focused)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.pv.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(item.pv, fontSize = 11.sp, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 仅标题行 */
@Composable
private fun TrendingTitleRow(item: TrendingItem, vm: SearchViewModel) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            // 无图行整行白框
            .tvFocusHighlight(RoundedCornerShape(MdRadius), scaleAmount = 1f)
            .clip(RoundedCornerShape(MdRadius))
            // 无灰色衬底：整卡透明，白框只圈封面（无图行整行白框）
            .clickable { vm.search(item.title) },
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.pv.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(item.pv, fontSize = 11.sp, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** 通用封面位：无图/加载失败用 surfaceVariant + 图标占位 */
@Composable
private fun CoverBox(
    cover: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    corner: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
    focused: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(width = width, height = height)
            .tvImageFocusRing(RoundedCornerShape(corner), focused)
            .clip(RoundedCornerShape(corner))
            .background(scheme.surfaceVariant),
    ) {
        if (cover.isNotEmpty()) {
            AsyncImage(
                // 按显示宽解码（TV 约 2.8x 密度），小封面位不再统一 480px
                model = rememberPicModel(cover, sizePx = (width.value * 3).toInt().coerceIn(96, 480)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                Icons.Outlined.LiveTv,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize).align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun TrendingFailureView(onReload: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text("热搜加载失败", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            TvWhitePillButton("重新加载", onReload)
        }
    }
}

// ---- 热搜（横屏）：左 280dp 侧栏 + 右内容 ----

@Composable
private fun LandscapeTrendingView(state: SearchUiState, vm: SearchViewModel, confirmClear: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = scheme.outlineVariant.copy(alpha = 0.1f)
    if (state.trending.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = scheme.onSurfaceVariant)
        }
        return
    }
    if (state.trending.error || state.trending.groups.isEmpty()) {
        TrendingFailureView(onReload = { vm.loadTrending(forceRefresh = true) })
        return
    }
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .width(280.dp)
                .fillMaxHeight()
                .background(scheme.surfaceVariant.copy(alpha = 0.2f))
                .border(BorderStroke(1.dp, borderColor))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            if (state.history.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("搜索历史", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = confirmClear, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Outlined.ClearAll,
                            contentDescription = "清空",
                            tint = scheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LandscapeHistoryChips(state.history, vm)
                Spacer(Modifier.height(24.dp))
            }
            SidebarCard(title = "大类") {
                TrendingCategories.forEach { (cat, label) ->
                    SidebarSelectorRow(
                        label = label,
                        icon = when (cat) {
                            1 -> Icons.Outlined.Movie
                            2 -> Icons.Outlined.Tv
                            3 -> Icons.Outlined.Celebration
                            else -> Icons.Outlined.ChildCare
                        },
                        selected = state.trendingCat == cat,
                        onClick = { vm.selectTrendingCat(cat) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SidebarCard(title = "小类") {
                state.trending.groups.forEach { group ->
                    SidebarSelectorRow(
                        label = group.label,
                        icon = Icons.Outlined.DashboardCustomize,
                        selected = state.trendingGroupKey == group.key,
                        onClick = { vm.selectTrendingGroup(group.key) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SidebarCard(title = "视图模式") {
                val chips = listOf(
                    Triple(Icons.Outlined.GridView, "网格", 0),
                    Triple(Icons.Outlined.ViewList, "列表", 1),
                    Triple(Icons.Outlined.ViewCompact, "紧凑", 2),
                    Triple(Icons.Outlined.Title, "标题", 3),
                )
                chips.chunked(2).forEach { rowChips ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(CardSpace),
                        modifier = Modifier.padding(bottom = CardSpace),
                    ) {
                        rowChips.forEach { (icon, label, mode) ->
                            ViewModeChip(icon, label, state.trendingViewMode == mode) { vm.setTrendingViewMode(mode) }
                        }
                    }
                }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("热搜", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${currentTrendingItems(state).size} 个",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(20.dp))
            TrendingContentSection(state, vm, isLandscape = true)
        }
    }
}

/** 横屏历史 chips：圆角 20 胶囊 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapeHistoryChips(history: List<String>, vm: SearchViewModel) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CardSpace),
        verticalArrangement = Arrangement.spacedBy(CardSpace),
    ) {
        history.forEach { word ->
            Box(
                Modifier
                    .widthIn(max = HistoryChipMaxWidth)
                    .clip(RoundedCornerShape(20.dp))
                    .background(scheme.surfaceVariant.copy(alpha = 0.3f))
                    .border(1.dp, scheme.outline.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = { vm.search(word) },
                        onLongClick = { vm.deleteHistoryItem(word) },
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(word, fontSize = 13.sp, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SidebarCard(title: String, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SidebarSelectorRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .border(
                1.dp,
                if (selected) scheme.primary.copy(alpha = 0.35f) else scheme.outlineVariant.copy(alpha = 0.08f),
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ViewModeChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.3f))
            .border(
                if (selected) BorderStroke(1.5.dp, scheme.primary) else BorderStroke(1.dp, Color.Transparent),
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
    }
}

// ---- 搜索结果（竖屏）：左 120dp 站源栏 + 右结果 ----

@Composable
private fun PortraitResultsView(state: SearchUiState, vm: SearchViewModel, onOpenItem: (VodItem) -> Unit, tvFocusFirst: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    if (state.searching && state.aggregated.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = scheme.onSurfaceVariant)
        }
        return
    }
    if (state.tabs.isEmpty()) {
        EmptyResultsView("暂无搜索结果")
        return
    }
    Row(Modifier.fillMaxSize()) {
        SourceRail(state, vm, modifier = Modifier.width(120.dp))
        Box(Modifier.weight(1f)) {
            ResultsContent(state, vm, onOpenItem, isLandscape = false, tvFocusFirst = tvFocusFirst)
        }
    }
}

@Composable
private fun EmptyResultsView(message: String) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.SearchOff,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(message, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
        }
    }
}

/** 左侧站源列表：名字单行整宽、结果数下一行左对齐，选中左侧主色条 */
@Composable
private fun SourceRail(state: SearchUiState, vm: SearchViewModel, modifier: Modifier = Modifier, leftExitFocus: FocusRequester? = null, entryFocus: FocusRequester? = null, rightExitFocus: FocusRequester? = null, restoreSourceKey: String = "", restoreSourceFocus: FocusRequester? = null) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxHeight()
            .then(if (isTvDevice()) Modifier.focusGroup() else Modifier)
            .background(Color.White.copy(alpha = 0.06f)),
    ) {
        // 初始滚动位落在恢复行/选中行附近，返回时原行直接在屏内可落焦
        val railInitial = remember {
            val restoreIdx = state.tabs.indexOfFirst { it.first == restoreSourceKey }
            (if (restoreIdx >= 0) restoreIdx else state.selectedTab).coerceAtLeast(0)
        }
        val railState = rememberLazyListState(initialFirstVisibleItemIndex = railInitial)
        // 长来源栏中间焦点：上下键先滚目标行到中间再落焦，到底焦点才往下走
        // 请求器只增不换：tabs 流式到达 size 变化时旧版整表重建，
        // 焦点正落在来源行上会被换掉请求器丢焦
        val railRequesters = remember { mutableListOf<FocusRequester>() }
        while (railRequesters.size < state.tabs.size) railRequesters += FocusRequester()
        val railScope = rememberCoroutineScope()
        var railFocusedIndex by remember { mutableStateOf(-1) }
        var railPendingIndex by remember { mutableStateOf(-1) }
        fun railRequester(index: Int): FocusRequester {
            val key = state.tabs.getOrNull(index)?.first
            return when {
                key == restoreSourceKey && restoreSourceFocus != null -> restoreSourceFocus
                index == state.selectedTab && entryFocus != null -> entryFocus
                else -> railRequesters[index]
            }
        }
        fun moveRail(from: Int, delta: Int): Boolean {
            val base = if (railPendingIndex >= 0) railPendingIndex else from
            val target = (base + delta).coerceIn(0, state.tabs.lastIndex)
            // 首行上键放行几何搜索去顶栏；末行下键停住不逃焦
            if (target == base) return delta > 0
            railPendingIndex = target
            railScope.launch {
                railState.scrollItemCentered(target)
                if (!runCatching { railRequester(target).requestFocus() }.getOrDefault(false)) {
                    kotlinx.coroutines.delay(60)
                    runCatching { railRequester(target).requestFocus() }
                }
            }
            return true
        }
        TvFastFocusScroll { LazyColumn(
            state = railState,
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            itemsIndexed(state.tabs, key = { _, tab -> tab.first }) { index, (key, name) ->
                val selected = state.selectedTab == index
                val isAll = key == SearchViewModel.ALL_SOURCE
                val entry = if (isAll) null else state.entryOf(key)
                val loading = !isAll && entry?.loading == true
                val count = if (isAll) state.aggregated.size else entry?.items?.size ?: 0
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .focusRequester(railRequester(index))
                        .tvCenteredVerticalMove { delta -> moveRail(index, delta) }
                        .onFocusChanged {
                            if (it.isFocused) {
                                railFocusedIndex = index
                                if (railPendingIndex == index) railPendingIndex = -1
                            }
                            if (it.isFocused && state.keyword.isNotEmpty()) {
                                SearchFocusMemory.keyword = state.keyword
                                SearchFocusMemory.kind = 1
                                SearchFocusMemory.sourceKey = key
                                SearchFocusMemory.itemKey = ""
                            }
                        }
                        .focusProperties {
                            if (leftExitFocus != null) left = leftExitFocus
                            if (rightExitFocus != null) right = rightExitFocus
                        }
                        .tvFocusHighlight(RoundedCornerShape(10.dp), scaleAmount = 1f)
                        .clip(RoundedCornerShape(10.dp))
                        .drawBehind {
                            if (selected) {
                                drawRect(
                                    color = Color.White.copy(alpha = 0.55f),
                                    size = Size(3.dp.toPx(), size.height),
                                )
                            }
                        }
                        .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { vm.selectTab(index) }
                        .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected || isAll) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (loading) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = scheme.primary)
                        }
                    }
                    if (count > 0) {
                        Text(
                            "$count 个结果",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.7f) else scheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        } }
    }
}

/** 右侧结果区：当前站源的网格/列表 */
@Composable
private fun ResultsContent(
    state: SearchUiState,
    vm: SearchViewModel,
    onOpenItem: (VodItem) -> Unit,
    isLandscape: Boolean,
    tvFocusFirst: Boolean = false,
    firstCardFocus: FocusRequester? = null,
    leftExitFocus: FocusRequester? = null,
    restoreItemKey: String = "",
    restorePosterFocus: FocusRequester? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val tab = state.tabs.getOrNull(state.selectedTab)
    if (tab == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("请选择站源", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
        }
        return
    }
    val (key, name) = tab
    val isAll = key == SearchViewModel.ALL_SOURCE
    val items = if (isAll) state.aggregated else state.entryOf(key)?.items.orEmpty()
    val loading = !isAll && state.entryOf(key)?.loading == true
    // TV 页内发起搜索出结果焦点落第一张海报（tvFocusFirst 由调用方按 armedKeyword 武装，
    // 带词进页不武装；换站源不抢焦点，遥控左右在栏与结果间走）
    val ownFirstCardFocus = remember { FocusRequester() }
    val firstCardFocus = firstCardFocus ?: ownFirstCardFocus
    val firstCardModifier = Modifier.focusRequester(firstCardFocus)
        .then(if (leftExitFocus != null) Modifier.focusProperties { left = leftExitFocus } else Modifier)
    var claimedKeyword by remember { mutableStateOf<String?>(null) }
    // 返回恢复：原海报初始就在视口内（初始滚动位对准它），焦点请求不落空
    val restoreIndex = remember(items, restoreItemKey) {
        items.indexOfFirst { searchItemKey(it) == restoreItemKey }
    }
    fun cardModifier(index: Int, item: VodItem): Modifier {
        var m: Modifier = Modifier.onFocusChanged {
            if (it.isFocused && state.keyword.isNotEmpty()) {
                SearchFocusMemory.keyword = state.keyword
                SearchFocusMemory.kind = 2
                SearchFocusMemory.sourceKey = tab.first
                SearchFocusMemory.itemKey = searchItemKey(item)
            }
        }
        if (index == restoreIndex && restorePosterFocus != null) {
            m = m.focusRequester(restorePosterFocus)
            // 恢复海报恰是第一张时 firstCardFocus 也要挂上，
            // 否则来源栏/键盘右键出口指向未挂载请求器成死键
            if (index == 0) m = m.then(firstCardModifier)
        } else if (index == 0) {
            m = m.then(firstCardModifier)
        }
        return m
    }
    LaunchedEffect(state.keyword, items.isNotEmpty(), tvFocusFirst) {
        // 出结果只抢一次（按词），之后换源/重组不拽走用户焦点
        if (tvFocusFirst && items.isNotEmpty() && claimedKeyword != state.keyword) {
            claimedKeyword = state.keyword
            kotlinx.coroutines.delay(350)
            runCatching { firstCardFocus.requestFocus() }
        }
    }

    when {
        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = scheme.onSurfaceVariant)
        }
        items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Outlined.SearchOff,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text("未找到相关视频", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                // 重试挂 firstCardFocus：来源栏右键/键盘右键出口能落到它（旧版空结果右键死键）
                TvWhitePillButton("重试", { vm.search() }, Modifier.focusRequester(firstCardFocus))
            }
        }
        state.resultViewMode == 1 -> TvFastFocusScroll { LazyColumn(
            state = rememberLazyListState(initialFirstVisibleItemIndex = restoreIndex.coerceAtLeast(0)),
            contentPadding = PaddingValues(start = SafeSpace, end = SafeSpace, top = 12.dp, bottom = 108.dp),
            modifier = Modifier.fillMaxSize().then(if (tvFocusFirst) Modifier.focusGroup() else Modifier),
        ) {
            items(items.size, key = { items[it].sourceKey + ":" + items[it].id + ":" + it }) { index ->
                val item = items[index]
                ResultListCard(item, onOpen = { onOpenItem(item) }, modifier = cardModifier(index, item))
            }
        } }
        else -> androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val window = com.github.tvbox.osc.mobile.ui.adaptive.windowLayout()
            val contentWidth = (maxWidth - SafeSpace * 2).value.toInt()
            val columns = when {
                minOf(window.widthDp, window.heightDp) >= 600 ->
                    com.github.tvbox.osc.mobile.ui.adaptive.standardPosterColumns(contentWidth)
                window.widthDp >= 1000 -> 4
                isLandscape -> 3
                else -> 2
            }
            TvFastFocusScroll { LazyVerticalGrid(
                state = rememberLazyGridState(initialFirstVisibleItemIndex = restoreIndex.coerceAtLeast(0)),
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = SafeSpace, end = SafeSpace, top = 12.dp, bottom = 108.dp),
                horizontalArrangement = Arrangement.spacedBy(CardSpace),
                verticalArrangement = Arrangement.spacedBy(CardSpace),
                modifier = Modifier.fillMaxSize().then(if (tvFocusFirst) Modifier.focusGroup() else Modifier),
            ) {
                items(items.size, key = { items[it].sourceKey + ":" + items[it].id + ":" + it }) { index ->
                    val item = items[index]
                    ResultGridCard(item, onOpen = { onOpenItem(item) }, modifier = cardModifier(index, item))
                }
            } }
        }
    }
}

/** 海报占位：磨砂渐变 + 图标 + 片名，加载中/失败/无图都不再是纯白空白 */
@Composable
private fun PosterPlaceholder(name: String) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.16f),
                        scheme.surfaceVariant,
                        scheme.secondaryContainer.copy(alpha = 0.85f),
                    ),
                ),
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.Movie,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stripHtml(name),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 网格结果卡：图 0.75 + 50dp 文字，右上年份、底部备注渐变 */
@Composable
private fun ResultGridCard(
    item: VodItem,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .clickable(onClick = onOpen),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .tvImageFocusRing(RoundedCornerShape(8.dp), focused)
                .clip(RoundedCornerShape(8.dp))
                .background(scheme.surfaceVariant),
        ) {
            if (item.pic.isNotEmpty()) {
                SubcomposeAsyncImage(
                    model = rememberPicModel(item.pic),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { PosterPlaceholder(item.name) },
                    error = { PosterPlaceholder(item.name) },
                )
            } else {
                PosterPlaceholder(item.name)
            }
            if (item.year > 0) {
                // 年份纯文字（定版）：跟集数一样无黑框，白字+阴影，留 8dp 边距不贴边
                Text(
                    "${item.year}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.65f), blurRadius = 6f, offset = androidx.compose.ui.geometry.Offset(0f, 1f))),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp),
                )
            }
            if (item.note.isNotEmpty()) {
                // 集数/备注纯文字：无黑框，白字+阴影，右下留边距
                Text(
                    stripHtml(item.note),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.65f), blurRadius = 6f, offset = androidx.compose.ui.geometry.Offset(0f, 1f))),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 8.dp),
                )
            }
            if (item.isFolder) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(scheme.primary.copy(alpha = 0.9f))
                        .padding(4.dp),
                ) {
                    Icon(
                        Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.height(44.dp)) {
            Column {
                // 强制白字+浅灰说明，不吃 LocalContentColor 默认值
                Text(
                    stripHtml(item.name),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(
                    item.year.takeIf { it > 0 }?.toString(),
                    stripHtml(item.note).takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        sub,
                        fontSize = 11.5.sp,
                        color = Color(0xFFA7B0BE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

/** 列表结果卡：80x110 封面 + 标题/年份/备注 chip，两列排布 */
@Composable
private fun ResultListCard(
    item: VodItem,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = Color.Transparent, // 无灰色衬底：白框只圈封面图
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .tvFocusMemoryRegister()
            .onFocusChanged { focused = it.hasFocus }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(width = 80.dp, height = 110.dp)
                    .tvImageFocusRing(RoundedCornerShape(8.dp), focused)
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.surfaceVariant),
            ) {
                if (item.pic.isNotEmpty()) {
                    SubcomposeAsyncImage(
                        model = rememberPicModel(item.pic),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = { PosterPlaceholder(item.name) },
                        error = { PosterPlaceholder(item.name) },
                    )
                } else {
                    PosterPlaceholder(item.name)
                }
                if (item.isFolder) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(scheme.primary.copy(alpha = 0.9f))
                            .padding(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    stripHtml(item.name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.year > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("${item.year}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                if (item.note.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            stripHtml(item.note),
                            fontSize = 12.sp,
                            color = scheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

// ---- 搜索结果（横屏，上下布局）：顶部 80dp 站源 chips + 下方结果 ----

@Composable
private fun LandscapeResultsView(state: SearchUiState, vm: SearchViewModel, onOpenItem: (VodItem) -> Unit, tvFocusFirst: Boolean = false, forceSideBySide: Boolean = false, firstCardFocus: FocusRequester? = null, leftExitFocus: FocusRequester? = null, sourceFocus: FocusRequester? = null, restoreSourceKey: String = "", restoreSourceFocus: FocusRequester? = null, restoreItemKey: String = "", restorePosterFocus: FocusRequester? = null) {
    val scheme = MaterialTheme.colorScheme
    if (state.searching && state.aggregated.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = scheme.onSurfaceVariant)
        }
        return
    }
    if (state.tabs.isEmpty()) {
        EmptyResultsView("暂无搜索结果")
        return
    }
    val sideBySide = forceSideBySide || Hawk.get("mobile_search_side_by_side", false)
    if (sideBySide) {
        Row(Modifier.fillMaxSize()) {
            SourceRail(state, vm, modifier = Modifier.width(176.dp), leftExitFocus = leftExitFocus, entryFocus = sourceFocus, rightExitFocus = firstCardFocus, restoreSourceKey = restoreSourceKey, restoreSourceFocus = restoreSourceFocus)
            Box(Modifier.weight(1f)) { ResultsContent(state, vm, onOpenItem, isLandscape = true, tvFocusFirst = tvFocusFirst, firstCardFocus = firstCardFocus, leftExitFocus = sourceFocus ?: leftExitFocus, restoreItemKey = restoreItemKey, restorePosterFocus = restorePosterFocus) }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(80.dp)
                .background(scheme.surfaceVariant.copy(alpha = 0.2f)),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Source, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("站源", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text("${state.tabs.size}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            LazyRow(
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(CardSpace),
            ) {
                itemsIndexed(state.tabs) { index, (key, name) ->
                    val selected = state.selectedTab == index
                    val isAll = key == SearchViewModel.ALL_SOURCE
                    val entry = if (isAll) null else state.entryOf(key)
                    val loading = !isAll && entry?.loading == true
                    val count = if (isAll) state.aggregated.size else entry?.items?.size ?: 0
                    Row(
                        Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.3f),
                            )
                            .border(
                                if (selected) BorderStroke(2.dp, scheme.primary) else BorderStroke(0.dp, Color.Transparent),
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { vm.selectTab(index) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (isAll) {
                            Icon(
                                Icons.Outlined.Layers,
                                contentDescription = null,
                                tint = if (selected) scheme.onPrimaryContainer else scheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected || isAll) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (loading) {
                            Spacer(Modifier.width(8.dp))
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = scheme.primary)
                        } else if (count > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) scheme.onPrimaryContainer else scheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            ResultsContent(state, vm, onOpenItem, isLandscape = true, tvFocusFirst = tvFocusFirst)
        }
    }
}

// ---- 指定搜索源弹窗：自绘底部面板，0.78 屏高贴底 ----

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun SourceFilterSheet(
    state: SearchUiState,
    onDismiss: () -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onToggleSource: (String) -> Unit,
    onOnlyDefault: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val sheetHeight = configuration.screenHeightDp.dp * 0.78f
    var query by remember { mutableStateOf("") }
    val sources = remember(state.blockedSources) {
        ApiConfig.get().sourceBeanList.visibleSources().map { Triple(it.key, it.name, it.isSearchable()) }
    }
    val filtered = if (query.isBlank()) sources else sources.filter { it.second.contains(query, ignoreCase = true) }

    androidx.activity.compose.BackHandler(enabled = true) { onDismiss() }
    val sheetFirstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { sheetFirstFocus.requestFocus() } }

    // 半透明遮罩 + 贴底面板
    Box(
        Modifier
            .fillMaxSize()
            .focusProperties { canFocus = false }
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { onDismiss() },
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sheetHeight)
                .focusGroup()
                .focusProperties { exit = { androidx.compose.ui.focus.FocusRequester.Cancel } }
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Color(0xFF23233F))
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                ) { /* 拦截点击，不透传到遮罩 */ },
        ) {
            // 拖动指示条
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(scheme.onSurfaceVariant.copy(alpha = 0.3f)),
                )
            }
            // 标题栏
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "指定搜索源",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }
            Spacer(Modifier.height(8.dp))
            // 全选 / 全不选
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                OutlinedButton(onClick = onSelectAll, modifier = Modifier.weight(1f).focusRequester(sheetFirstFocus).tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f)) { Text("全选") }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = onDeselectAll, modifier = Modifier.weight(1f).tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f)) { Text("全不选") }
            }
            Spacer(Modifier.height(12.dp))
            // 源过滤输入框
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.13f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp).size(20.dp),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth()) {
                                Box(Modifier.fillMaxWidth().padding(end = if (query.isNotEmpty()) 32.dp else 0.dp)) { inner() }
                                if (query.isEmpty()) {
                                    Text(
                                        "请输入内容搜索",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    )
                                }
                                if (query.isNotEmpty()) {
                                    Icon(
                                        Icons.Outlined.Clear,
                                        contentDescription = "清空",
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(18.dp)
                                            .clickable { query = "" },
                                    )
                                }
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isEmpty()) "暂无站源" else "未找到匹配的站源",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                TvFastFocusScroll { LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(CardSpace),
                    verticalArrangement = Arrangement.spacedBy(CardSpace),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered.size, key = { filtered[it].first }) { index ->
                        val (key, name, searchable) = filtered[index]
                        val enabled = searchable && key !in state.blockedSources
                        Row(
                            Modifier
                                .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF171C24))
                                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .clickable(enabled = searchable) { onToggleSource(key) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CompactSwitch(
                                checked = enabled,
                                enabled = searchable,
                                onCheckedChange = { onToggleSource(key) },
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } }
            }
            // 底部：只搜默认源
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerHighest.copy(alpha = 0.3f))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("只搜默认源", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (state.onlyDefaultSource) {
                            "当前只搜索: " + (ApiConfig.get().homeSourceBean?.name ?: "默认源")
                        } else {
                            "打开后将只搜索首页选择的源，不建议开启"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                CompactSwitch(
                    checked = state.onlyDefaultSource,
                    onCheckedChange = onOnlyDefault,
                )
            }
        }
    }
}

/** 紧凑开关：36x20，M3 原生 Switch 无法缩小到该尺寸 */
@Composable
private fun CompactSwitch(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val track by animateColorAsState(
        if (checked) scheme.primary else scheme.surfaceVariant,
        animationSpec = tween(160),
        label = "switchTrack",
    )
    Box(
        Modifier
            .size(width = 36.dp, height = 20.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) track else Color.White.copy(alpha = 0.10f))
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(2.dp)
                .size(16.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(scheme.surface),
        )
    }
}
/** 去除 HTML 标签 */
private fun stripHtml(text: String): String = text.replace(Regex("<[^>]*>"), "")
