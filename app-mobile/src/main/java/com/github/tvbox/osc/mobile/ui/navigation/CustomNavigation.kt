@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.github.tvbox.osc.mobile.ui.navigation

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.tvbox.osc.mobile.ui.theme.*
import com.github.tvbox.osc.mobile.ui.wallpaper.WallpaperStore
import com.github.tvbox.osc.mobile.ui.wallpaper.BaseThemeOverlay
import com.github.tvbox.osc.mobile.ui.wallpaper.isActive
import com.github.tvbox.osc.mobile.ui.wallpaper.useLightText
import coil3.compose.AsyncImage
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import com.github.tvbox.osc.mobile.ui.component.TvFocusMemory
import dev.chrisbanes.haze.HazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor

data class NavigationItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector = icon,
    val available: Boolean = true,
    val unavailableReason: String? = null,
    /** 用户选的图片图标，非空时优先于矢量图标 */
    val imageModel: Any? = null,
    val optional: Boolean = false,
    /** Some destinations open an existing secondary page instead of switching a main tab. */
    val action: NavQuickAction? = null,
)

fun libraryNavigationItems(): List<NavigationItem> = listOf(
    NavigationItem("history", "历史", Icons.Outlined.History, Icons.Rounded.History,
        optional = true, action = NavQuickAction.HISTORY),
    NavigationItem("favorites", "收藏", Icons.Outlined.StarBorder, Icons.Rounded.Star,
        optional = true, action = NavQuickAction.FAVORITES),
)

internal fun NavigationItem.isVisibleIn(config: NavigationConfig): Boolean =
    key == "home" || key == "settings" ||
        ((!optional || key in config.optionalItems) && key !in config.hidden)

/** 应用自定义简称与图标：模块图标借条目矢量，图片图标走本地文件，其余按内置名字解析 */
internal fun NavigationItem.withOverride(override: NavItemOverride?, pool: List<NavigationItem>, context: Context): NavigationItem {
    if (override == null) return this
    val label = override.label.takeIf { it.isNotBlank() } ?: this.label
    val ref = override.icon
    if (ref.isEmpty()) return copy(label = label)
    NavigationIconImages.fileOf(context, ref)?.let { return copy(label = label, imageModel = it) }
    if (NavigationIconImages.isModule(ref)) {
        val target = pool.firstOrNull { it.key == ref.removePrefix(NavigationIconImages.MODULE_PREFIX) }
        if (target != null) return copy(label = label, icon = target.icon, activeIcon = target.activeIcon, imageModel = null)
    }
    val icons = navigationIcons(ref) ?: return copy(label = label)
    return copy(label = label, icon = icons.first, activeIcon = icons.second, imageModel = null)
}

/** Shared by the shell and preview so enlarged fonts reserve the same space as the actual bar. */
@Composable
fun navigationBarHeight(config: NavigationConfig): Dp {
    val labelHeight = with(LocalDensity.current) { (config.labelSizeSp + 3).sp.toDp() }
    val content = if (config.labels == NavLabels.NEVER) config.iconSizeDp.dp
        else if (config.horizontalLabels) maxOf(config.iconSizeDp.dp, labelHeight)
        else config.iconSizeDp.dp + config.labelGapDp.dp + labelHeight
    return maxOf(48.dp, config.heightDp.dp, content + 20.dp + navMarkerSpace(config))
}

private fun navMarkerSpace(config: NavigationConfig): Dp {
    val thickness = when (config.indicator) { NavIndicator.LINE -> 3f; NavIndicator.DOT -> 4f; else -> return 0.dp }
    return (config.indicatorInsetDp + thickness + config.indicatorBorder * 2 - 2).coerceAtLeast(0f).dp
}

/** 主栏摆法：[direct] 直接显示，[overflow] 收进「更多」（按原顺序） */
internal data class NavPlan(val direct: List<String>, val overflow: List<String>) {
    val hasMore: Boolean get() = overflow.isNotEmpty()
}

/**
 * 决定哪些入口直接显示、哪些收进「更多」。纯函数，主栏、侧栏、设置页预览共用。
 *
 * - [slots] 是这条栏能放的按钮数（含「更多」那一格）：按屏幕空间算出来，再和用户设的上限取小。
 * - [pinned] 是用户手动放进「更多」的入口，一定在菜单里。
 * - 其余入口全部放得下（[slots] 格以内）就全部直接显示，没有「更多」。
 * - 放不下才把最后一格让给「更多」；「更多」占的就是一格，所以它至少装两个，
 *   不会出现「更多」里只有一个、而那一个本来就放得下的情况。
 */
internal fun planNavigation(keys: List<String>, pinned: Set<String>, slots: Int): NavPlan {
    val main = keys.filter { it !in pinned }
    val forced = keys.filter { it in pinned }
    val room = slots.coerceAtLeast(1)
    if (forced.isEmpty() && main.size <= room) return NavPlan(main, emptyList())
    // 要放「更多」：它占一格，其余格子按顺序放
    val directCount = (room - 1).coerceIn(minOf(1, main.size), main.size)
    return NavPlan(main.take(directCount), main.drop(directCount) + forced)
}

/** 「更多」菜单：收进去的可用入口，后面附上不可用的（灰着、带原因）；没有「更多」时为空 */
private fun menuOf(plan: NavPlan, eligible: List<NavigationItem>, available: List<NavigationItem>): List<NavigationItem> {
    if (!plan.hasMore) return emptyList()
    val byKey = eligible.associateBy { it.key }
    return plan.overflow.mapNotNull(byKey::get) + available.filter { !it.available }
}

