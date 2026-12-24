package com.github.tvbox.osc.mobile.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil3.SingletonImageLoader
import coil3.load
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.github.tvbox.osc.mobile.data.VodItem
import com.github.tvbox.osc.mobile.ui.image.picDataAndHeaders

/**
 * 流畅版原生海报墙：Android View + RecyclerView（Leanback/蜂蜜/FongMi 同款骨架）。
 * - 固定尺寸、itemAnimator=null、DiffUtil，只重绑变化的卡
 * - 焦点只描边不缩放：白描边画在整卡（海报+标题）最外层背景上，严丝合缝包住卡片，
 *   不溢出、不被相邻行盖住，也省掉整卡缩放重绘；单焦点框，无阴影/柔光/动画
 * - 列宽按 RecyclerView 实际宽度精确算（宽 - 左右 padding）/ 列数，6 列完整在屏内、左右对称
 * - item 宽高在创建/绑定时全部写死 px（绝不 WRAP_CONTENT/MATCH_PARENT 高）：GridLayoutManager
 *   按行内最高子项定行高并把整行重测成该高，任一卡高是 WRAP/MATCH_PARENT 或回收残留，
 *   整行就会被撑到视口高（海报+标题在上、下半空蓝、下一行只露一条）；卡高同时封顶为
 *   视口恰好两行，滚动后完整两行可见、末行贴底不留大片空白
 * - RV 硬裁剪（clipChildren/clipToPadding=true）：Compose 的 clipToBounds 裁不住原生
 *   AndroidView 子项，关裁剪时视口外预布局的行会直接画到分类行/导航行上（整页窜动错位）
 * - 焦点滚动逐行对齐（见 FluentGridLayoutManager）：上下键显式移焦到同列相邻行，
 *   焦点行完整可见才不动、越界才平滑滚一行并对齐完整行，不整页跳翻、不切半行；
 *   禁嵌套滚动，首页只有一个滚动容器（本 RV），外层 Compose 不参与滚动
 * - 海报按卡片实际像素解码，预取下一行限量且与绑定同尺寸（缓存键一致、直接命中），
 *   快速滚动时暂停新图加载、停稳再补；Coil 内存+磁盘缓存默认开启，无交叉淡入
 * - 所有 dp/sp 按 Compose LocalDensity 换算成 px，与外层 Compose 布局同一把尺，
 *   不受原生 resources 密度与 Compose 自适应密度不一致的影响
 */
private object FluentGridMemory {
    // 按分类/文件夹层分开记焦点：进抖音等文件夹层再返回，落回父层原海报，
    // 不被子层焦点覆盖（原全局一个 key，返回后父层找不到、焦点丢/跳顶）
    val focusedByScope = mutableMapOf<String, String>()
    var currentScope: String = ""
    var lastFocusedKey: String?
        get() = focusedByScope[currentScope]
        set(value) { if (value != null) focusedByScope[currentScope] = value }
    var lastScrollIndex: Int = 0
}

private fun VodItem.fluentKey(): String = id.ifEmpty { name + pic } + "|" + sourceKey

/**
 * 海报墙焦点句柄：Compose 侧（分类行下键）通过它把焦点交回原生海报墙，
 * 落点是离开时记住的那张海报（原列），不是第一张。原生 View 与 Compose
 * 焦点系统互不搜索，必须靠这种显式句柄/回调交接，不能指望 focusSearch。
 */
internal class FluentGridFocusHandle {
    internal var action: (() -> Boolean)? = null
    fun requestFocus(): Boolean = action?.invoke() ?: false
}

// 海报墙几何（Compose dp）：RV padding + 卡间 decoration 内缩，焦点描边在卡内不溢出，
// 这些留白保证首行/首列/末列的描边离视口边和分类行都有完整间隔
private const val GRID_PAD_H_DP = 8
private const val GRID_PAD_TOP_DP = 10
private const val GRID_PAD_BOTTOM_DP = 16
private const val ITEM_INSET_DP = 4 // 每卡四边内缩，相邻卡间距 8dp，描边互不贴边
private const val CARD_PAD_DP = 6
private const val TITLE_GAP_DP = 6
private const val TITLE_HEIGHT_DP = 22

