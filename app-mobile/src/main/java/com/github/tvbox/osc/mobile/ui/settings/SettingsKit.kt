package com.github.tvbox.osc.mobile.ui.settings

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.layout.layoutId
import com.github.tvbox.osc.mobile.ui.adaptive.windowLayout
import com.github.tvbox.osc.mobile.ui.adaptive.ReadableWidth
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.osc.mobile.ui.adaptive.horizontalSafePadding
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.component.tvHasFocusRing
import com.github.tvbox.osc.mobile.ui.adaptive.readableWidth
import com.github.tvbox.osc.mobile.ui.theme.LocalThemeConfig
import com.github.tvbox.osc.mobile.ui.wallpaper.LocalWallpaperBaseScheme
import com.github.tvbox.osc.mobile.ui.wallpaper.wallpaperCardBorder
import kotlin.math.roundToInt

/*
 * 设置页统一组件：设置主页和所有二级配置页共用一套视觉。
 * 分组 = 小标题 + 圆角容器 + 缩进分隔线；行 = 彩色图标块 + 标题/说明 + 右侧值/开关/箭头。
 *
 * 壁纸模式下 WallpaperBackground 会把 surface 系全部置透明、文字换成壁纸文字色，
 * 这里的组件都按两种底色设计：容器靠描边分层，强调色用 [settingsAccent]，
 * 未选中的块用半透明的 onSurface 叠色，壁纸上和实底上都看得见。
 */

/** 图标块配色，浅色、深色底上都够亮 */
object SettingsTint {
    val Blue = Color(0xFF3B82F6)
    val Red = Color(0xFFEF4444)
    val Orange = Color(0xFFF97316)
    val Teal = Color(0xFF14B8A6)
    val Green = Color(0xFF22C55E)
    val Pink = Color(0xFFEC4899)
    val Purple = Color(0xFF8B5CF6)
    val Indigo = Color(0xFF6366F1)
    val Amber = Color(0xFFF59E0B)
    val Slate = Color(0xFF64748B)
    val Gray = Color(0xFF8E8E93)
    val Brown = Color(0xFFA16207)
    val Cyan = Color(0xFF06B6D4)
}

/**
 * 当前内容是否直接铺在壁纸上：WallpaperBackground 内容层会提供原主题，
 * BaseThemeOverlay（弹窗、面板）里又清掉，所以弹窗里返回 false
 */
@Composable
fun settingsOnWallpaper(): Boolean = LocalWallpaperBaseScheme.current != null

/**
 * 设置子页嵌进 TV 设置右栏时为 true：隐返回钮、强制单列、关自动抢焦。
 * 右栏只有屏宽约 58%，宽屏判定看整窗会误判，所以 embedded 时一律按窄版式排。
 */
val LocalSettingsEmbedded = androidx.compose.runtime.compositionLocalOf { false }

/**
 * TV 设置右栏内滑杆左键到界时回左栏的回调（TvSettingsHome 提供，返回是否已落焦左栏）。
 * 整页使用滑杆时为 null，settingsSliderKeys 改走几何逃逸（步进器左邻的减号钮等）。
 */
val LocalSettingsExitLeft = androidx.compose.runtime.compositionLocalOf<(() -> Boolean)?> { null }