@Composable
fun SharedNavigationBar(
    items: List<NavigationItem>,
    selectedKey: String,
    config: NavigationConfig,
    hazeState: HazeState,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    onQuickAction: (NavQuickAction) -> Unit = {},
    onEdit: () -> Unit = {},
    preview: Boolean = false,
    /**
     * 贴底外形时系统导航条的高度：底色一直铺到屏幕最底下（盖住手势条那一截），
     * 按钮仍然在上面那 [navigationBarHeight] 里，不会落进手势区。其它外形忽略。
     */
    dockedInset: Dp = 0.dp,
    /**
     * 贴底外形在宽屏变成侧栏时，底色要额外铺进的系统区域（状态栏、导航条、挖孔那一侧）：
     * 侧栏贴着屏幕边缘从顶到底一整条，和底部通栏同一个意思。其它外形忽略。
     */
    dockedRail: PaddingValues = PaddingValues(0.dp),
) {
    val height = navigationBarHeight(config)
    val palette = navigationPalette(config)
    val theme = LocalThemeConfig.current
    val haptics = LocalHapticFeedback.current
    val systemMotion = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val animate = theme.motion != MotionSpeed.OFF && config.motion != NavMotion.OFF && systemMotion > 0f
    val duration = when (config.motion) {
        NavMotion.OFF -> 0
        NavMotion.SOFT -> 360
        NavMotion.LIVELY -> 180
        NavMotion.STANDARD -> 260
        NavMotion.FOLLOW -> (260 * theme.motion.factor).toInt()
    }
    val context = LocalContext.current
    val available = remember(items, config.order, config.hidden, config.optionalItems, config.itemOverrides, context) {
        val positions = config.order.withIndex().associate { it.value to it.index }
        items.distinctBy { it.key }.filter { it.isVisibleIn(config) }
            .sortedBy { positions[it.key] ?: (config.order.size + items.indexOf(it)) }
            .map { item -> item.withOverride(config.itemOverrides[item.key], items, context) }
    }
    val choose: (String) -> Unit = { key ->
        if (!preview && config.haptics && theme.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val action = available.firstOrNull { it.key == key }?.action
        if (!preview && action != null) onQuickAction(action) else onSelect(key)
    }
    val quick: (NavQuickAction) -> Unit = { action ->
        if (!preview && config.haptics && theme.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onQuickAction(action)
    }
    var overflowOpen by remember { mutableStateOf(false) }
    val more = NavigationItem("__more", "更多", Icons.Rounded.MoreHoriz)
    val eligible = available.filter { it.available }
    val swipeItems = eligible.filter { it.action == null }
    val swipeThreshold = with(LocalDensity.current) { 40.dp.toPx() }
    val swipe: (Float) -> Unit = { distance ->
        val index = swipeItems.indexOfFirst { it.key == selectedKey }
        if (index >= 0 && abs(distance) > swipeThreshold) {
            val next = (index + if (distance < 0) 1 else -1).coerceIn(0, swipeItems.lastIndex)
            if (next != index) choose(swipeItems[next].key)
        }
    }
    val latestSwipe by rememberUpdatedState(swipe)
    val swipeModifier = if (config.swipeToSwitch) Modifier.pointerInput(selectedKey, swipeItems, vertical) {
        var dragged = 0f
        // Keep vertical drags available for scrolling a tall side rail on short landscape screens.
        detectHorizontalDragGestures(onDragStart = { dragged = 0f }, onDragEnd = { latestSwipe(dragged) }) { change, amount ->
            change.consume(); dragged += amount
        }
    } else Modifier
    val shape = navShape(config)

    if (vertical) {
        val railHeight = navigationBarHeight(config.copy(horizontalLabels = false))
        val railPadding = minOf(5.dp, ((config.railWidthDp.dp - 48.dp) / 2).coerceAtLeast(0.dp))
        // 侧栏可以滚动，不按空间收；只有用户设了上限或手动放进「更多」的才收
        val plan = planNavigation(eligible.map { it.key }, config.overflow, config.maxVisibleItems.takeIf { it > 0 } ?: Int.MAX_VALUE)
        val direct = plan.direct.mapNotNull { key -> eligible.firstOrNull { it.key == key } }
        val menu = menuOf(plan, eligible, available)
        val entries = if (plan.hasMore) direct + more else direct
        val selectedIndex = entries.indexOfFirst { it.key == selectedKey }.let { if (it < 0 && menu.any { e -> e.key == selectedKey }) entries.lastIndex else it }
        val lensY by androidx.compose.animation.core.animateDpAsState(
            5.dp + (railHeight + config.itemGapDp.dp) * selectedIndex.coerceAtLeast(0),
            if (animate) tween(duration) else snap(), label = "railLensY")
        val docked = config.layout == NavLayout.DOCKED
        val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
        val extraWidth = if (docked) dockedRail.calculateStartPadding(layoutDirection) + dockedRail.calculateEndPadding(layoutDirection) else 0.dp
        val outer = if (docked) modifier.fillMaxHeight().width(config.railWidthDp.dp + extraWidth) else modifier.width(config.railWidthDp.dp)
        Box(outer.then(swipeModifier)) {
            // 贴底 = 贴边：一整条直角侧栏，不再是悬在半空、上下都露底的一截
            NavGlassSurface(config, palette.glass, hazeState, palette.background, palette.gradientEnd,
                palette.border, palette.light, if (docked) RoundedCornerShape(0.dp) else shape, Modifier.matchParentSize())
            if (docked) {
                // 和内容之间一道发丝线，对应底部通栏的顶边
                Box(Modifier.align(if (config.railOnRight) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight().width(0.5.dp)
                    .background(if (palette.light) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)))
            }
            BoxWithConstraints(Modifier.fillMaxSize().then(if (docked) Modifier.padding(dockedRail) else Modifier)) {
            val railViewport = maxHeight
            Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            // 贴边侧栏比按钮高得多：按钮整组竖直居中；放不下时照常滚动
            Box(Modifier.fillMaxWidth().then(if (docked && railViewport != Dp.Infinity) Modifier.heightIn(min = railViewport) else Modifier),
                contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth()) {
            if (config.indicator == NavIndicator.LENS && selectedIndex >= 0) {
                val lensShape = RoundedCornerShape(config.cornerDp.dp.coerceAtLeast(8.dp))
                Box(Modifier.fillMaxWidth().offset(y = lensY).height(railHeight).padding(horizontal = railPadding)
                    .padding(config.indicatorInsetDp.dp).clip(lensShape)
                    .background(palette.indicator.copy(alpha = config.indicatorOpacity))
                    .border(config.indicatorBorder.dp, palette.indicator.copy(alpha = (config.indicatorOpacity + 0.12f).coerceAtMost(1f)), lensShape))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = railPadding, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(config.itemGapDp.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                entries.forEach { item ->
                    val isMore = item.key == more.key
                    Box {
                        NavButton(item, if (isMore) menu.any { it.key == selectedKey } else item.key == selectedKey,
                            config.copy(horizontalLabels = false, expandSelected = false), palette, animate, duration,
                            Modifier.fillMaxWidth().height(railHeight), sharedLens = config.indicator == NavIndicator.LENS, rail = true,
                            onClick = { if (isMore) overflowOpen = true else choose(item.key) },
                            onLongClick = onEdit)
                        if (isMore) NavigationOverflow(overflowOpen, menu, selectedKey, onDismiss = { overflowOpen = false },
                            onSelect = { overflowOpen = false; choose(it) })
                    }
                }
                if (config.layout == NavLayout.SPLIT) NavButton(quickItem(config.quickAction), false, config.copy(labels = NavLabels.NEVER),
                    palette, animate, duration, Modifier.fillMaxWidth().height(railHeight), rail = true,
                    onClick = { quick(config.quickAction) }, onLongClick = onEdit)
            }
            }
            }
            }
            }
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minimum = if (config.layout == NavLayout.SPLIT) height + 64.dp else 56.dp
        val margin = if (config.layout == NavLayout.DOCKED) 0.dp else minOf(config.sideMarginDp.dp, ((maxWidth - minimum) / 2).coerceAtLeast(0.dp))
        val availableWidth = (maxWidth - margin * 2).coerceAtLeast(0.dp)
        val width = if (config.layout == NavLayout.DOCKED) availableWidth else
            (minOf(availableWidth, config.maxWidthDp.dp) * (config.widthPercent / 100f)).coerceIn(minOf(minimum, availableWidth), availableWidth)
        val showSplit = config.layout == NavLayout.SPLIT && width >= height + 64.dp
        val splitWidth = if (showSplit) height + 8.dp else 0.dp
        val mainWidth = (width - splitWidth).coerceAtLeast(48.dp)
        val expansion = if (config.expandSelected && config.horizontalLabels) 0.75f else 0f
        // 每项最低 40dp：和经典底栏一样能把 7 项塞进 360dp 的手机，再挤才收进“更多”
        val itemUnit = 40f
        val capacity = floor((mainWidth.value - 8f + config.itemGapDp - itemUnit * expansion) / (itemUnit + config.itemGapDp)).toInt().coerceAtLeast(1)
        // 一格放得下的就直接放：「更多」只在真能省出位置时出现（见 planNavigation）
        val slots = if (config.maxVisibleItems > 0) minOf(capacity, config.maxVisibleItems) else capacity
        val plan = planNavigation(eligible.map { it.key }, config.overflow, slots)
        val direct = plan.direct.mapNotNull { key -> eligible.firstOrNull { it.key == key } }
        val menu = menuOf(plan, eligible, available)
        val entries = if (plan.hasMore) direct + more else direct
        // 靠左、靠右时栏宽收到内容宽度
        val naturalWidth = 44.dp * entries.size + config.itemGapDp.dp * (entries.size - 1).coerceAtLeast(0) + 8.dp
        val rowWidth = if (config.layout != NavLayout.DOCKED && config.alignment != NavAlignment.CENTER && config.widthPercent >= 100) {
            minOf(width, naturalWidth)
        } else {
            width
        }
        val expandedIndex = entries.indexOfFirst { it.key == selectedKey }.takeIf { it >= 0 }
        val animatedWeights = entries.indices.map { index ->
            val weight by animateFloatAsState(if (config.expandSelected && config.horizontalLabels && index == expandedIndex) 1.75f else 1f,
                if (animate) tween(duration) else snap(), label = "navigationItemWidth")
            weight
        }
        // Rapid selections can overlap easing curves. Keep their total expansion within the capacity budget.
        val animatedExpansion = animatedWeights.sum() - animatedWeights.size
        val expansionScale = if (animatedExpansion > 0f) minOf(1f, expansion / animatedExpansion) else 0f
        val weights = animatedWeights.map { 1f + (it - 1f) * expansionScale }
        val alignment = when (config.alignment) { NavAlignment.START -> Alignment.CenterStart; NavAlignment.END -> Alignment.CenterEnd; NavAlignment.CENTER -> Alignment.Center }
        val extend = if (config.layout == NavLayout.DOCKED) dockedInset else 0.dp
        Row(Modifier.align(alignment).padding(horizontal = margin).width(rowWidth).height(height + extend).then(swipeModifier),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val segmentation = if (config.layout == NavLayout.ISLANDS) Modifier.clip(IslandsShape(weights, config.itemGapDp.dp, config.cornerDp.dp)) else Modifier
                NavGlassSurface(config, palette.glass, hazeState, palette.background, palette.gradientEnd,
                    palette.border, palette.light, shape, Modifier.matchParentSize().then(segmentation), segmented = config.layout == NavLayout.ISLANDS)
                val selectedIndex = entries.indexOfFirst { it.key == selectedKey }.let { if (it < 0 && menu.any { e -> e.key == selectedKey }) entries.lastIndex else it }
                if (config.indicator == NavIndicator.LENS && selectedIndex >= 0 && config.layout != NavLayout.ISLANDS) {
                    SlidingLens(selectedIndex, weights, config, palette, animate, duration, Modifier.matchParentSize().padding(bottom = extend))
                }
                val innerVerticalPadding = ((height - 48.dp) / 2).coerceIn(0.dp, 4.dp)
                Row(Modifier.fillMaxSize().padding(bottom = extend).padding(horizontal = if (config.layout == NavLayout.ISLANDS) 0.dp else 4.dp,
                    vertical = if (config.layout == NavLayout.ISLANDS) 0.dp else innerVerticalPadding),
                    horizontalArrangement = Arrangement.spacedBy(config.itemGapDp.dp)) {
                    entries.forEachIndexed { index, item ->
                        val isMore = item.key == more.key
                        Box(Modifier.weight(weights[index]).fillMaxHeight()) {
                            NavButton(item, index == selectedIndex, config, palette, animate, duration,
                                Modifier.fillMaxSize(), sharedLens = config.indicator == NavIndicator.LENS && config.layout != NavLayout.ISLANDS,
                                onClick = { if (isMore) overflowOpen = true else choose(item.key) },
                                onLongClick = onEdit)
                            if (isMore) NavigationOverflow(overflowOpen, menu, selectedKey, onDismiss = { overflowOpen = false },
                                onSelect = { overflowOpen = false; choose(it) },
                                quickAction = config.quickAction.takeIf { config.layout == NavLayout.SPLIT && !showSplit },
                                onQuickAction = { overflowOpen = false; quick(it) })
                        }
                    }
                }
            }
            if (showSplit) {
                Box(Modifier.size(height)) {
                    NavGlassSurface(config, palette.glass, hazeState, palette.background, palette.gradientEnd, palette.border,
                        palette.light, RoundedCornerShape(50), Modifier.matchParentSize())
                    NavButton(quickItem(config.quickAction), false, config.copy(labels = NavLabels.NEVER), palette, animate, duration,
                        Modifier.fillMaxSize(), onClick = { quick(config.quickAction) }, onLongClick = onEdit)
                }
            }
        }
    }
}

private data class NavPalette(val background: Color, val gradientEnd: Color, val selected: Color, val inactive: Color,
    val selectedLabel: Color, val label: Color, val indicator: Color, val border: Color, val glass: NavGlass, val light: Boolean,
    val selectedProtection: Color, val inactiveProtection: Color)

@Composable
private fun navigationPalette(config: NavigationConfig): NavPalette {
    // 壁纸模式下页面配色的 surface / background 是透明的（好透出壁纸）。导航栏盖在内容上面，
    // 拿透明色当底色，「纯色」也会变成全透明，下面滚过去的海报全透上来，所以这里用原主题配色
    val scheme = com.github.tvbox.osc.mobile.ui.wallpaper.LocalWallpaperBaseScheme.current ?: MaterialTheme.colorScheme
    val theme = LocalThemeConfig.current
    val wallpaper by WallpaperStore.state.collectAsStateWithLifecycle()
    val dark = theme.isDark()
    val colors = if (dark) config.darkColors else config.lightColors
    val glass = if (dark) config.darkGlass ?: config.glass else config.glass
    val wallpaperLight = wallpaper.isActive && wallpaper.useLightText
    val base = when (config.colorMode) {
        NavColorMode.THEME -> scheme.surface
        NavColorMode.WALLPAPER -> if (wallpaper.isActive) { if (wallpaperLight) Color(0xFFF0F1F4) else Color(0xFF1B1D23) } else scheme.surface
        NavColorMode.CUSTOM -> colors.background?.let(::Color) ?: scheme.surface
    }
    val light = base.luminance() > 0.45f
    return remember(config, scheme, base, colors, glass, light) {
    val readable = if (light) Color(0xFF1B1D23) else Color(0xFFF6F7FA)
    fun pick(value: Int?, fallback: Color) = if (config.colorMode == NavColorMode.CUSTOM) value?.let(::Color) ?: fallback else fallback
    val gradientEnd = pick(colors.gradientEnd, scheme.primaryContainer)
    val requestedSelected = pick(colors.selected, scheme.primary)
    val requestedInactive = pick(colors.inactive, readable.copy(alpha = 0.68f))
    val indicator = pick(colors.indicator, requestedSelected)
    // The captured wallpaper is dynamic. Bound its possible brightness instead of claiming to sample its pixels.
    val backgrounds = when (config.material) {
        NavMaterial.SOLID -> listOf(base.compositeOver(scheme.background))
        NavMaterial.GRADIENT -> (0..4).map { lerp(base, gradientEnd, it / 4f).compositeOver(scheme.background) }
        else -> {
            val tintAlpha = (1f - glass.transmission * (1f - glass.tintStrength)).coerceIn(0f, 1f)
            val tint = base.copy(alpha = tintAlpha)
            ((0..8).map { step -> Color(step / 8f, step / 8f, step / 8f) } + scheme.background).flatMap { backdrop ->
                val composite = tint.compositeOver(backdrop)
                if (config.material == NavMaterial.TRANSLUCENT) listOf(composite) else listOf(composite,
                    Color.White.copy(alpha = glass.highlight * 0.22f).compositeOver(composite),
                    Color.Black.copy(alpha = glass.innerShadow * 0.22f).compositeOver(composite))
            }
        }
    }
    val selectedBackgrounds = if (config.indicator != NavIndicator.NONE)
        backgrounds + backgrounds.map { indicator.copy(alpha = config.indicatorOpacity).compositeOver(it) } else backgrounds
    val active = resolveForeground(requestedSelected, pick(colors.selectedLabel, requestedSelected), selectedBackgrounds, config.autoContrast, light)
    val idle = resolveForeground(requestedInactive, pick(colors.label, requestedInactive), backgrounds, config.autoContrast, light)
    NavPalette(base, gradientEnd, active.icon, idle.icon, active.label, idle.label,
        indicator, pick(colors.border, if (light) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f)),
        glass, light, active.protection, idle.protection)
    }
}