@Composable
internal fun FluentPosterGrid(
    items: List<VodItem>,
    columns: Int,
    ratio: Float,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    onItemTap: (VodItem) -> Unit,
    onItemLongPress: (VodItem) -> Unit,
    modifier: Modifier = Modifier,
    /** 第一行上键出口：返回 true 表示 Compose 侧已接走焦点（落分类行） */
    onExitUp: () -> Boolean = { false },
    focusHandle: FluentGridFocusHandle? = null,
    /** 焦点记忆作用域：分类 id / 文件夹 id，逐层分开记 */
    restoreScope: String = "",
) {
    val density = LocalDensity.current
    val pxPerDp = density.density
    val pxPerSp = density.density * density.fontScale
    AndroidView(
        modifier = modifier,
        factory = { context ->
            fun dp(v: Int): Int = (v * pxPerDp + 0.5f).toInt()
            lateinit var rv: RecyclerView
            lateinit var adapter: FluentAdapter
            // 上下/左右键显式移焦：目标卡已布局就直接落焦（滚动对齐由 LayoutManager 接管），
            // 未布局（长按连按追赶中）先瞬时对齐到完整行再落焦，绝不退回系统 focusSearch 乱跳
            fun moveFocusTo(target: Int, direction: Int): Boolean {
                if (target < 0 || target >= adapter.itemCount) return false
                val holder = rv.findViewHolderForAdapterPosition(target)
                if (holder != null) {
                    holder.itemView.requestFocus()
                    return true
                }
                val lm = rv.layoutManager as FluentGridLayoutManager
                lm.scrollRowAligned(rv, target, columns, adapter.rowPitchPx(), bottomAlign = direction > 0)
                rv.post { rv.findViewHolderForAdapterPosition(target)?.itemView?.requestFocus() }
                return true
            }
            adapter = FluentAdapter(
                columns, ratio, pxPerDp, pxPerSp, onItemTap, onItemLongPress, onExitUp,
                onMoveFocus = ::moveFocusTo,
            ) { pos ->
                // 焦点接近末尾提前拉下一页
                if (pos >= (rv.adapter?.itemCount ?: 0) - columns * 2) onLoadMore()
            }
            rv = RecyclerView(context).apply {
                // 明确 MATCH_PARENT：不靠 AndroidView 默认 WRAP_CONTENT 猜尺寸，
                // 海报墙严格占满调用方给的宽高（分类行以下区域），不外溢盖导航/分类
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                )
                layoutManager = FluentGridLayoutManager(context, columns).apply {
                    rowPitchPx = { adapter.rowPitchPx() }
                    totalRows = { adapter.totalRows() }
                    setInitialPrefetchItemCount(columns * 2)
                }
                setHasFixedSize(true)
                itemAnimator = null
                overScrollMode = View.OVER_SCROLL_NEVER
                // 单一滚动容器：不把滚动交给 Compose 外层嵌套滚动链，避免双重滚动打架
                isNestedScrollingEnabled = false
                // 硬裁剪到 RV 视口（padding 盒）：Compose clipToBounds 裁不住原生子项，
                // 关裁剪时预布局的视口外行会画到分类/导航上。焦点描边在卡内，
                // 上下 padding + 卡内缩已留足，行对齐时描边四边完整、不被裁
                clipChildren = true
                clipToPadding = true
                descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                isFocusable = true
                isFocusableInTouchMode = false
                setPadding(dp(GRID_PAD_H_DP), dp(GRID_PAD_TOP_DP), dp(GRID_PAD_H_DP), dp(GRID_PAD_BOTTOM_DP))
                setItemViewCacheSize(columns * 2)
                recycledViewPool.setMaxRecycledViews(0, columns * 3)
                addItemDecoration(object : RecyclerView.ItemDecoration() {
                    override fun getItemOffsets(
                        outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State,
                    ) {
                        val inset = dp(ITEM_INSET_DP)
                        outRect.set(inset, inset, inset, inset)
                    }
                })
                // Compose 焦点从分类行下来落到 RecyclerView 本体时，转交给记忆/首个可见卡
                setOnFocusChangeListener { _, hasFocus ->
                    if (hasFocus) post {
                        val lm = layoutManager as FluentGridLayoutManager
                        val target = FluentGridMemory.lastFocusedKey
                            ?.let { key -> adapter.indexOfKey(key) }
                            ?.takeIf { it >= 0 }
                            ?: lm.findFirstVisibleItemPosition().coerceAtLeast(0)
                        val first = lm.findFirstVisibleItemPosition()
                        val last = lm.findLastVisibleItemPosition()
                        // 不在可见区才滚，且对齐完整行（末行贴底），不用 scrollToPosition 的任意偏移
                        if (target !in first..last) {
                            lm.scrollRowAligned(
                                this, target, columns, adapter.rowPitchPx(),
                                bottomAlign = adapter.isLastRow(target),
                            )
                        }
                        post { findViewHolderForAdapterPosition(target)?.itemView?.requestFocus() }
                    }
                }
                // 宽高变化（转屏/窗口变化）时按新尺寸重算列宽/行高；TV 横屏固定，正常只触发一次。
                // 若已有卡在尺寸未知时按兜底尺寸绑过，尺寸一到必须重绑，否则残留尺寸撑行/错位
                addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                    val width = right - left
                    val height = bottom - top
                    val oldWidth = oldRight - oldLeft
                    val oldHeight = oldBottom - oldTop
                    if (width > 0 && height > 0 &&
                        (adapter.gridWidthPx != width || adapter.gridHeightPx != height)
                    ) {
                        val wasUnknown = adapter.gridWidthPx == 0 || adapter.gridHeightPx == 0
                        adapter.gridWidthPx = width
                        adapter.gridHeightPx = height
                        val resized = kotlin.math.abs(width - oldWidth) > columns ||
                            kotlin.math.abs(height - oldHeight) > dp(8)
                        if ((wasUnknown && adapter.boundWithFallbackSize) || (!wasUnknown && resized)) {
                            adapter.boundWithFallbackSize = false
                            post { adapter.notifyDataSetChanged() }
                        }
                    }
                }
            }
            // 分类行下键经句柄进来：RV 本体获焦后由上面的监听转交记忆卡；
            // 若焦点已在墙内（重复调用），直接落记忆卡，不抢当前卡
            focusHandle?.action = {
                if (rv.findFocus() == null) rv.requestFocus()
                // 焦点已在墙内/正在转交中也算接走，避免连按下键时退回几何搜索乱跳
                true
            }
            rv.adapter = adapter
            rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    val lm = recyclerView.layoutManager as GridLayoutManager
                    FluentGridMemory.lastScrollIndex = lm.findFirstVisibleItemPosition()
                    val last = lm.findLastVisibleItemPosition()
                    if (last >= 0 && last >= adapter.itemCount - columns * 2) onLoadMore()
                }

                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        (recyclerView.layoutManager as? FluentGridLayoutManager)?.clearPendingScroll()
                    }
                    // 快速滚动（惯性/拖动）时暂停新图加载，停稳后只补当前可见卡
                    adapter.loadsPaused = newState != RecyclerView.SCROLL_STATE_IDLE
                    if (!adapter.loadsPaused) {
                        for (i in 0 until recyclerView.childCount) {
                            (recyclerView.getChildViewHolder(recyclerView.getChildAt(i))
                                as? FluentAdapter.Holder)?.loadPending()
                        }
                    }
                }
            })
            rv.tag = adapter
            rv
        },
        update = { rv ->
            FluentGridMemory.currentScope = restoreScope
            val adapter = rv.tag as FluentAdapter
            val restoreKey = FluentGridMemory.lastFocusedKey
            adapter.submitList(items) {
                // 返回首页时把焦点还给离开的那张海报：只在本次进入后第一批非空数据时恢复一次，
                // 之后加载更多/刷新不再抢焦点（用户已上到分类行时不拽回来）
                if (!adapter.focusRestored && items.isNotEmpty()) {
                    adapter.focusRestored = true
                    if (restoreKey != null && rv.findFocus() == null) {
                        val idx = adapter.indexOfKey(restoreKey)
                        if (idx >= 0) {
                            (rv.layoutManager as FluentGridLayoutManager).scrollRowAligned(
                                rv, idx, columns, adapter.rowPitchPx(),
                                bottomAlign = adapter.isLastRow(idx),
                            )
                            rv.post { rv.findViewHolderForAdapterPosition(idx)?.itemView?.requestFocus() }
                        }
                    }
                }
            }
        },
    )
}