/** 选中态/文字按钮的强调色：壁纸上强调色可能和壁纸撞色，改用壁纸文字色 */
@Composable
fun settingsAccent(): Color =
    if (settingsOnWallpaper()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary

/**
 * TV 焦点框（与 tvFocusHighlight 同款白框+轻放大），给 Material 按钮/输入框用：
 * 它们的焦点在子节点上，tvFocusHighlight 的 isFocused 不触发，改由 interactionSource 的焦点态驱动。
 */
internal fun Modifier.settingsFocusRing(focused: Boolean, cornerDp: Float): Modifier =
    graphicsLayer {
        val scale = if (focused) 1.02f else 1f
        scaleX = scale
        scaleY = scale
    }.drawWithContent {
        drawContent()
        if (focused) {
                        drawRoundRect(
                color = Color.White,
                cornerRadius = CornerRadius(cornerDp.dp.toPx(), cornerDp.dp.toPx()),
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
    }

/** 壁纸上靠描边分层；实底和弹窗里不描边（与设置主页一致） */
@Composable
internal fun settingsBorder(): Color = if (settingsOnWallpaper()) wallpaperCardBorder() else Color.Transparent

/** 未选中块的底色：实底和壁纸上都是一层淡淡的叠色 */
@Composable
internal fun settingsIdleFill(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)

private val GroupShape = RoundedCornerShape(16.dp)

// ---------------------------------------------------------------- 页面骨架

/** 二级页顶栏：返回 + 标题 + 右侧操作 */
@Composable
fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val embedded = LocalSettingsEmbedded.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (embedded) Modifier else Modifier.statusBarsPadding())
            .height(if (embedded) 48.dp else 56.dp)
            .padding(start = if (embedded) 2.dp else 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!embedded) {
            val backInteraction = remember { MutableInteractionSource() }
            val backFocused by backInteraction.collectIsFocusedAsState()
            IconButton(
                onClick = onBack,
                interactionSource = backInteraction,
                modifier = Modifier.settingsFocusRing(backFocused, 999f),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = scheme.onSurface)
            }
        }
        Text(
            title,
            fontSize = if (embedded) 22.sp else 18.sp,
            fontWeight = if (embedded) FontWeight.Bold else FontWeight.SemiBold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        actions()
    }
}

/** 顶栏右侧的文字操作（恢复默认、重置、保存） */
@Composable
fun SettingsTopAction(label: String, onClick: () -> Unit, enabled: Boolean = true, danger: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    TextButton(onClick = onClick, enabled = enabled, interactionSource = interaction,
        modifier = Modifier.settingsFocusRing(focused, 999f)) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = when {
                !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                danger -> scheme.error
                else -> settingsAccent()
            },
        )
    }
}

/** 顶栏右侧的图标操作 */
@Composable
fun SettingsTopIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    IconButton(onClick = onClick, interactionSource = interaction,
        modifier = Modifier.settingsFocusRing(focused, 999f)) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface)
    }
}

/** 宽屏设置页的内容最大宽度：两栏各约 560dp */
internal val SettingsWideWidth = 1200.dp

/**
 * 横屏 / 平板上设置页走宽屏版式：窗口够宽（≥840dp）且是横向，或者本身就很宽（≥960dp，大平板竖放）
 */
@Composable
internal fun settingsWide(): Boolean {
    if (LocalSettingsEmbedded.current) return false
    val layout = windowLayout()
    return layout.widthDp >= 840 && (layout.landscape || layout.widthDp >= 960)
}

/**
 * 可滚动的二级配置页：顶栏 + 分组内容。背景由外层宿主提供（主题底色或壁纸），本身透明。
 * [intro] 是顶栏下的一句说明，可空。
 *
 * 宽屏（平板横放、折叠屏展开）有两种真正的横屏版式，竖屏手机上都和原来一样是单列：
 * - 给了 [aside]（预览、概览这类「看效果」的内容）：左栏固定放 aside，右栏是设置项，两边各自滚动，
 *   改参数时预览一直在眼前；
 * - 没给 aside 且 [columns] 为真：分组按原顺序排成左右两栏（先排满左栏再排右栏，两栏高度尽量拉平），
 *   分组标题不会和它的内容拆到两栏，组下的说明也跟着自己的组。
 * 竖屏时 aside 放在内容最上面。
 */