private data class ReadableForeground(val icon: Color, val label: Color, val protection: Color)

private fun contrastRatio(foreground: Color, background: Color): Float {
    val visible = foreground.compositeOver(background).luminance()
    val backdrop = background.luminance()
    return (maxOf(visible, backdrop) + 0.05f) / (minOf(visible, backdrop) + 0.05f)
}

/** Retain authored hues where possible; a small local surface handles incompatible background ranges. */
private fun resolveForeground(icon: Color, label: Color, backgrounds: List<Color>, enabled: Boolean, light: Boolean): ReadableForeground {
    if (!enabled) return ReadableForeground(icon, label, Color.Transparent)
    fun adjust(color: Color, threshold: Float, surfaces: List<Color>): Color? {
        if (surfaces.all { contrastRatio(color, it) >= threshold }) return color
        for (step in 1..20) {
            for (target in listOf(if (light) Color.Black else Color.White, if (light) Color.White else Color.Black)) {
                val candidate = lerp(color, target, step / 20f)
                if (surfaces.all { contrastRatio(candidate, it) >= threshold }) return candidate
            }
        }
        return null
    }
    val protectiveSurface = if (light) Color.White else Color.Black
    for (opacity in listOf(0f, 0.12f, 0.24f, 0.36f, 0.48f, 0.60f)) {
        val protection = protectiveSurface.copy(alpha = opacity)
        val surfaces = backgrounds.map { protection.compositeOver(it) }
        val adjustedIcon = adjust(icon, 3f, surfaces)
        val adjustedLabel = adjust(label, 4.5f, surfaces)
        if (adjustedIcon != null && adjustedLabel != null) return ReadableForeground(adjustedIcon, adjustedLabel, protection)
    }
    // Opaque local fallback is bounded to the glyph area, never the entire navigation background.
    val fallback = if (light) Color.Black else Color.White
    return ReadableForeground(fallback, fallback, protectiveSurface.copy(alpha = 0.85f))
}