/**
 * 逐行对齐的焦点滚动：接管 RecyclerView 默认的 requestChildRectangleOnScreen
 * （默认只滚到刚露出来为止，偏移任意、顶行切半、末行不贴底）。
 * 规则：焦点行在视口（padding 盒）内完整可见就不滚；上越界对齐行顶到 paddingTop，
 * 下越界对齐行底到 height-paddingBottom，并把目标偏移吸附到整行倍数（末行吸附到
 * 最大偏移即贴底）。长按连按时以「待滚目标偏移」而非动画中间位置算增量，
 * smoothScrollBy 累计的正是每行一 pitch，不重复累计、不窜。
 */
private class FluentGridLayoutManager(context: Context, columns: Int) :
    GridLayoutManager(context, columns) {

    var rowPitchPx: () -> Int = { 0 }
    var totalRows: () -> Int = { 0 }

    /** 已发出 smoothScrollBy 的目标偏移；动画未停稳前的新焦点滚动以它为基准算增量 */
    private var pendingTargetOffset: Int? = null

    fun clearPendingScroll() {
        pendingTargetOffset = null
    }

    /** 瞬时把 target 所在行对齐到完整行（顶对齐或底对齐），供未布局移焦/焦点恢复用 */
    fun scrollRowAligned(
        parent: RecyclerView,
        target: Int,
        columns: Int,
        pitchPx: Int,
        bottomAlign: Boolean,
    ) {
        clearPendingScroll()
        val rowFirst = target - target % columns
        // scrollToPositionWithOffset 的 offset 从 paddingTop 起算到该行装饰顶（含内缩）
        val offset = if (bottomAlign && pitchPx > 0) {
            (parent.height - parent.paddingBottom - pitchPx - parent.paddingTop).coerceAtLeast(0)
        } else {
            0
        }
        scrollToPositionWithOffset(rowFirst, offset)
    }

    override fun requestChildRectangleOnScreen(
        parent: RecyclerView,
        child: View,
        rect: Rect,
        immediate: Boolean,
    ): Boolean {
        val pos = parent.getChildAdapterPosition(child)
        val pitch = rowPitchPx()
        if (pos == RecyclerView.NO_POSITION || pitch <= 0 || parent.height <= 0) {
            return super.requestChildRectangleOnScreen(parent, child, rect, immediate)
        }
        val row = pos / spanCount
        val padTop = parent.paddingTop
        val padBottom = parent.paddingBottom
        val viewportBottom = parent.height - padBottom
        // 当前偏移由子项实际位置反推；有待滚目标时以目标为准（动画中间位置不作数）
        val currentOffset = padTop + row * pitch - getDecoratedTop(child)
        val pending = pendingTargetOffset
        val effectiveOffset = when {
            pending == null -> currentOffset
            kotlin.math.abs(currentOffset - pending) < 2 -> {
                pendingTargetOffset = null
                currentOffset
            }
            else -> pending
        }
        val rowTop = padTop + row * pitch - effectiveOffset
        val rowBottom = rowTop + pitch
        if (rowTop >= padTop && rowBottom <= viewportBottom) return false
        val maxOffset = (padTop + totalRows() * pitch + padBottom - parent.height)
            .coerceAtLeast(0)
        var desired = if (rowTop < padTop) {
            row * pitch // 行顶对齐 paddingTop
        } else {
            // 行底对齐 height-paddingBottom，再吸附到整行倍数（吸附后焦点行仍完整可见才用）
            val bottomAligned = row * pitch + pitch + padTop + padBottom - parent.height
            val snapped = ((bottomAligned + pitch - 1) / pitch) * pitch
            if (snapped <= row * pitch && snapped <= maxOffset) snapped else bottomAligned
        }
        desired = desired.coerceIn(0, maxOffset)
        val dy = desired - effectiveOffset
        if (dy == 0) return false
        pendingTargetOffset = desired
        if (immediate) parent.scrollBy(0, dy) else parent.smoothScrollBy(0, dy)
        return true
    }
}

