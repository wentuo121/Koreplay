package com.github.tvbox.osc.mobile.ui.home

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.github.tvbox.osc.mobile.ui.component.tvCenteredVerticalMove
import com.github.tvbox.osc.mobile.ui.component.scrollItemCentered
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.github.tvbox.osc.mobile.data.LocalScriptSourceStore
import com.github.tvbox.osc.mobile.data.SiteFilter
import com.github.tvbox.osc.mobile.data.SiteItem
import com.github.tvbox.osc.mobile.ui.component.rememberReorderableLazyListState
import com.github.tvbox.osc.mobile.ui.component.reorderDragHandle
import com.github.tvbox.osc.mobile.ui.wallpaper.BaseThemeOverlay
import com.orhanobut.hawk.Hawk

private const val KEY_GRID_MODE = "sourceDialogGridMode"
private const val KEY_TAG = "sourceDialogSelectedTag"

/** 站源弹窗：搜索 + TAG 归类 + 单列/双列切换；自定义本地站源额外支持管理排序、置顶与删除。 */
@Composable
fun SitePickerDialog(
    sites: List<SiteItem>,
    activeKey: String,
    canManage: Boolean = false,
    onPick: (String) -> Unit,
    onReorder: (List<String>) -> Unit = {},
    onPin: (String) -> Unit = {},
    onDelete: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    var gridMode by remember { mutableStateOf(Hawk.get<Boolean>(KEY_GRID_MODE, false)) }
    var manageMode by remember(canManage) { mutableStateOf(false) }
    var actionSite by remember { mutableStateOf<SiteItem?>(null) }
    var deletingSite by remember { mutableStateOf<SiteItem?>(null) }

    val tags = remember(sites) { SiteFilter.tags(sites) }
    // 标签记忆只在它存在于当前接口时才沿用；换接口后旧标签不在新接口里会过滤出
    // 0 个站源导致弹窗空白，此时回退"全部"
    var tag by remember(tags) {
        val saved = Hawk.get<String>(KEY_TAG, "").orEmpty()
        mutableStateOf(if (saved.isEmpty() || saved in tags) saved else "")
    }
    val shown = remember(sites, tag, keyword) { SiteFilter.apply(sites, tag, keyword) }
    val canDrag = manageMode && keyword.isBlank() && tag.isEmpty()
    val firstSiteKey = sites.firstOrNull()?.key.orEmpty()
    // 初始焦点先落当前站源行，落稳前顶部搜索框/按钮/TAG 不可聚焦：
    // 否则 Dialog 打开时默认焦点先进搜索框（还可能拉起输入法把面板顶上去），
    // 随后列表再抢焦，面板/列表上下跳一轮。落稳后顶部恢复可聚焦，上键照常去搜索。
    var initialFocusSettled by remember { mutableStateOf(false) }
    val headerFocus = Modifier.focusProperties { canFocus = initialFocusSettled }

    BaseThemeOverlay {
        val scheme = MaterialTheme.colorScheme
        // 不走平台默认宽：窗口尺寸固定，弹出首帧就是最终尺寸，背景海报不位移；
        // 面板尺寸恢复上游原布局（横屏 560dp 排三列 / 竖屏 360dp，高 520dp 按屏高收）。
        // 注意顺序：fillMaxWidth(0.94f) 直接跟 widthIn 时 fill 已把 min=max 钉死，
        // widthIn 的上限失效——上游靠平台默认宽兜底才没露馅，去掉平台宽后
        // 面板就撑成 94% 屏宽的大面板。中间加 wrapContentWidth 把约束松开，
        // widthIn 上限才真正生效，最终宽 = min(560/360dp, 94% 屏宽)。
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                color = scheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = if (com.github.tvbox.osc.mobile.ui.adaptive.windowLayout().landscape) 560.dp else 360.dp)
                    .fillMaxWidth()
                    .height(minOf(520.dp, com.github.tvbox.osc.mobile.ui.adaptive.adaptiveSheetHeight(0.82f, 0.86f))),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = keyword,
                            onValueChange = { keyword = it },
                            modifier = Modifier.weight(1f).then(headerFocus),
                            singleLine = true,
                            placeholder = {
                                Text("搜索源...", fontSize = 14.sp, color = scheme.onSurfaceVariant)
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = scheme.surfaceVariant,
                                unfocusedContainerColor = scheme.surfaceVariant,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = scheme.primary,
                                focusedTextColor = scheme.onSurface,
                                unfocusedTextColor = scheme.onSurface,
                            ),
                        )
                        if (!manageMode) {
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                modifier = headerFocus,
                                onClick = {
                                    gridMode = !gridMode
                                    Hawk.put(KEY_GRID_MODE, gridMode)
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = scheme.surfaceVariant,
                                    contentColor = scheme.primary,
                                ),
                            ) {
                                Icon(
                                    if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = if (gridMode) "切换单列" else "切换双列",
                                )
                            }
                        }
                        if (canManage) {
                            Spacer(Modifier.width(8.dp))
                            if (manageMode) {
                                Box(
                                    Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(scheme.primary)
                                        .clickable { manageMode = false }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = scheme.onPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "完成",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onPrimary,
                                        )
                                    }
                                }
                            } else {
                                IconButton(
                                    modifier = headerFocus,
                                    onClick = { manageMode = true },
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = scheme.surfaceVariant,
                                        contentColor = scheme.primary,
                                    ),
                                ) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "管理站源顺序与删除",
                                    )
                                }
                            }
                        }
                    }

                    if (tags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                TagChip(
                                    text = "全部",
                                    selected = tag.isEmpty(),
                                    canFocus = initialFocusSettled,
                                    onClick = {
                                        tag = ""
                                        Hawk.put(KEY_TAG, "")
                                    },
                                )
                            }
                            itemsIndexed(tags, key = { index, item -> "$item#$index" }) { _, item ->
                                TagChip(
                                    text = if (item == "ds" || item == "cat" || item == "hipy") item else "[$item]",
                                    selected = tag == item,
                                    canFocus = initialFocusSettled,
                                    onClick = {
                                        tag = item
                                        Hawk.put(KEY_TAG, item)
                                    },
                                )
                            }
                        }
                    }

                    if (manageMode) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (canDrag) {
                                    "按住右侧手柄拖动排序，点图标置顶或删除"
                                } else {
                                    "筛选中暂不支持拖动，仍可置顶或删除"
                                },
                                fontSize = 11.5.sp,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (!canDrag) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "清空筛选",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.primary,
                                    modifier = Modifier.clickable {
                                        keyword = ""
                                        tag = ""
                                        Hawk.put(KEY_TAG, "")
                                    },
                                )
                            }
                        }
                    } else if (canManage && shown.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "长按站源可快捷置顶或删除，点右上角进入排序管理",
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    when {
                        shown.isEmpty() -> {
                            // 没有行可落焦，直接放开顶部焦点，免得搜索框永远聚焦不了
                            LaunchedEffect(Unit) { initialFocusSettled = true }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (keyword.isBlank()) "暂无站源" else "未找到匹配的站源",
                                    fontSize = 14.sp,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }

                        manageMode -> ManageableSiteList(
                            sites = shown,
                            activeKey = activeKey,
                            firstSiteKey = firstSiteKey,
                            canDrag = canDrag,
                            onReorder = onReorder,
                            onPin = onPin,
                            onRequestDelete = { deletingSite = it },
                        )

                        gridMode -> SiteGrid(
                            sites = shown,
                            activeKey = activeKey,
                            canManage = canManage,
                            onPick = onPick,
                            onLongPress = { actionSite = it },
                            claimInitialFocus = !initialFocusSettled,
                            onInitialFocusSettled = { initialFocusSettled = true },
                        )

                        else -> SiteList(
                            sites = shown,
                            activeKey = activeKey,
                            canManage = canManage,
                            onPick = onPick,
                            onLongPress = { actionSite = it },
                            claimInitialFocus = !initialFocusSettled,
                            onInitialFocusSettled = { initialFocusSettled = true },
                        )
                    }
                }
            }
        }

        actionSite?.let { site ->
            val isFirst = site.key == firstSiteKey
            AlertDialog(
                onDismissRequest = { actionSite = null },
                containerColor = scheme.surface,
                title = {
                    Text(
                        text = site.name,
                        color = scheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!isFirst) {
                            SiteQuickActionRow(
                                icon = Icons.Rounded.VerticalAlignTop,
                                label = "置顶到首位",
                                tint = scheme.primary,
                                onClick = {
                                    actionSite = null
                                    onPin(site.key)
                                },
                            )
                        }
                        SiteQuickActionRow(
                            icon = Icons.Rounded.Tune,
                            label = "进入排序与管理",
                            tint = scheme.onSurface,
                            onClick = {
                                actionSite = null
                                keyword = ""
                                tag = ""
                                Hawk.put(KEY_TAG, "")
                                manageMode = true
                            },
                        )
                        HorizontalDivider(
                            color = scheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        SiteQuickActionRow(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "删除该站源",
                            tint = scheme.error,
                            onClick = {
                                actionSite = null
                                deletingSite = site
                            },
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { actionSite = null }) { Text("取消") }
                },
            )
        }

        deletingSite?.let { target ->
            val isLocalScript = remember(target.key) { LocalScriptSourceStore.isLocalScriptByKey(target.key) }
            val isActive = target.key == activeKey
            val detail = buildString {
                append("确定删除「${target.name}」吗？")
                if (isLocalScript) {
                    append("\n本地托管的脚本文件也会一并移除，此操作不可恢复。")
                } else {
                    append("\n此操作不可恢复。")
                }
                if (isActive && sites.size > 1) {
                    append("\n删除当前站源后，将自动切换到相邻站源。")
                }
            }
            AlertDialog(
                onDismissRequest = { deletingSite = null },
                containerColor = scheme.surface,
                title = { Text("删除自定义站源", color = scheme.onSurface) },
                text = { Text(detail, color = scheme.onSurfaceVariant, fontSize = 13.5.sp) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deletingSite = null
                            onDelete(target.key)
                        },
                    ) {
                        Text("删除", color = scheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingSite = null }) { Text("取消") }
                },
            )
        }
    }
}