@Composable
fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    intro: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    aside: (@Composable ColumnScope.() -> Unit)? = null,
    columns: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val wide = settingsWide()
    val maxWidth = if (wide) SettingsWideWidth else ReadableWidth
    // 有底部按钮时键盘高度由底部栏让出来，内容区再垫一次会把滚动区挤成 0
    val insets = if (LocalSettingsEmbedded.current) Modifier.imePadding() else if (bottomBar == null) Modifier.navigationBarsPadding().imePadding() else Modifier
    val embedded = LocalSettingsEmbedded.current
    Column(modifier.fillMaxSize().then(if (embedded) Modifier else Modifier.horizontalSafePadding())) {
        SettingsTopBar(title = title, onBack = onBack, actions = actions)
        when {
            wide && aside != null -> Row(
                Modifier
                    .weight(1f)
                    .readableWidth(maxWidth)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(
                    Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .then(insets)
                        .focusProperties { canFocus = false }.verticalScroll(rememberScrollState())
                        .padding(top = 4.dp, bottom = 28.dp),
                    content = aside,
                )
                Column(
                    Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                        .then(insets)
                        .focusProperties { canFocus = false }.verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp),
                ) {
                    if (intro != null) SettingsIntro(intro)
                    content()
                }
            }
            wide && columns -> Column(
                Modifier
                    .weight(1f)
                    .then(insets)
                    .focusProperties { canFocus = false }.verticalScroll(rememberScrollState())
                    .readableWidth(maxWidth)
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            ) {
                if (intro != null) SettingsIntro(intro)
                val scope = this
                SettingsColumns(gap = 24.dp) { with(scope) { content() } }
            }
            else -> Column(
                Modifier
                    .weight(1f)
                    .then(insets)
                    .focusProperties { canFocus = false }.verticalScroll(rememberScrollState())
                    .readableWidth(maxWidth)
                    .padding(start = if (embedded) 2.dp else 16.dp, end = if (embedded) 2.dp else 16.dp, bottom = if (embedded) 16.dp else 28.dp),
            ) {
                if (intro != null) SettingsIntro(intro)
                if (aside != null) aside()
                content()
            }
        }
        if (bottomBar != null) {
            Box(
                Modifier
                    .then(if (embedded) Modifier else Modifier.navigationBarsPadding())
                    .imePadding()
                    .readableWidth(if (wide) 720.dp else ReadableWidth)
                    .padding(horizontal = if (embedded) 2.dp else 16.dp, vertical = 12.dp),
            ) { bottomBar() }
        }
    }
}

/** 两栏排布里「要和下一块待在同一栏」（分组标题、页说明）/「要和上一块待在同一栏」（组下说明） */
private object KeepWithNext
private object KeepWithPrevious

/**
 * 按原顺序把子块分成左右两栏：先排左栏再排右栏，挑一个分界让两栏高度最接近；
 * 分界不会落在「标题 | 它的内容」或「内容 | 它的说明」之间。不量固有尺寸，子块里放什么布局都行。
 */
@Composable
private fun SettingsColumns(gap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val columnWidth = ((width - gapPx) / 2).coerceAtLeast(0)
        val child = androidx.compose.ui.unit.Constraints(minWidth = columnWidth, maxWidth = columnWidth)
        val placeables = measurables.map { it.measure(child) }
        val kinds = measurables.map { it.layoutId }
        val heights = placeables.map { it.height }
        val total = heights.sum()
        var split = placeables.size
        var best = Int.MAX_VALUE
        var prefix = 0
        for (k in 0..placeables.size) {
            if (k > 0) prefix += heights[k - 1]
            val allowed = k == 0 || k == placeables.size ||
                (kinds[k - 1] !== KeepWithNext && kinds[k] !== KeepWithPrevious)
            if (!allowed) continue
            val score = maxOf(prefix, total - prefix)
            if (score < best) {
                best = score
                split = k
            }
        }
        val left = heights.take(split).sum()
        layout(width, maxOf(left, total - left)) {
            var y = 0
            for (i in 0 until split) { placeables[i].place(0, y); y += heights[i] }
            y = 0
            for (i in split until placeables.size) { placeables[i].place(columnWidth + gapPx, y); y += heights[i] }
        }
    }
}

/** 顶栏下的页面说明 */
@Composable
fun SettingsIntro(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.layoutId(KeepWithNext).padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 4.dp),
    )
}

// ---------------------------------------------------------------- 分组

/** 分组小标题，右侧可带一个操作（如「清空」） */
@Composable
fun SettingsGroupTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier
            .layoutId(KeepWithNext)
            .fillMaxWidth()
            .padding(start = 6.dp, end = 2.dp, top = 20.dp, bottom = 6.dp)
            .heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (action != null) {
            Text(
                action,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = settingsAccent(),
                modifier = Modifier
                    .tvFocusHighlight(RoundedCornerShape(8.dp), scaleAmount = 1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

/** 分组容器：圆角块 + 壁纸描边；[footer] 是组下方的灰色说明 */
@Composable
fun SettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    footer: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            SettingsGroupTitle(title, action = action, onAction = onAction)
        } else {
            Spacer(Modifier.height(16.dp))
        }
        SettingsSurface(content = content)
        if (footer != null) SettingsFootnote(footer)
    }
}