private class FluentAdapter(
    private val columns: Int,
    private val ratio: Float,
    private val pxPerDp: Float,
    private val pxPerSp: Float,
    private val onTap: (VodItem) -> Unit,
    private val onLongPress: (VodItem) -> Unit,
    private val onExitUp: () -> Boolean,
    /** 方向键显式移焦：(目标位置, 方向 -1上/+1下/0左右) -> 是否已接走 */
    private val onMoveFocus: (Int, Int) -> Boolean,
    private val onFocusNearEnd: (Int) -> Unit,
) : ListAdapter<VodItem, FluentAdapter.Holder>(DIFF) {

    /** RecyclerView 实际宽高（px），列宽/行高由此精确算，不按屏宽猜 */
    var gridWidthPx: Int = 0
    var gridHeightPx: Int = 0
    /** 是否有卡在 RV 尺寸未知时按兜底尺寸绑过（尺寸到达后需重绑，见布局监听） */
    var boundWithFallbackSize: Boolean = false
    var loadsPaused: Boolean = false
    var focusRestored: Boolean = false
    private var lastPrefetchStart: Int = -1

    fun indexOfKey(key: String): Int = currentList.indexOfFirst { it.fluentKey() == key }

    fun totalRows(): Int = if (itemCount == 0) 0 else (itemCount + columns - 1) / columns

    fun isLastRow(pos: Int): Boolean = pos >= 0 && pos / columns >= totalRows() - 1

    /** 行距 = 卡高 + 上下内缩；所有行等高，滚动对齐/贴底都以它为准 */
    fun rowPitchPx(): Int = cardHeightPx() + dp(ITEM_INSET_DP) * 2

    private fun dp(v: Int): Int = (v * pxPerDp + 0.5f).toInt()

    /**
     * 单列占宽 = (RV 宽 - 左右 padding) / 列数；卡宽再扣四边 decoration 内缩。
     * 尺寸未知时给固定兜底宽（绝不返回 0/WRAP 让测量去猜），尺寸到达后重绑修正。
     */
    private fun itemWidthPx(): Int {
        if (gridWidthPx <= 0) return dp(140)
        val span = (gridWidthPx - dp(GRID_PAD_H_DP) * 2) / columns
        return (span - dp(ITEM_INSET_DP) * 2).coerceAtLeast(1)
    }

    private fun posterWidthPx(): Int = (itemWidthPx() - dp(CARD_PAD_DP) * 2).coerceAtLeast(1)

    /**
     * 海报高按宽/比例算，但卡高封顶为视口恰好两行：
     * 两行 pitch = RV 高 - 上下 padding，超出部分裁海报（CENTER_CROP）而不是
     * 让第二行切半/末行下方留大片空白。横图比例卡本就矮，不触发封顶。
     */
    private fun posterHeightPx(): Int {
        val natural = (posterWidthPx() / ratio.coerceIn(0.4f, 2.4f)).toInt()
        if (gridHeightPx <= 0) return natural.coerceAtLeast(1)
        val maxCard = (gridHeightPx - dp(GRID_PAD_TOP_DP) - dp(GRID_PAD_BOTTOM_DP)) / 2 -
            dp(ITEM_INSET_DP) * 2
        val maxPoster = maxCard - dp(CARD_PAD_DP) * 2 - dp(TITLE_GAP_DP) - dp(TITLE_HEIGHT_DP)
        return minOf(natural, maxPoster).coerceAtLeast(dp(48))
    }

    private fun cardHeightPx(): Int =
        dp(CARD_PAD_DP) * 2 + posterHeightPx() + dp(TITLE_GAP_DP) + dp(TITLE_HEIGHT_DP)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        if (parent.width > 0) gridWidthPx = parent.width
        if (parent.height > 0) gridHeightPx = parent.height
        val ctx = parent.context
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            isFocusableInTouchMode = false
            isClickable = true
            isLongClickable = true
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            clipChildren = true
            clipToPadding = true
            setPadding(dp(CARD_PAD_DP), dp(CARD_PAD_DP), dp(CARD_PAD_DP), dp(CARD_PAD_DP))
            // 宽高创建即写死 px：GridLayoutManager 按行内最高子项定行高并整行重测，
            // 高度只要有一张是 WRAP_CONTENT/MATCH_PARENT，整行就被撑满视口
            layoutParams = RecyclerView.LayoutParams(itemWidthPx(), cardHeightPx())
        }
        val posterBox = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, posterHeightPx(),
            )
        }
        val poster = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF1F2631.toInt())
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        val note = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 11f * pxPerSp)
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.END
            // 集数/年份纯文字：无黑框，白字+阴影，右下留边距
            setShadowLayer(dp(3).toFloat(), 0f, dp(1).toFloat(), 0xB3000000.toInt())
            setPadding(dp(2), dp(1), dp(2), dp(1))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END,
            ).apply { setMargins(dp(8), 0, dp(8), dp(8)) }
        }
        posterBox.addView(poster)
        posterBox.addView(note)
        val title = TextView(ctx).apply {
            setTextColor(0xFFF2F5F9.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_PX, 14f * pxPerSp)
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(TITLE_HEIGHT_DP),
            ).apply { topMargin = dp(TITLE_GAP_DP) }
        }
        card.addView(posterBox)
        card.addView(title)
        return Holder(card, posterBox, poster, note, title)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position), position)
    }

    override fun onViewRecycled(holder: Holder) {
        holder.poster.setImageDrawable(null)
        holder.pendingItem = null
        holder.card.translationZ = 0f
        // 回收即把尺寸/样式重置回固定行高，复用时不带上一位置的残留尺寸进新行
        holder.resetForRecycle(itemWidthPx(), cardHeightPx(), posterHeightPx())
        super.onViewRecycled(holder)
    }

    inner class Holder(
        val card: LinearLayout,
        private val posterBox: FrameLayout,
        val poster: ImageView,
        private val note: TextView,
        private val title: TextView,
    ) : RecyclerView.ViewHolder(card) {

        var pendingItem: VodItem? = null

        // 焦点/非焦点背景预创建复用：描边画在整卡最外层（海报+标题都在框内），
        // GradientDrawable 描边在 bounds 内侧，不溢出卡片、不被相邻行盖
        private val focusedBg = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0xFF28313F.toInt())
            setStroke(dp(3), Color.WHITE)
        }
        private val normalBg = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0xFF171C24.toInt())
            setStroke(dp(1), 0xFF2C3542.toInt())
        }

        fun bind(item: VodItem, position: Int) {
            title.text = item.name
            val noteText = item.note.ifBlank { item.yearText }
            note.text = noteText
            note.visibility = if (noteText.isBlank()) View.GONE else View.VISIBLE
            // 卡宽/卡高/海报高每次绑定无条件写死 px（尺寸未知时用固定兜底并标记待重绑），
            // 绝不留 WRAP_CONTENT/MATCH_PARENT 高给 GridLayoutManager 按行最高项撑行
            if (gridWidthPx <= 0 || gridHeightPx <= 0) boundWithFallbackSize = true
            val lp = card.layoutParams as RecyclerView.LayoutParams
            val w = itemWidthPx()
            val h = cardHeightPx()
            if (lp.width != w || lp.height != h) {
                lp.width = w
                lp.height = h
                card.layoutParams = lp
            }
            val posterLp = posterBox.layoutParams
            if (posterLp.height != posterHeightPx()) {
                posterLp.height = posterHeightPx()
                posterBox.layoutParams = posterLp
            }
            if (loadsPaused) {
                // 快速滚动中不启新图，停稳后 loadPending 只补可见卡
                poster.setImageDrawable(null)
                pendingItem = item
            } else {
                pendingItem = null
                loadPoster(item)
            }
            applyFocusStyle(card.isFocused)
            card.setOnClickListener { onTap(item) }
            card.setOnLongClickListener { onLongPress(item); true }
            card.setOnFocusChangeListener { _, focused ->
                applyFocusStyle(focused)
                if (focused) {
                    FluentGridMemory.lastFocusedKey = item.fluentKey()
                    // 不用 bringToFront：它绕过 RecyclerView 的 ChildHelper 重排子项，
                    // 会让布局/回收与子项顺序脱节（滚动错位）；z 序靠 translationZ 已足够
                    onFocusNearEnd(bindingAdapterPosition)
                    prefetchNextRow(bindingAdapterPosition)
                }
            }
            card.setOnKeyListener { view, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                val pos = bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return@setOnKeyListener false
                val col = pos % columns
                // 四个方向全部显式移焦并消费：不退回系统 focusSearch（它会按几何找
                // 视口外预布局行/分类行，触发任意偏移滚动，整页窜动）。长按连按的
                // ACTION_DOWN 重复事件逐次走一行，滚动增量由 LayoutManager 按行累计
                when (keyCode) {
                    KeyEvent.KEYCODE_MENU -> { onLongPress(item); true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (col > 0) onMoveFocus(pos - 1, 0) // 左边界停住，不丢焦点
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (col < columns - 1 && pos < itemCount - 1) onMoveFocus(pos + 1, 0)
                        true // 右边界停住
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        val target = when {
                            pos + columns < itemCount -> pos + columns // 同列下一行
                            !isLastRow(pos) -> itemCount - 1 // 下一行是残缺末行，落最后一张
                            else -> -1 // 末行停住
                        }
                        if (target >= 0) onMoveFocus(target, 1)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (pos >= columns) {
                            onMoveFocus(pos - columns, -1) // 同列上一行，逐行回第一行
                        } else if (!onExitUp()) {
                            // 首行向上：原生 focusSearch 找不到 Compose 分类 chip（不在 View 树里），
                            // 必须走显式回调交接给 Compose 侧落当前分类；接不走才退回系统搜索/停住不丢焦
                            val up = view.focusSearch(View.FOCUS_UP)
                            if (up != null && up !== view) up.requestFocus()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        /** 回收重置：尺寸回固定行高、背景回非焦点、缩放回 1，复用不改变尺寸 */
        fun resetForRecycle(widthPx: Int, heightPx: Int, posterHeightPx: Int) {
            val lp = card.layoutParams as RecyclerView.LayoutParams
            if (lp.width != widthPx || lp.height != heightPx) {
                lp.width = widthPx
                lp.height = heightPx
                card.layoutParams = lp
            }
            val posterLp = posterBox.layoutParams
            if (posterLp.height != posterHeightPx) {
                posterLp.height = posterHeightPx
                posterBox.layoutParams = posterLp
            }
            card.background = normalBg
            if (card.scaleX != 1f || card.scaleY != 1f) {
                card.animate().cancel()
                card.scaleX = 1f
                card.scaleY = 1f
            }
        }

        fun loadPending() {
            val item = pendingItem ?: return
            pendingItem = null
            loadPoster(item)
        }

        private fun loadPoster(item: VodItem) {
            val parsed = picDataAndHeaders(item.pic)
            if (parsed == null) {
                poster.setImageDrawable(null)
            } else {
                // 按海报实际像素解码（不再统一 480 方图），与预取同尺寸同缓存键
                poster.load(parsed.first) {
                    size(posterWidthPx(), posterHeightPx())
                    crossfade(0)
                    parsed.second?.let { httpHeaders(it) }
                }
            }
        }

        private fun applyFocusStyle(focused: Boolean) {
            // 只描边不缩放、无动画：焦点框与卡片四边严丝合缝，切换只换背景 drawable
            card.background = if (focused) focusedBg else normalBg
            card.translationZ = if (focused) dp(4).toFloat() else 0f
            if (card.scaleX != 1f || card.scaleY != 1f) {
                card.animate().cancel()
                card.scaleX = 1f
                card.scaleY = 1f
            }
        }

        private fun prefetchNextRow(position: Int) {
            // 只预取下一行、限量 columns 张；同一行不重复预取，快速滚动时不预取
            if (position < 0 || loadsPaused) return
            val start = position + columns
            if (start == lastPrefetchStart || start >= itemCount) return
            lastPrefetchStart = start
            val ctx = card.context
            val loader = SingletonImageLoader.get(ctx)
            val end = minOf(start + columns, itemCount)
            for (i in start until end) {
                val parsed = picDataAndHeaders(getItem(i).pic) ?: continue
                loader.enqueue(
                    ImageRequest.Builder(ctx)
                        .data(parsed.first)
                        .size(posterWidthPx(), posterHeightPx())
                        .crossfade(0)
                        .apply { parsed.second?.let { httpHeaders(it) } }
                        .build(),
                )
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<VodItem>() {
            override fun areItemsTheSame(oldItem: VodItem, newItem: VodItem): Boolean =
                oldItem.fluentKey() == newItem.fluentKey()
            override fun areContentsTheSame(oldItem: VodItem, newItem: VodItem): Boolean =
                oldItem == newItem
        }
    }
}