private fun navShape(config: NavigationConfig): RoundedCornerShape = when (config.layout) {
    NavLayout.CAPSULE, NavLayout.SPLIT -> RoundedCornerShape(50)
    NavLayout.DOCKED -> RoundedCornerShape(topStart = config.cornerDp.dp, topEnd = config.cornerDp.dp)
    else -> RoundedCornerShape(config.cornerDp.dp)
}

@Composable
private fun NavButton(item: NavigationItem, selected: Boolean, config: NavigationConfig, palette: NavPalette,
    animate: Boolean, duration: Int, modifier: Modifier, sharedLens: Boolean = false, rail: Boolean = false, onClick: () -> Unit, onLongClick: () -> Unit) {
    val focusManager = LocalFocusManager.current
    val navScope = rememberCoroutineScope()
    val iconColor by animateColorAsState(if (selected) palette.selected else palette.inactive,
        animationSpec = if (animate) tween(duration) else snap(), label = "navIconColor")
    val labelColor by animateColorAsState(if (selected) palette.selectedLabel else palette.label,
        animationSpec = if (animate) tween(duration) else snap(), label = "navLabelColor")
    val scale by animateFloatAsState(if (!config.animateIcons || !animate || selected) 1f else 0.93f,
        animationSpec = if (animate) tween(duration) else snap(), label = "navIconScale")
    val showLabel = config.labels == NavLabels.ALWAYS || config.labels == NavLabels.SELECTED && selected
    val icon = when (config.iconStyle) { NavIconStyle.ADAPTIVE -> if (selected) item.activeIcon else item.icon; NavIconStyle.FILLED -> item.activeIcon; NavIconStyle.OUTLINED -> item.icon }
    val innerShape = RoundedCornerShape(config.cornerDp.dp.coerceAtLeast(8.dp))
    val islandBorder = if (config.layout == NavLayout.ISLANDS && config.borderWidthDp > 0f)
        Modifier.border(config.borderWidthDp.dp, palette.border, innerShape) else Modifier
    Box(modifier.tvFocusHighlight(innerShape)
        .onPreviewKeyEvent { event ->
            // TV：底部导航按上回内容区，侧栏按左右进内容区（焦点搜索常被悬浮栏挡住）
            if (event.type != KeyEventType.KeyDown) false else when {
                !rail && event.key == Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                rail && !config.railOnRight && event.key == Key.DirectionRight -> focusManager.moveFocus(FocusDirection.Right)
                rail && config.railOnRight && event.key == Key.DirectionLeft -> focusManager.moveFocus(FocusDirection.Left)
                else -> false
            }
        }
        .clip(innerShape).then(islandBorder).semantics { this.selected = selected; contentDescription = item.label }
        .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab,
            onClick = onClick, onLongClickLabel = "自定义导航栏", onLongClick = onLongClick), contentAlignment = Alignment.Center) {
        if (selected && !sharedLens && config.indicator != NavIndicator.NONE) {
            val indicatorFill = palette.indicator.copy(alpha = config.indicatorOpacity)
            val indicatorStroke = palette.indicator.copy(alpha = (config.indicatorOpacity + 0.12f).coerceAtMost(1f))
            when (config.indicator) {
                NavIndicator.LINE -> Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (2 + config.indicatorInsetDp).dp)
                    .width((config.iconSizeDp + 12 - config.indicatorInsetDp * 2).coerceAtLeast(4).dp)
                    .height((3f + config.indicatorBorder * 2).dp).clip(CircleShape)
                    .background(indicatorFill).border(config.indicatorBorder.dp, indicatorStroke, CircleShape))
                NavIndicator.DOT -> Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (2 + config.indicatorInsetDp).dp)
                    .size((4f + config.indicatorBorder * 2).dp).clip(CircleShape)
                    .background(indicatorFill).border(config.indicatorBorder.dp, indicatorStroke, CircleShape))
                NavIndicator.CIRCLE -> BoxWithConstraints(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                    val diameter = (minOf(maxWidth, maxHeight) - config.indicatorInsetDp.dp * 2).coerceAtLeast(4.dp)
                    Box(Modifier.size(diameter).clip(CircleShape).background(indicatorFill)
                        .border(config.indicatorBorder.dp, indicatorStroke, CircleShape))
                }
                else -> {
                    Box(Modifier.matchParentSize().padding(config.indicatorInsetDp.dp).clip(innerShape)
                        .background(indicatorFill).border(config.indicatorBorder.dp, indicatorStroke, innerShape))
                }
            }
        }
        val protection = if (selected) palette.selectedProtection else palette.inactiveProtection
        val contentModifier = Modifier.padding(horizontal = 3.dp).padding(bottom = navMarkerSpace(config))
            .clip(RoundedCornerShape(8.dp)).background(protection)
            .padding(horizontal = if (protection.alpha > 0f) 3.dp else 0.dp, vertical = if (protection.alpha > 0f) 2.dp else 0.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
        val iconContent: @Composable () -> Unit = {
            val model = item.imageModel
            if (model != null) {
                AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.size(config.iconSizeDp.dp))
            } else {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(config.iconSizeDp.dp))
            }
        }
        val textContent: @Composable () -> Unit = {
            if (showLabel) Text(item.label, color = labelColor, fontSize = config.labelSizeSp.sp, lineHeight = (config.labelSizeSp + 3).sp,
                fontWeight = if (selected && config.boldSelected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (config.horizontalLabels) Row(contentModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            iconContent(); if (showLabel) Spacer(Modifier.width(config.labelGapDp.dp)); textContent()
        } else Column(contentModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            iconContent(); if (showLabel) Spacer(Modifier.height(config.labelGapDp.dp)); textContent()
        }
    }
}

@Composable
private fun SlidingLens(selectedIndex: Int, weights: List<Float>, config: NavigationConfig, palette: NavPalette,
    animate: Boolean, duration: Int, modifier: Modifier) {
    BoxWithConstraints(modifier.padding(4.dp)) {
        val gaps = config.itemGapDp.dp * (weights.size - 1)
        val unit = (maxWidth - gaps) / weights.sum()
        val targetX = unit * weights.take(selectedIndex).sum() + config.itemGapDp.dp * selectedIndex
        val targetWidth = unit * weights[selectedIndex]
        val x by androidx.compose.animation.core.animateDpAsState(targetX, if (animate) tween(duration) else snap(), label = "navLensX")
        val width by androidx.compose.animation.core.animateDpAsState(targetWidth, if (animate) tween(duration) else snap(), label = "navLensWidth")
        val shape = RoundedCornerShape(config.cornerDp.dp.coerceAtLeast(8.dp))
        Box(Modifier.offset(x = x).width(width).fillMaxHeight().padding(config.indicatorInsetDp.dp)
            .clip(shape).background(palette.indicator.copy(alpha = config.indicatorOpacity))
            .border(config.indicatorBorder.dp, palette.indicator.copy(alpha = (config.indicatorOpacity + 0.12f).coerceAtMost(1f)), shape))
    }
}

@Composable
private fun NavigationOverflow(expanded: Boolean, items: List<NavigationItem>, selectedKey: String,
    onDismiss: () -> Unit, onSelect: (String) -> Unit,
    quickAction: NavQuickAction? = null, onQuickAction: (NavQuickAction) -> Unit = {}) {
    // Wallpaper content deliberately has transparent surfaces; popup menus need the base theme.
    BaseThemeOverlay {
        DropdownMenu(expanded, onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.heightIn(max = 420.dp)) {
            items.forEach { item ->
                DropdownMenuItem(text = { Column { Text(item.label, fontWeight = if (item.key == selectedKey) FontWeight.Bold else FontWeight.Normal)
                    if (!item.available) Text(item.unavailableReason ?: "暂不可用", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                    leadingIcon = {
                        val model = item.imageModel
                        if (model != null) {
                            AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Fit,
                                modifier = Modifier.size(24.dp))
                        } else {
                            Icon(if (item.key == selectedKey) item.activeIcon else item.icon, contentDescription = null)
                        }
                    },
                    enabled = item.available, onClick = { onSelect(item.key) })
            }
            quickAction?.let { action ->
                DropdownMenuItem(text = { Text(action.label) }, leadingIcon = { Icon(quickItem(action).icon, null) }, onClick = { onQuickAction(action) })
            }
        }
    }
}

private class IslandsShape(private val weights: List<Float>, private val gap: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val path = Path()
        val unit = (size.width - gap.toPx() * (weights.size - 1)).coerceAtLeast(0f) / weights.sum()
        var x = 0f
        weights.forEach { weight ->
            val width = unit * weight
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - x - width else x
            val radius = minOf(corner.toPx(), width / 2f, size.height / 2f)
            path.addRoundRect(RoundRect(Rect(left, 0f, left + width, size.height), CornerRadius(radius)))
            x += width + gap.toPx()
        }
        Outline.Generic(path)
    }
}

private fun quickItem(action: NavQuickAction): NavigationItem = NavigationItem("__quick", action.label, when (action) {
    NavQuickAction.SEARCH -> Icons.Rounded.Search; NavQuickAction.HISTORY -> Icons.Rounded.History
    NavQuickAction.FAVORITES -> Icons.Rounded.Favorite; NavQuickAction.PUSH -> Icons.Rounded.Send
})

private fun navigationIcons(key: String): Pair<ImageVector, ImageVector>? = when (key) {
    "home" -> Icons.Outlined.Home to Icons.Rounded.Home
    "tv" -> Icons.Outlined.LiveTv to Icons.Rounded.LiveTv
    "movie" -> Icons.Outlined.Movie to Icons.Rounded.Movie
    "star" -> Icons.Outlined.StarBorder to Icons.Rounded.Star
    "calendar" -> Icons.Outlined.CalendarMonth to Icons.Rounded.CalendarMonth
    "settings" -> Icons.Outlined.Settings to Icons.Rounded.Settings
    "search" -> Icons.Outlined.Search to Icons.Rounded.Search
    "history" -> Icons.Outlined.History to Icons.Rounded.History
    "favorite" -> Icons.Outlined.FavoriteBorder to Icons.Rounded.Favorite
    "play" -> Icons.Outlined.PlayCircleOutline to Icons.Rounded.PlayCircle
    else -> null
}

/**
 * TV 顶部导航（方案C 蜂蜜骨架）：一行摆在内容上方，左 FeiPlay 字标、中 tab 胶囊、右时钟。
 * 现有 tab 一个不少（含扩展 tab），历史/收藏/搜索在 TV 上固定进导航行；
 * 不可用的入口（无短剧站源、未启用的扩展）与经典底栏一致不直接显示。
 * 焦点：左右在行内走（两端停住不外溢），下键进内容区，上键停住；
 * 进程内首次出现时入口焦点落在当前 tab，之后返回页面靠 TvFocusMemory 恢复，不再抢。
 */
private object TvTopNavInitialFocus {
    var claimed = false
    /**
     * 待恢复焦点的导航按钮（历史/收藏/设置返回等）。
     * 必须是 snapshot state：设置返回首页时主壳一直可见、按钮不重组，
     * 普通 var 没人感知，待恢复焦点永远不执行，整页无焦点遥控全没反应。
     */
    var pendingKey: String? by mutableStateOf(null)
    /** 点导航切 tab 的时刻：短窗内首页海报墙/分类行不做返回恢复，
     *  焦点先停导航项、再由导航下键/页面自己落内容，不跳首页首海报 */
    var navEntryAt: Long = 0L
}

/** 点导航切 tab 时登记（TV）：抑制首页返回恢复抢焦 */
fun markTvNavEntry() { TvTopNavInitialFocus.navEntryAt = System.currentTimeMillis() }

/** 首页返回恢复是否该让路：有待恢复导航项，或刚点导航切过来 */
fun tvNavSuppressesHomeRestore(): Boolean =
    TvTopNavInitialFocus.pendingKey != null ||
        System.currentTimeMillis() - TvTopNavInitialFocus.navEntryAt < 900

/** 从历史/收藏等二级页返回时，焦点落回对应导航项（历史回历史，不回首页/推荐） */
fun requestTvNavFocus(key: String) {
    TvTopNavInitialFocus.pendingKey = "tv-nav:$key"
}

/** 导航行当前可见时立刻把焦点给对应导航项（直播空状态上键回「直播」）；落不上再走待恢复 */
fun requestTvNavFocusNow(key: String) {
    val memoryKey = "tv-nav:$key"
    val requester = TvFocusMemory.requesters[memoryKey]
    if (requester == null || !runCatching { requester.requestFocus() }.getOrDefault(false)) {
        TvTopNavInitialFocus.pendingKey = memoryKey
    }
}

/** 有待恢复的导航焦点（历史/收藏返回等）：内容页的返回落焦要让路给它 */
fun hasPendingTvNavFocus(): Boolean = TvTopNavInitialFocus.pendingKey != null

/** 进直播全屏等场景作废待恢复：导航行被隐藏时按钮销毁记下的 pending，
 *  退全屏导航重现会把焦点从当前频道行抢回导航，必须在进全屏时清掉 */
fun clearPendingTvNavFocus() { TvTopNavInitialFocus.pendingKey = null }

/** U6 书法挑尾字标（Koh 选定）：衬线斜体 Fei 白 / Play 浅蓝，
 *  下划线左粗右细金色一挑上扬，青色副线托右半。仅左上角，其他不动。 */
@Composable
private fun FeiPlayWordmarkU6() {
    // 宽 96dp 装不下 25sp 衬线斜体 FeiPlay，真机尾字 y 被切（只剩 FeiPla）：
    // 放宽到 120dp 并关软换行/溢出裁切，斜体挑尾完整露出；下划线仍按原长 104dp，
    // 不跟着拉长变形。导航行其余槽位等宽均分，字标多占的 24dp 不挤 tab。
    Box(Modifier.width(120.dp).height(40.dp)) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White)) { append("Fei") }
                withStyle(SpanStyle(color = Color(0xFF8EC9E8))) { append("Play") }
            },
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Bold,
            fontSize = 25.sp,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Visible,
            modifier = Modifier.align(Alignment.TopStart).padding(end = 8.dp),
        )
        Canvas(Modifier.width(104.dp).height(12.dp).align(Alignment.BottomStart)) {
            val w = size.width; val h = size.height
            // 青色副线：托右半，略低于主线
            val sub = Path().apply {
                moveTo(w * 0.42f, h * 0.82f)
                quadraticBezierTo(w * 0.72f, h * 0.95f, w * 0.98f, h * 0.30f)
            }
            drawPath(sub, Color(0xFF35C4DC), style = Stroke(width = h * 0.14f, cap = StrokeCap.Round))
            // 金色主线：左粗右细一挑，尾上扬（填充形实现粗细渐变）
            val main = Path().apply {
                moveTo(w * 0.01f, h * 0.55f)
                quadraticBezierTo(w * 0.45f, h * 0.92f, w * 1.0f, h * 0.05f)
                quadraticBezierTo(w * 0.48f, h * 0.62f, w * 0.02f, h * 0.88f)
                close()
            }
            drawPath(main, Color(0xFFF5A623))
        }
    }
}