/** 一块圆角容器（分组和独立卡片共用的底） */
@Composable
fun SettingsSurface(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val surfaceInteraction = remember { MutableInteractionSource() }
    val surfaceFocused by surfaceInteraction.collectIsFocusedAsState()
    // 焦点统一白框：整卡可点看自身焦点，卡内行可点（直播配置卡）看子焦点；
    // selected/使用中不再画青框冒充焦点，只靠底色略亮 + 卡内小标记
    var hasChildFocus by remember { mutableStateOf(false) }
    val showFocus = surfaceFocused || hasChildFocus
    Column(
        modifier
            .fillMaxWidth()
            .onFocusChanged { hasChildFocus = it.hasFocus }
            .clip(GroupShape)
            .background(if (selected) scheme.surfaceContainerHigh else scheme.surfaceContainer)
            .border(
                if (showFocus) 2.5.dp else 1.dp,
                if (showFocus) Color.White else settingsBorder(),
                GroupShape,
            )
            .then(if (onClick != null) Modifier.clickable(interactionSource = surfaceInteraction, indication = null, onClick = onClick) else Modifier),
        content = content,
    )
}

/** 组下方的灰色说明 */
@Composable
fun SettingsFootnote(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.layoutId(KeepWithPrevious).padding(start = 6.dp, end = 6.dp, top = 8.dp),
    )
}

/**
 * LazyColumn 里的分组：每行各自是组的一段，首行圆上角、末行圆下角，拼起来就是一整块。
 * 壁纸描边只画外轮廓：中间行把上下边画到裁剪区外，不会在行间多出一道线。
 */
fun Modifier.settingsGroupItem(first: Boolean, last: Boolean): Modifier = composed {
    val scheme = MaterialTheme.colorScheme
    val border = settingsBorder()
    val radius = 16.dp
    val shape = RoundedCornerShape(
        topStart = if (first) radius else 0.dp,
        topEnd = if (first) radius else 0.dp,
        bottomStart = if (last) radius else 0.dp,
        bottomEnd = if (last) radius else 0.dp,
    )
    this
        .clip(shape)
        .background(scheme.surfaceContainer)
        .drawWithContent {
            drawContent()
            if (border.alpha > 0f) {
                val stroke = 1.dp.toPx()
                val extendTop = if (first) 0f else stroke * 2
                val extendBottom = if (last) 0f else stroke * 2
                val outline = shape.createOutline(
                    Size(size.width, size.height + extendTop + extendBottom),
                    layoutDirection,
                    this,
                )
                // 描边一半落在形状外被 clip 掉，所以画两倍宽，留下的正好 1dp
                translate(top = -extendTop) {
                    drawOutline(outline, border, style = Stroke(stroke * 2))
                }
            }
        }
}

/** 组内分隔线：[inset] 从文字起点画起 */
@Composable
fun SettingsDivider(inset: Boolean = true, start: androidx.compose.ui.unit.Dp = 16.dp) {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = if (inset) start else 0.dp),
    )
}

// ---------------------------------------------------------------- 行

/** 实心彩色图标块；关掉「保留模块品牌色」时统一用强调色 */
@Composable
fun SettingsIconTile(icon: ImageVector, color: Color, size: androidx.compose.ui.unit.Dp = 30.dp) {
    val tint = if (LocalThemeConfig.current.brandColors) color else MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.27f))
            .background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