@Composable
private fun SiteQuickActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(10.dp), scaleAmount = 1f, outlineInset = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.5.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SiteList(
    sites: List<SiteItem>,
    activeKey: String,
    canManage: Boolean,
    onPick: (String) -> Unit,
    onLongPress: (SiteItem) -> Unit,
    claimInitialFocus: Boolean = true,
    onInitialFocusSettled: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    // 初始滚动位直接落在当前站源上一行：首帧即终位，不再先画顶部再 scrollToItem 跳一下。
    // 当前源被保存的 TAG 过滤掉时落第一行，免得焦点请求打空、顶部又被锁住。
    val targetIndex = remember { sites.indexOfFirst { it.key == activeKey }.takeIf { it >= 0 } ?: 0 }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (targetIndex - 1).coerceAtLeast(0),
    )
    val rowRequesters = remember(sites.size) { List(sites.size) { androidx.compose.ui.focus.FocusRequester() } }
    LaunchedEffect(Unit) {
        if (!claimInitialFocus) return@LaunchedEffect
        withFrameNanos { }
        if (!runCatching { rowRequesters[targetIndex].requestFocus() }.getOrDefault(false)) {
            kotlinx.coroutines.delay(80)
            runCatching { rowRequesters[targetIndex].requestFocus() }
        }
        onInitialFocusSettled()
    }
    val listScope = rememberCoroutineScope()
    var pendingIndex by remember { mutableStateOf(-1) }
    fun moveList(from: Int, delta: Int): Boolean {
        val base = if (pendingIndex >= 0) pendingIndex else from
        val target = (base + delta).coerceIn(0, sites.lastIndex)
        if (target == base) return true
        pendingIndex = target
        listScope.launch {
            listState.scrollItemCentered(target)
            if (pendingIndex != target) return@launch
            if (!runCatching { rowRequesters[target].requestFocus() }.getOrDefault(false)) {
                kotlinx.coroutines.delay(60)
                // 期间用户已改向/上到顶部就别再抢焦回来，免得焦点上下跳
                if (pendingIndex == target) runCatching { rowRequesters[target].requestFocus() }
            }
            if (pendingIndex == target) pendingIndex = -1
        }
        return true
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(sites, key = { _, it -> it.key }) { index, site ->
            val selected = site.key == activeKey
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .focusRequester(rowRequesters[index])
                    .tvCenteredVerticalMove { delta -> moveList(index, delta) }
                    .tvFocusHighlight(RoundedCornerShape(8.dp), scaleAmount = 1f, outlineInset = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) scheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                    .combinedClickable(
                        onClick = { onPick(site.key) },
                        onLongClick = if (canManage) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPress(site)
                            }
                        } else null,
                    )
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = site.name,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) scheme.primary else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (selected && canManage) {
                            Spacer(Modifier.width(6.dp))
                            ActiveSiteBadge()
                        }
                    }
                    if (!site.searchable) {
                        Text(
                            text = "不可搜索",
                            fontSize = 11.5.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                if (!site.searchable) {
                    Icon(
                        Icons.Rounded.SearchOff,
                        contentDescription = "不可搜索",
                        tint = scheme.outline,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "使用中",
                        tint = scheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SiteGrid(
    sites: List<SiteItem>,
    activeKey: String,
    canManage: Boolean,
    onPick: (String) -> Unit,
    onLongPress: (SiteItem) -> Unit,
    claimInitialFocus: Boolean = true,
    onInitialFocusSettled: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val targetIndex = remember { sites.indexOfFirst { it.key == activeKey }.takeIf { it >= 0 } ?: 0 }
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (targetIndex - 1).coerceAtLeast(0),
    )
    val gridColumns = if (com.github.tvbox.osc.mobile.ui.adaptive.windowLayout().landscape) 3 else 2
    val cellRequesters = remember(sites.size) { List(sites.size) { androidx.compose.ui.focus.FocusRequester() } }
    LaunchedEffect(Unit) {
        if (!claimInitialFocus) return@LaunchedEffect
        withFrameNanos { }
        if (!runCatching { cellRequesters[targetIndex].requestFocus() }.getOrDefault(false)) {
            kotlinx.coroutines.delay(80)
            runCatching { cellRequesters[targetIndex].requestFocus() }
        }
        onInitialFocusSettled()
    }
    val gridScope = rememberCoroutineScope()
    var gridPendingIndex by remember { mutableStateOf(-1) }
    fun moveGrid(from: Int, delta: Int): Boolean {
        val base = if (gridPendingIndex >= 0) gridPendingIndex else from
        val target = (base + delta * gridColumns).coerceIn(0, sites.lastIndex)
        if (target == base) return true
        gridPendingIndex = target
        gridScope.launch {
            gridState.scrollItemCentered(target)
            if (gridPendingIndex != target) return@launch
            if (!runCatching { cellRequesters[target].requestFocus() }.getOrDefault(false)) {
                kotlinx.coroutines.delay(60)
                if (gridPendingIndex == target) runCatching { cellRequesters[target].requestFocus() }
            }
            if (gridPendingIndex == target) gridPendingIndex = -1
        }
        return true
    }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(gridColumns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        gridItemsIndexed(sites, key = { _, it -> it.key }) { index, site ->
            val selected = site.key == activeKey
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .focusRequester(cellRequesters[index])
                    .tvCenteredVerticalMove { delta -> moveGrid(index, delta) }
                    .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) scheme.primaryContainer.copy(alpha = 0.7f) else scheme.surfaceVariant.copy(alpha = 0.3f))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .combinedClickable(
                        onClick = { onPick(site.key) },
                        onLongClick = if (canManage) {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPress(site)
                            }
                        } else null,
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = site.name,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!site.searchable) {
                        Text(
                            text = "不可搜索",
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                if (!site.searchable) {
                    Icon(
                        Icons.Rounded.SearchOff,
                        contentDescription = "不可搜索",
                        tint = scheme.outline,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ManageableSiteList(
    sites: List<SiteItem>,
    activeKey: String,
    firstSiteKey: String,
    canDrag: Boolean,
    onReorder: (List<String>) -> Unit,
    onPin: (String) -> Unit,
    onRequestDelete: (SiteItem) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val initialIndex = remember { (sites.indexOfFirst { it.key == activeKey } - 1).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val reorderState = rememberReorderableLazyListState(
        listState = listState,
        items = sites,
        keyOf = { it.key },
        onCommit = { reordered -> onReorder(reordered.map { it.key }) },
    )
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(reorderState.workingItems, key = { it.key }) { site ->
            val selected = site.key == activeKey
            val dragging = reorderState.isDragging(site.key)
            val isFirst = site.key == firstSiteKey
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!dragging) Modifier.animateItem() else Modifier)
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        if (dragging) {
                            translationY = reorderState.dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    }
                    .height(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when {
                            dragging -> scheme.surfaceContainerHighest
                            selected -> scheme.primaryContainer.copy(alpha = 0.55f)
                            else -> scheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                    )
                    .then(
                        if (dragging || selected) {
                            Modifier.border(
                                width = if (dragging) 1.5.dp else 1.dp,
                                color = scheme.primary.copy(alpha = if (dragging) 0.85f else 0.45f),
                                shape = RoundedCornerShape(10.dp),
                            )
                        } else Modifier,
                    )
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = site.name,
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) scheme.primary else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (selected) {
                            Spacer(Modifier.width(6.dp))
                            ActiveSiteBadge()
                        }
                    }
                    if (!site.searchable) {
                        Text(
                            text = "不可搜索",
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                IconButton(
                    onClick = { onPin(site.key) },
                    enabled = !isFirst,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.VerticalAlignTop,
                        contentDescription = "置顶",
                        tint = if (isFirst) scheme.outline.copy(alpha = 0.35f) else scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { onRequestDelete(site) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = scheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 44.dp)
                        .reorderDragHandle(reorderState, site.key, enabled = canDrag),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.DragIndicator,
                        contentDescription = "拖动排序",
                        tint = if (canDrag) scheme.onSurfaceVariant else scheme.outline.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveSiteBadge() {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(scheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = "当前",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.primary,
        )
    }
}

@Composable
private fun TagChip(text: String, selected: Boolean, canFocus: Boolean = true, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .height(36.dp)
            .focusProperties { this.canFocus = canFocus }
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.5f))
            .then(
                if (selected) Modifier.border(1.5.dp, scheme.primary, RoundedCornerShape(16.dp)) else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