@Composable
fun TvTopNavigationBar(
    items: List<NavigationItem>,
    selectedKey: String,
    config: NavigationConfig,
    onSelect: (String) -> Unit,
    onQuickAction: (NavQuickAction) -> Unit = {},
    onEdit: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val entries = remember(items, config.order, config.hidden, config.optionalItems, config.itemOverrides, context) {
        val positions = config.order.withIndex().associate { it.value to it.index }
        val forced = setOf("home", "settings", "history", "favorites")
        val visible = items.distinctBy { it.key }
            .filter { it.available && (it.key in forced || it.isVisibleIn(config)) }
            .map { item ->
                val renamed = if (item.key == "channel") item.copy(label = "直播") else item
                renamed.withOverride(config.itemOverrides[item.key], items, context)
            }
        val search = NavigationItem("__search", "搜索", Icons.Rounded.Search, Icons.Rounded.Search,
            action = NavQuickAction.SEARCH)
        val all = visible + search
        if (config.order.isNotEmpty()) {
            // 用户排过序就听用户的；搜索没排过，落在收藏之后、设置之前
            all.sortedBy { item ->
                positions[item.key]?.toFloat() ?: when (item.key) {
                    "__search" -> (positions["settings"] ?: config.order.size) - 0.5f
                    else -> config.order.size + items.indexOfFirst { it.key == item.key }.toFloat()
                }
            }
        } else {
            // 蜂蜜式默认序：首页/直播/短剧/扩展（追剧等）/历史/收藏/搜索/设置
            fun rank(key: String) = when (key) {
                "home" -> 0; "channel" -> 1; "shortDrama" -> 2
                "history" -> 4; "favorites" -> 5; "__search" -> 6; "settings" -> 7
                else -> 3
            }
            all.sortedBy { rank(it.key) }
        }
    }
    val requesters = remember(entries.map { it.key }) { entries.map { FocusRequester() } }
    // 首次启动焦点定位「首页」导航（Koh 定版）：走待恢复守卫落稳，
    // 同时抑制首页海报墙/分类行恢复抢焦；原版按 selectedKey 延迟请求一次，
    // 成功即收工，随后被首页内容恢复抢走，启动落点不在导航。
    // 只认领一次：之后切页/返回靠各自落点，不再抢回首页。
    LaunchedEffect(entries.map { it.key }) {
        if (TvTopNavInitialFocus.claimed) return@LaunchedEffect
        if (entries.none { it.key == "home" }) return@LaunchedEffect
        TvTopNavInitialFocus.claimed = true
        markTvNavEntry()
        requestTvNavFocus("home")
    }
    var clock by remember { mutableStateOf("") }
    // 主壳保活后导航在详情等页下也常驻：不可见时时钟停转，不空转重组
    val navVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    LaunchedEffect(navVisible) {
        if (!navVisible) return@LaunchedEffect
        while (true) {
            clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(10_000)
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .background(scheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FeiPlayWordmarkU6()
            Spacer(Modifier.width(18.dp))
            // 等宽槽位摆满一行，不横滚：LazyRow 放不下 6 项时会滚，首页图标被切、
            // 设置只剩「设」；槽位均分后每项居中，窄屏也全露（胶囊尺寸见按钮内边距）
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                entries.forEachIndexed { index, item ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        TvTopNavButton(
                            item = item,
                            selected = item.key == selectedKey,
                            isFirst = index == 0,
                            isLast = index == entries.lastIndex,
                            requester = requesters[index],
                            onClick = {
                                val action = item.action
                                if (action != null) onQuickAction(action) else onSelect(item.key)
                            },
                            onLongClick = onEdit,
                        )
                    }
                }
            }
            if (clock.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
                Text(clock, color = scheme.onSurfaceVariant, fontSize = 16.sp, maxLines = 1)
            }
        }
        // 与分类行之间一道发丝线，月光磨砂的层界
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(0.5.dp)
                .background(scheme.outlineVariant),
        )
    }
}