/**
 * 通用设置行。[onClick] 不为空且没有 [trailing] 时右侧显示箭头。
 * [divider] 画行下的缩进分隔线，组内最后一行传 false。
 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = SettingsTint.Blue,
    subtitle: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    divider: Boolean = true,
    titleColor: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    var rowFocused by remember { mutableStateOf(false) }
    val focusedFill = rowFocused && onClick != null && enabled
    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus }
            .then(
                if (focusedFill) {
                    Modifier.background(
                        Brush.horizontalGradient(listOf(Color.White, Color.White)),
                        RoundedCornerShape(12.dp),
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (onClick != null) {
                    // 描边内缩 2dp 且不放大：整行在分组容器里不被圆角裁掉上下边
                    Modifier
                        .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                        .clickable(enabled = enabled, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(start = if (icon != null) 14.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.alpha(if (enabled) 1f else 0.45f)) { SettingsIconTile(icon, iconColor) }
            Spacer(Modifier.width(14.dp))
        }
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = if (subtitle.isNullOrBlank()) 54.dp else 62.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.45f)
                    .padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
            ) {
            // 标题优先完整显示：有值时标题按固有宽占位（上限行宽 68% 防超长标题吃掉箭头），
            // 值吃剩余宽度并省略。旧版标题 weight(1f)、值无 weight 先量固有宽，
            // TV 左栏窄（约 223dp）时值把标题挤成「弹…/..」。
            val titleMaxWidth = maxWidth * 0.68f
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    (if (value.isNullOrBlank()) Modifier.weight(1f) else Modifier.widthIn(max = titleMaxWidth))
                        .padding(end = 10.dp),
                ) {
                    Text(
                        title,
                        fontSize = 15.sp,
                        color = when {
                            focusedFill -> Color(0xFF141433)
                            titleColor == Color.Unspecified -> scheme.onSurface
                            else -> titleColor
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            subtitle,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (focusedFill) Color(0xFF141433).copy(alpha = 0.75f) else scheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!value.isNullOrBlank()) {
                    Text(
                        value,
                        fontSize = 13.sp,
                        color = if (focusedFill) Color(0xFF141433).copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        // weight 吃标题之外的剩余宽：不够就省略值，不再反挤标题；
                        // fill 满剩余宽保证右对齐、箭头仍贴右缘
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                when {
                    trailing != null -> trailing()
                    onClick != null -> Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = if (focusedFill) Color(0xFF141433) else scheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            }
            if (divider) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = scheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }
    }
}

/** 开关行：整行可点 */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = SettingsTint.Blue,
    subtitle: String? = null,
    enabled: Boolean = true,
    divider: Boolean = true,
) {
    SettingsRow(
        title = title,
        modifier = modifier,
        icon = icon,
        iconColor = iconColor,
        subtitle = subtitle,
        enabled = enabled,
        divider = divider,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = settingsSwitchColors(),
                // 整行已是焦点停靠点，开关本体不再单独吃焦点，遥控按确认键整行切换
                modifier = Modifier.focusProperties { canFocus = false },
            )
        },
    )
}

/** 壁纸上 surface 全透明，关闭态轨道补一层淡色，不然只剩一圈描边 */
@Composable
fun settingsSwitchColors(): androidx.compose.material3.SwitchColors {
    val scheme = MaterialTheme.colorScheme
    return if (settingsOnWallpaper()) {
        androidx.compose.material3.SwitchDefaults.colors(
            uncheckedTrackColor = scheme.onSurface.copy(alpha = 0.12f),
            uncheckedThumbColor = scheme.onSurface.copy(alpha = 0.7f),
            uncheckedBorderColor = scheme.onSurface.copy(alpha = 0.35f),
        )
    } else {
        androidx.compose.material3.SwitchDefaults.colors()
    }
}

/** 单选列表行：右侧勾选 */
@Composable
fun SettingsRadioRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    divider: Boolean = true,
) {
    SettingsRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        divider = divider,
        titleColor = Color.Unspecified, // 选中只靠右侧小勾标记，标题不染青冒充焦点
        onClick = onClick,
        trailing = {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "已选择",
                    tint = settingsAccent(),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    )
}

/**
 * 组内的自由内容块（选项组、滑条、输入框、预览），带统一内边距。
 * [title]/[hint] 是块上方的小字标签。
 */