@Composable
private fun TvTopNavButton(
    item: NavigationItem,
    selected: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    requester: FocusRequester,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val navScope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    var focusLostAt by remember { mutableStateOf(0L) }
    // 稳定 key：页面返回重组后还能认出是同一个按钮，焦点还得回来
    val memoryKey = "tv-nav:" + item.key
    // entries 变化（扩展 tab 懒加载补进）会重建 requesters：必须按新 requester 重新登记，
    // 否则 TvFocusMemory 里是已失效的旧请求器，返回落点请求落空
    DisposableEffect(memoryKey, requester) {
        TvFocusMemory.register(memoryKey, requester)
        onDispose {
            // 进搜索/历史时焦点先被新页面拿走、本按钮才销毁：失焦 1 秒内销毁也算
            if (focused || (focusLostAt > 0L && System.currentTimeMillis() - focusLostAt < 1_000)) {
                TvTopNavInitialFocus.pendingKey = memoryKey
            }
            TvFocusMemory.disposed(memoryKey)
        }
    }
    // 保活后按钮不销毁：待恢复焦点要在主壳重新可见时再执行，不能只靠重组；
    // pendingKey 本身也是触发条件（设置返回首页主壳可见性不变，只靠它感知）
    val btnVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    val pendingNavKey = TvTopNavInitialFocus.pendingKey
    // 用户自己按方向/确认离开导航后守卫停手，不和用户抢
    var userLeftAt by remember { mutableStateOf(0L) }
    LaunchedEffect(memoryKey, btnVisible, pendingNavKey) {
        if (!btnVisible) return@LaunchedEffect
        if (pendingNavKey != memoryKey) return@LaunchedEffect
        // 从哪进出来在哪：下一帧就落回原导航项，并守到落稳 600ms 才清 pending。
        // 原版请求成功立刻清，海报墙/分类行的延迟恢复随后把焦点抢去首页首海报，
        // 真机就是「从收藏出来落首页海报」。守卫窗内被抢走就补回，用户按键离开即停。
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 1400) {
            if (TvTopNavInitialFocus.pendingKey != memoryKey) return@LaunchedEffect
            if (userLeftAt > start) break
            if (focused && System.currentTimeMillis() - start > 600) break
            if (!focused) runCatching { requester.requestFocus() }
            delay(80)
        }
        if (TvTopNavInitialFocus.pendingKey == memoryKey) TvTopNavInitialFocus.pendingKey = null
    }
    // 流畅版：胶囊不缩放，不挂常驻 graphicsLayer
    val shape = RoundedCornerShape(50)
    // 四态拆分：聚焦才实心白胶囊深字（唯一焦点态）；选中未聚焦只淡白底+粗字无边；
    // 焦点不在导航时导航零描边零实心，不与内容区焦点构成双焦点。
    val background = when {
        focused -> Color.White
        // 选中未聚焦不画胶囊（只字色+粗字），避免与焦点白胶囊构成双光标
        else -> Color.Transparent
    }
    val foreground = when {
        focused -> Color(0xFF141433)
        selected -> scheme.primary
        else -> scheme.onSurface.copy(alpha = 0.88f)
    }
    Box(
        Modifier
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused) {
                    focused = true
                    focusLostAt = 0L
                    TvFocusMemory.focused(memoryKey)
                    if (TvTopNavInitialFocus.pendingKey != memoryKey) {
                        TvTopNavInitialFocus.pendingKey = null
                    }
                } else {
                    if (focused) focusLostAt = System.currentTimeMillis()
                    focused = false
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && focused &&
                    (event.key == Key.DirectionDown || event.key == Key.DirectionLeft ||
                        event.key == Key.DirectionRight || event.key == Key.DirectionCenter ||
                        event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    userLeftAt = System.currentTimeMillis()
                }
                if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    // 上键停在导航行；左右两端停住，不斜跳进下面的分类行/海报墙
                    Key.DirectionUp -> true
                    Key.DirectionLeft -> isFirst
                    Key.DirectionRight -> isLast
                    // 下键直达内容区（分类行/海报墙）；下面没可聚焦项时停在原地
                    Key.DirectionDown -> {
                        focusManager.moveFocus(FocusDirection.Down)
                        true
                    }
                    else -> false
                }
            }
            .clip(shape)
            .background(background)
            // 聚焦已是实心白胶囊，不再叠描边（单层）
            .semantics { this.selected = selected; contentDescription = item.label }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = {
                    onClick()
                    // 点导航进页：焦点落该页内容首项，不停在导航（左右浏览导航不切页，确认才切）
                    navScope.launch {
                        repeat(3) {
                            delay(if (it == 0) 320 else 350)
                            // 页面自己的返回落焦（原海报/当前频道/设置左栏）已接走焦点时，
                            // 这记延迟 Down 不能再把焦点往下挪一行
                            if (!focused) return@launch
                            if (focusManager.moveFocus(FocusDirection.Down)) return@launch
                        }
                    }
                },
                onLongClickLabel = "自定义导航栏",
                onLongClick = onLongClick,
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val model = item.imageModel
            if (model != null) {
                AsyncImage(
                    model = model, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Icon(
                    if (selected) item.activeIcon else item.icon,
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                item.label,
                color = foreground,
                fontSize = 14.5.sp,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