@Composable
fun SettingsBlock(
    modifier: Modifier = Modifier,
    title: String? = null,
    hint: String? = null,
    divider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (title != null) {
                Text(title, fontSize = 15.sp, color = scheme.onSurface)
            }
            if (hint != null) {
                Spacer(Modifier.height(2.dp))
                Text(hint, fontSize = 12.sp, lineHeight = 16.sp, color = scheme.onSurfaceVariant)
            }
            if (title != null || hint != null) Spacer(Modifier.height(12.dp))
            content()
        }
        if (divider) SettingsDivider()
    }
}

// ---------------------------------------------------------------- 控件

/**
 * 设置滑杆统一遥控按键：左右调值（[onStep] 传 -1/+1，返回是否消费；
 * 到界返回 false 表示离开滑杆），上下移焦点。
 *
 * 到界逃逸必须在这里显式做、并消费按键：只 return false 放行的话，
 * Material3 Slider 本体仍会把左右键当调值消费掉（钳制后值不变），
 * 焦点永远逃不出滑杆，右栏左键到界回不了左栏。左界优先走
 * [LocalSettingsExitLeft] 直达左栏当前行，没有时几何逃逸到左邻控件
 * （如步进器的减号钮）；右界几何逃逸到右邻控件（如加号钮）。
 *
 * Material3 Slider 内部把上下键也当增减值消费，不在 preview 阶段拦下，
 * 焦点就永远移不出滑杆（上下键变成调值）。上下键找不到焦点候选时也吞掉，
 * 绝不落到 Slider 本体调值。
 */
@Composable
internal fun Modifier.settingsSliderKeys(onStep: (Int) -> Boolean): Modifier {
    val focusManager = LocalFocusManager.current
    val exitLeft = LocalSettingsExitLeft.current
    return onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) {
            // 上下键抬起时焦点已移到新控件，吞掉免得触发它的按键逻辑
            e.key == Key.DirectionUp || e.key == Key.DirectionDown
        } else when (e.key) {
            Key.DirectionLeft -> {
                if (!onStep(-1) && exitLeft?.invoke() != true) {
                    focusManager.moveFocus(FocusDirection.Left)
                }
                true
            }
            Key.DirectionRight -> {
                if (!onStep(1)) focusManager.moveFocus(FocusDirection.Right)
                true
            }
            Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
            Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
            else -> false
        }
    }
}

/** 整数微调：滑条快速定位，加减按钮每次只改变一个单位。 */
@Composable
fun SettingsStepper(
    title: String,
    value: Int,
    unit: String,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    onReset: () -> Unit,
    canReset: Boolean,
) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$value $unit",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = settingsAccent(),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onReset, enabled = canReset, modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp))) { Text("恢复默认") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                modifier = Modifier.tvHasFocusRing(RoundedCornerShape(50)),
                enabled = value > range.first,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange((value - 1).coerceIn(range))
                },
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "$title 减少 1 $unit")
            }
            Slider(
                value = value.toFloat(),
                onValueChange = { next ->
                    val rounded = next.roundToInt().coerceIn(range)
                    if (rounded != value) onValueChange(rounded)
                },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = (range.last - range.first - 1).coerceAtLeast(0),
                modifier = Modifier.weight(1f).tvHasFocusRing(RoundedCornerShape(12.dp)).semantics { contentDescription = title }
                    .settingsSliderKeys { dir ->
                        // 到界不消费，左右键可逃逸到加减按钮
                        if ((dir < 0 && value <= range.first) || (dir > 0 && value >= range.last)) false
                        else { onValueChange((value + dir).coerceIn(range)); true }
                    },
            )
            IconButton(
                modifier = Modifier.tvHasFocusRing(RoundedCornerShape(50)),
                enabled = value < range.last,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange((value + 1).coerceIn(range))
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "$title 增加 1 $unit")
            }
        }
    }
}

/** 等宽分段选项（每行 [columns] 个，多了自动换行） */
@Composable
fun <T> SettingsChoices(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = options.size,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.alpha(if (enabled) 1f else 0.45f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (value, label) ->
                    SettingsChip(
                        label = label,
                        selected = value == selected,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (value != selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(value)
                        },
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 单个选项块：选中描边 + 淡色底，未选中淡叠色 + 壁纸描边 */
@Composable
fun SettingsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = settingsAccent()
    val shape = RoundedCornerShape(10.dp)
    val chipInteraction = remember { MutableInteractionSource() }
    val chipFocused by chipInteraction.collectIsFocusedAsState()
    Row(
        modifier
            .clip(shape)
            .background(when { chipFocused -> Color.White; selected -> Color.White.copy(alpha = 0.16f); else -> settingsIdleFill() })
            .border(0.8.dp, if (chipFocused) Color.Transparent else Color.White.copy(alpha = 0.14f), shape)
            .clickable(interactionSource = chipInteraction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when { chipFocused -> Color(0xFF141433); selected -> Color.White; else -> scheme.onSurfaceVariant },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 滑条：标题 + 右侧数值 */
@Composable
fun SettingsSlider(
    title: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 14.sp, color = scheme.onSurface, modifier = Modifier.weight(1f))
            Text(
                valueLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = settingsAccent(),
            )
        }
        val sliderInteraction = remember { MutableInteractionSource() }
        val sliderFocused by sliderInteraction.collectIsFocusedAsState()
        Slider(
            interactionSource = sliderInteraction,
            modifier = Modifier.settingsFocusRing(sliderFocused, 12f)
                .settingsSliderKeys { dir ->
                    // TV 遥控左右键调滑杆（步长=全程1/20，有steps时按格），上下键移焦点
                    if ((dir < 0 && value <= range.start) || (dir > 0 && value >= range.endInclusive)) false
                    else {
                        val span = range.endInclusive - range.start
                        val step = if (steps > 0) span / (steps + 1) else span / 20f
                        onValueChange((value + dir * step).coerceIn(range))
                        onValueChangeFinished?.invoke()
                        true
                    }
                },
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}

/** 输入框：淡叠色底、无下划线，实底和壁纸上都可读 */
@Composable
fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = settingsAccent()
    val fill = scheme.onSurface.copy(alpha = 0.06f)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    TextField(
        interactionSource = interaction,
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
        placeholder = { Text(placeholder, fontSize = 14.sp, color = scheme.onSurfaceVariant.copy(alpha = 0.7f)) },
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            disabledContainerColor = fill,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = accent,
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
            focusedLeadingIconColor = scheme.onSurfaceVariant,
            unfocusedLeadingIconColor = scheme.onSurfaceVariant,
            focusedTrailingIconColor = scheme.onSurfaceVariant,
            unfocusedTrailingIconColor = scheme.onSurfaceVariant,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.settingsFocusRing(focused, 12f).fillMaxWidth(),
    )
}

/** 主按钮（保存、完成） */
@Composable
fun SettingsPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        interactionSource = interaction,
        modifier = modifier.settingsFocusRing(focused, 14f).fillMaxWidth().height(48.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 次按钮（清除、选择图片） */
@Composable
fun SettingsSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val color = if (danger) scheme.error else settingsAccent()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        interactionSource = interaction,
        border = BorderStroke(1.dp, if (danger) scheme.error.copy(alpha = 0.6f) else scheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier.settingsFocusRing(focused, 14f).height(48.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 小号胶囊标签（使用中、已禁用、PY） */
@Composable
fun SettingsBadge(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** 警示条（权限被关、不支持） */
@Composable
fun SettingsNotice(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.error.copy(alpha = 0.12f))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.WarningAmber, null, tint = scheme.error, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            fontSize = 12.sp,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        if (action != null) {
            TextButton(onClick = onAction, modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp))) { Text(action, color = scheme.error, fontSize = 12.sp) }
        }
    }
}

/** 空状态：大图标 + 标题 + 说明 + 主按钮 */
@Composable
fun SettingsEmpty(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(scheme.onSurface.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
        if (detail != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                detail,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(999.dp), modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp))) {
                Text(action, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** 列表页（API、直播源）的外层：顶栏 + 自定义内容，内容自己负责滚动 */
@Composable
fun SettingsListPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    // 列表页内容自己滚动、自己决定宽度；这里只让开横屏两侧的挖孔和导航栏
    val embedded = LocalSettingsEmbedded.current
    Column(modifier.fillMaxSize().then(if (embedded) Modifier else Modifier.horizontalSafePadding())) {
        SettingsTopBar(title = title, onBack = onBack, actions = actions)
        content()
    }
}
