package com.github.tvbox.osc.mobile.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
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
import coil3.dispose
import coil3.load
import coil3.network.httpHeaders
import coil3.request.crossfade
import com.github.tvbox.osc.mobile.data.VodItem
import com.github.tvbox.osc.mobile.ui.image.picDataAndHeaders
import com.github.tvbox.osc.mobile.ui.image.picPrefetchRequest
import com.github.tvbox.osc.mobile.ui.image.prefetchPics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 流畅版原生海报墙：Android View + RecyclerView（Leanback/蜂蜜/FongMi 同款骨架）。
 * - 固定尺寸、itemAnimator=null、DiffUtil，只重绑变化的卡
 * - 焦点只描边不缩放：白描边只包海报图（posterBox 前景层），标题在框外；
 *   海报按同圆角裁切不露方尖角；单焦点框，无阴影/柔光/动画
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
 * - 海报按卡片实际像素解码；焦点落定/滚动停稳后防抖预解码下一行（限一行、并发≤2、
 *   与绑定同尺寸同缓存键直接命中，新行顶掉旧批次、快速滚动取消），不抢焦点不抢可见图带宽；
 *   快速滚动时暂停新图加载、停稳再补；Coil 内存+磁盘缓存默认开启，无交叉淡入
 * - 所有 dp/sp 按 Compose LocalDensity 换算成 px，与外层 Compose 布局同一把尺，
 *   不受原生 resources 密度与 Compose 自适应密度不一致的影响
 */
internal object FluentGridMemory {
    // 按分类/文件夹层分开记焦点：进抖音等文件夹层再返回，落回父层原海报，
    // 不被子层焦点覆盖（原全局一个 key，返回后父层找不到、焦点丢/跳顶）
    val focusedByScope = mutableMapOf<String, String>()
    var currentScope: String = ""
    var lastFocusedKey: String?
        get() = focusedByScope[currentScope]
        set(value) { if (value != null) focusedByScope[currentScope] = value }
    var lastScrollIndex: Int = 0
    /**
     * 焦点当前归海报墙（卡片聚焦过、还没上到分类行）。
     * 进文件夹层（星河共影点抖音）时旧墙卸载、焦点被系统收走，新墙首批数据到时
     * 若该层从没记过焦点（restoreKey 为空）旧版不落焦，整页封面无白框；
     * 靠这个标志区分「从卡片点进来的」与「在分类行切分类」：前者落回首卡/记忆卡，
     * 后者不抢分类行焦点。分类 chip 获焦、上键回分类行时清掉。
     */
    var gridOwnsFocus: Boolean = false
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
    val pageVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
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
                // 连按追赶：目标行未布局时焦点还停旧卡，下一记按键若按旧卡位置算
                // 会重复移同一行、按键被吞。记下待落目标，后续按键以它为基准累进。
                adapter.pendingFocusPos = target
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
            // 上键回分类行成功即焦点不再归海报墙（之后切分类不许新墙抢焦）
            val exitUp: () -> Boolean = {
                val ok = onExitUp()
                if (ok) FluentGridMemory.gridOwnsFocus = false
                ok
            }
            adapter = FluentAdapter(
                columns, ratio, pxPerDp, pxPerSp, onItemTap, onItemLongPress, exitUp,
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
                    if (hasFocus) post { restoreFluentFocus(this, adapter, columns) }
                }
                // 焦点落在 RV 本体（详情返回后卡片被回收/重布局、焦点被系统收回本体）时
                // 方向键兜底：本体全宽，系统 focusSearch 向右找不到候选，右键直接失灵——
                // 这正是「返回后右键去不了右边」的根因。任何方向键先把焦点还给记忆海报，
                // 之后卡片自己的显式移焦接管四向。
                setOnKeyListener { _, keyCode, event ->
                    if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                    when (keyCode) {
                        // 空墙（加载失败/暂无数据时焦点误落本体）上键必须能回分类行，
                        // 否则四向全被本体吞掉、整页困死；其余方向停住不逃焦
                        KeyEvent.KEYCODE_DPAD_UP ->
                            if (adapter.itemCount == 0) exitUp() else {
                                restoreFluentFocus(this, adapter, columns); true
                            }
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            restoreFluentFocus(this, adapter, columns)
                            true
                        }
                        else -> false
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
                // 空墙/已卸载不接走：分类行下键要能改走几何搜索落重试钮，
                // 旧版无条件 return true，空状态下键是死键、重试永远够不着
                if (adapter.itemCount == 0 || !rv.isAttachedToWindow) {
                    false
                } else {
                val focused = rv.findFocus()
                if (focused == null || focused === rv) {
                    if (!rv.requestFocus()) restoreFluentFocus(rv, adapter, columns)
                }
                // 焦点已在墙内/正在转交中也算接走，避免连按下键时退回几何搜索乱跳
                true
                }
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
                    // 快速滚动（惯性/拖动）时暂停新图加载并取消在途预解码，停稳后只补当前可见卡
                    adapter.loadsPaused = newState != RecyclerView.SCROLL_STATE_IDLE
                    if (adapter.loadsPaused) {
                        adapter.cancelPrefetch()
                    } else {
                        for (i in 0 until recyclerView.childCount) {
                            (recyclerView.getChildViewHolder(recyclerView.getChildAt(i))
                                as? FluentAdapter.Holder)?.loadPending()
                        }
                        // 停稳再预解码可见区下一行（焦点没进墙、纯滚动时也提前备好）
                        val lm = recyclerView.layoutManager as? GridLayoutManager
                        val lastVisible = lm?.findLastVisibleItemPosition() ?: -1
                        if (lastVisible >= 0) adapter.prefetchNextRow(lastVisible, recyclerView.context)
                    }
                }
            })
            rv.tag = adapter
            rv
        },
        update = { rv ->
            FluentGridMemory.currentScope = restoreScope
            val adapter = rv.tag as FluentAdapter
            // 奇异果布局卸载时把句柄 action 置空，切回海报墙 factory 不重跑，
            // 不在这里重新武装分类行下键就成死键
            if (focusHandle != null && focusHandle.action == null) {
                focusHandle.action = {
                    if (adapter.itemCount == 0 || !rv.isAttachedToWindow) {
                        false
                    } else {
                        val focused = rv.findFocus()
                        if (focused == null || focused === rv) {
                            if (!rv.requestFocus()) restoreFluentFocus(rv, adapter, columns)
                        }
                        true
                    }
                }
            }
            // 保活页被详情/搜索盖住再返回：adapter 不重建，旧版 focusRestored 一次性
            // 标志已是 true，返回后没人恢复焦点，焦点落在 RV 本体/无焦点，右键失灵。
            // 可见性 false→true 翻转时重新武装：先记下离开时的海报，回来逐帧重试落回原卡。
            if (!pageVisible && adapter.wasVisible) {
                val focusedPos = rv.findFocus()
                    ?.let { rv.getChildAdapterPosition(it) }
                    ?.takeIf { it != RecyclerView.NO_POSITION }
                if (focusedPos != null && focusedPos < adapter.itemCount) {
                    FluentGridMemory.lastFocusedKey =
                        adapter.currentList.getOrNull(focusedPos)?.fluentKey()
                }
                adapter.focusRestored = false
            }
            val becameVisible = pageVisible && !adapter.wasVisible
            adapter.wasVisible = pageVisible
            val restoreKey = FluentGridMemory.lastFocusedKey
            // 同一列表引用重复 submitList 只会白跑一轮 DiffUtil（首页重组频繁），直接跳过；
            // 可见性翻转的恢复不依赖 submitList 回调，单独触发
            if (adapter.lastSubmitted !== items) {
                adapter.lastSubmitted = items
                // 换分类/刷新：旧列表的焦点滚动目标作废，别拿旧偏移滚新列表；
                // 加载更多是尾部追加（旧末项还在原位），滚动动画照常跟随不停
                val oldList = adapter.currentList
                val isAppend = oldList.isNotEmpty() && items.size > oldList.size &&
                    items[oldList.size - 1].fluentKey() == oldList.last().fluentKey()
                if (!isAppend) {
                    (rv.layoutManager as? FluentGridLayoutManager)?.cancelFocusScroll()
                }
                // 换分类/刷新后下一行内容变了：旧批次作废，行号去重重置（已解码缓存键去重保留）
                adapter.cancelPrefetch()
                adapter.submitList(items) {
                    // 首次进入/返回后第一批非空数据时把焦点还给离开的那张海报，
                    // 之后加载更多/刷新不再抢焦点（用户已上到分类行时不拽回来）
                    if (!adapter.focusRestored && items.isNotEmpty()) {
                        adapter.focusRestored = true
                        // 从历史/收藏/搜索/导航回来有待恢复导航项：不抢，出来在哪回哪；
                        // 原版无条件恢复原/首海报，把导航落点盖掉
                        // 无记忆但焦点原归海报墙（点文件夹进新层，如星河共影抖音）：
                        // 落首卡出白框，不能整页无焦点；分类行切分类时标志已清，不抢焦
                        if ((restoreKey != null || FluentGridMemory.gridOwnsFocus) &&
                            !com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()
                        ) restoreFluentFocus(rv, adapter, columns)
                    }
                }
            }
            if (becameVisible && items.isNotEmpty()) {
                adapter.focusRestored = true
                if (!com.github.tvbox.osc.mobile.ui.navigation.tvNavSuppressesHomeRestore()) {
                    restoreFluentFocus(rv, adapter, columns)
                }
            }
        },
    )
}

/**
 * 把焦点还给记忆中的原海报（无记忆则首个可见卡）。
 * 返回首页的头几帧 RV 可能还没完成重布局、目标 holder 不存在，单次 post 落焦
 * 会静默失败、焦点停在 RV 本体（右键失灵）；这里逐帧重试到真正落焦为止（上限 15 帧），
 * 已有卡片持有焦点时不抢。
 */
private fun restoreFluentFocus(rv: RecyclerView, adapter: FluentAdapter, columns: Int) {
    if (adapter.itemCount == 0) return
    val focused = rv.findFocus()
    if (focused != null && focused !== rv) return
    val lm = rv.layoutManager as? FluentGridLayoutManager ?: return
    val target = FluentGridMemory.lastFocusedKey
        ?.let { key -> adapter.indexOfKey(key) }
        ?.takeIf { it >= 0 }
        ?: lm.findFirstVisibleItemPosition().coerceAtLeast(0)
    val first = lm.findFirstVisibleItemPosition()
    val last = lm.findLastVisibleItemPosition()
    // 不在可见区才滚，且对齐完整行（末行贴底），不用 scrollToPosition 的任意偏移
    if (target !in first..last) {
        lm.scrollRowAligned(rv, target, columns, adapter.rowPitchPx(), bottomAlign = adapter.isLastRow(target))
    }
    var attempts = 0
    fun tryFocus() {
        val holder = rv.findViewHolderForAdapterPosition(target)
        if (holder != null && holder.itemView.requestFocus() && holder.itemView.isFocused) return
        if (++attempts < 15) rv.postOnAnimation { tryFocus() }
    }
    rv.post { tryFocus() }
}

/**
 * 逐行对齐的焦点滚动：接管 RecyclerView 默认的 requestChildRectangleOnScreen
 * （默认只滚到刚露出来为止，偏移任意、顶行切半、末行不贴底）。
 * 规则：焦点行在视口（padding 盒）内完整可见就不滚；上越界对齐行顶到 paddingTop，
 * 下越界对齐行底到 height-paddingBottom，并把目标偏移吸附到整行倍数（末行吸附到
 * 最大偏移即贴底）。长按连按时以「待滚目标偏移」而非动画中间位置算增量，
 * 每记按键目标正好累进一 pitch；画面用指数跟随动画追目标（只改目标不排队），
 * 不重复累计、不窜、不吞键。
 */
private class FluentGridLayoutManager(context: Context, columns: Int) :
    GridLayoutManager(context, columns) {

    var rowPitchPx: () -> Int = { 0 }
    var totalRows: () -> Int = { 0 }

    /** 焦点滚动的目标偏移；动画未停稳前的新焦点滚动以它为基准算增量（连按逐行累进） */
    private var pendingTargetOffset: Int? = null

    // 平滑滚动动画状态：指数跟随（每帧按剩余距离比例推进），新按键只改目标、
    // 不重启/不排队，速度连续；旧版瞬时 scrollBy 一行半屏跳变就是「不丝滑」，
    // smoothScrollBy 逐行排队重启则是连按追赶不上。tau 38ms：单行约 120ms 停稳，
    // 连按（约 100ms/记）时画面滞后不足半行、松手即停稳，不吞键。
    private var animParent: RecyclerView? = null
    private var animPosPx: Float = 0f
    private var animAppliedPx: Int = 0
    private var animLastFrameNs: Long = 0L
    private var animRunning: Boolean = false
    private val animFrame = object : Choreographer.FrameCallback {
        override fun doFrame(frameNs: Long) {
            val parent = animParent
            val target = pendingTargetOffset
            if (parent == null || target == null || !parent.isAttachedToWindow) {
                animRunning = false
                return
            }
            val dtMs = if (animLastFrameNs == 0L) 16f
                else ((frameNs - animLastFrameNs) / 1_000_000f).coerceIn(1f, 50f)
            animLastFrameNs = frameNs
            val remain = target - animPosPx
            if (kotlin.math.abs(remain) < 1f) {
                val dy = target - animAppliedPx
                if (dy != 0) parent.scrollBy(0, dy)
                pendingTargetOffset = null
                animRunning = false
                animParent = null
                return
            }
            val alpha = 1f - kotlin.math.exp(-dtMs / 38f)
            animPosPx += remain * alpha
            val nextApplied = kotlin.math.round(animPosPx).toInt()
            val dy = nextApplied - animAppliedPx
            if (dy != 0) {
                parent.scrollBy(0, dy)
                animAppliedPx = nextApplied
            }
            // scrollBy 的回调里可能已取消动画（换分类）：别把自己重新挂回去
            if (animRunning) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun startFocusScroll(parent: RecyclerView, fromOffsetPx: Int) {
        if (animRunning && animParent === parent) return // 已在跟随：目标已更新，下一帧自动追
        if (animRunning) Choreographer.getInstance().removeFrameCallback(animFrame)
        animParent = parent
        animPosPx = fromOffsetPx.toFloat()
        animAppliedPx = fromOffsetPx
        animLastFrameNs = 0L
        animRunning = true
        Choreographer.getInstance().postFrameCallback(animFrame)
    }

    /** 停掉焦点滚动动画（瞬时对齐/换数据/卸载时）；不补滚，调用方负责终位 */
    fun cancelFocusScroll() {
        if (animRunning) Choreographer.getInstance().removeFrameCallback(animFrame)
        animRunning = false
        animParent = null
        pendingTargetOffset = null
    }

    fun clearPendingScroll() {
        // 滚动停稳（IDLE）时若动画还在跑说明被外部滚动打断：直接落到目标行对齐，
        // 不能停在半行；动画没跑时只是清标记
        val parent = animParent
        val target = pendingTargetOffset
        if (animRunning && parent != null && target != null && parent.isAttachedToWindow) {
            val dy = target - animAppliedPx
            cancelFocusScroll()
            if (dy != 0) parent.scrollBy(0, dy)
        } else {
            cancelFocusScroll()
        }
    }

    override fun onDetachedFromWindow(view: RecyclerView) {
        cancelFocusScroll()
        super.onDetachedFromWindow(view)
    }

    /** 瞬时把 target 所在行对齐到完整行（顶对齐或底对齐），供未布局移焦/焦点恢复用 */
    fun scrollRowAligned(
        parent: RecyclerView,
        target: Int,
        columns: Int,
        pitchPx: Int,
        bottomAlign: Boolean,
    ) {
        cancelFocusScroll()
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
        if (desired == effectiveOffset) return false
        if (immediate) {
            // 调用方明确要求立即就位（无障碍等）：取消动画瞬时对齐
            cancelFocusScroll()
            parent.scrollBy(0, desired - currentOffset)
            return true
        }
        // 平滑跟随到目标行（见 animFrame）：连按只改目标不排队重启，
        // 焦点先落新卡、白框随画面滑入；from 用实际当前偏移，动画中途改向不跳
        pendingTargetOffset = desired
        startFocusScroll(parent, currentOffset)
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
    /** 上次提交的列表引用：同引用跳过 submitList 的 DiffUtil */
    var lastSubmitted: List<VodItem>? = null
    /** 连按待落焦点位置（目标行未布局时），落焦后清；按键基准以它优先 */
    var pendingFocusPos: Int = -1
    /** 页面可见性上一帧状态：false→true 是详情返回的恢复触发点 */
    var wasVisible: Boolean = true
    private var lastPrefetchStart: Int = -1
    /** 预解码批次：新一行顶掉旧批次，detach/快速滚动取消；不绑焦点、不回主线程刷 UI */
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var prefetchJob: Job? = null
    /** 已预解码过的海报（地址+尺寸）：有界去重，上下反复移焦不重复解码 */
    private val prefetchedKeys = LinkedHashSet<String>()

    fun indexOfKey(key: String): Int = currentList.indexOfFirst { it.fluentKey() == key }

    fun totalRows(): Int = if (itemCount == 0) 0 else (itemCount + columns - 1) / columns

    fun isLastRow(pos: Int): Boolean = pos >= 0 && pos / columns >= totalRows() - 1

    /**
     * 预解码 [position] 所在行下下整行：紧挨可见区的下一行已被 RecyclerView
     * 预布局绑定并在加载（extra layout space），再预解码它只是重复抢解码线程；
     * 备下下行，滚到时绑定直接命中内存缓存。限 columns 张、并发≤2（见 prefetchPics），
     * 与绑定同尺寸同缓存键。防抖 300ms：长按连按/快速移焦只解码最后停稳那一行，
     * 中间行不排队；同行不重复。只进 Coil 缓存，不碰焦点/布局。
     */
    fun prefetchNextRow(position: Int, context: Context) {
        if (position < 0 || loadsPaused || columns <= 0) return
        val start = (position / columns + 2) * columns
        if (start >= itemCount || start == lastPrefetchStart) return
        lastPrefetchStart = start
        prefetchJob?.cancel()
        val widthPx = posterWidthPx()
        val heightPx = posterHeightPx()
        val rowItems = (start until minOf(start + columns, itemCount)).map { getItem(it) }
        prefetchJob = prefetchScope.launch {
            delay(300)
            if (loadsPaused) return@launch
            val pendingKeys = mutableListOf<String>()
            val requests = rowItems.mapNotNull { item ->
                val key = item.pic + "|" + widthPx + "x" + heightPx
                if (item.pic.isBlank() || key in prefetchedKeys) null
                else picPrefetchRequest(context, item.pic, widthPx, heightPx)
                    ?.also { pendingKeys += key }
            }
            prefetchPics(context, requests, maxCount = columns)
            // 整批跑完才记去重：中途被取消的批次下次停稳还能补，不留半成品标记
            prefetchedKeys += pendingKeys
            while (prefetchedKeys.size > columns * 12) {
                prefetchedKeys.remove(prefetchedKeys.first())
            }
        }
    }

    /** 取消在途预解码并允许同行重新触发（快速滚动/换数据/detach 时调用） */
    fun cancelPrefetch() {
        prefetchJob?.cancel()
        prefetchJob = null
        lastPrefetchStart = -1
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        cancelPrefetch()
        super.onDetachedFromRecyclerView(recyclerView)
    }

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
            // 海报图/占位底色按焦点框同圆角（10dp）裁切，不露方形尖角
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                }
            }
            clipToOutline = true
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
        // 焦点白框独立覆盖层：只圈海报图、压在图上层。旧版走 posterBox.foreground，
        // 与 clipToOutline/elevation 叠加时在部分盒子上框被裁掉/不画（抖音分类页无框）；
        // 独立 View 的 background 描边不依赖 foreground 绘制路径，稳出框。
        val frame = View(ctx).apply {
            isFocusable = false
            isClickable = false
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        posterBox.addView(frame)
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
        return Holder(card, posterBox, poster, note, title, frame)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position), position)
    }

    override fun onViewRecycled(holder: Holder) {
        // 取消在途 Coil 请求：只清 drawable 时旧请求完成还会把图画到复用后的卡上（串图）
        holder.poster.dispose()
        holder.poster.setImageDrawable(null)
        holder.boundPicKey = null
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
        private val frame: View,
    ) : RecyclerView.ViewHolder(card) {

        var pendingItem: VodItem? = null
        /** 当前已绑海报（地址+解码尺寸）：同图重绑不重复走 Coil */
        var boundPicKey: String? = null
        /** 焦点样式当前状态：没变就不碰 background/visibility/elevation，避免无谓失效重绘 */
        private var styledFocused: Boolean? = null

        // 卡面底板（海报+标题）常驻 normalBg；焦点框只包海报图：
        // 白描边走 frame 覆盖层的 background 画在海报上层，标题在框外。
        // 描边在 bounds 内侧，不溢出、不被相邻行盖；无阴影（全局纪律）。
        // 三层描边焦点框：外黑 3dp + 白 4dp + 内黑 3dp（总带宽 10dp，只圈海报图）。
        // 白封面（抖音/虎牙 Logo 卡）上纯白框与封面同色看不见（Koh 真机两次反馈），
        // 旧版外黑 2dp+白 3dp 在白底上只剩贴边细黑线仍不明显；内黑线压在白封面上、
        // 白带在深封面/深底上，两边都够粗。无阴影、无灰底。
        private val focusedPosterFg = LayerDrawable(
            arrayOf(
                GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(3), Color.BLACK)
                },
                GradientDrawable().apply {
                    cornerRadius = dp(7).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(4), Color.WHITE)
                },
                GradientDrawable().apply {
                    cornerRadius = dp(4).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(3), Color.BLACK)
                },
            ),
        ).apply {
            setLayerInset(1, dp(3), dp(3), dp(3), dp(3))
            setLayerInset(2, dp(7), dp(7), dp(7), dp(7))
        }
        // 无卡底板/无边框：海报+标题直接落在页面底色上，焦点=海报白框（无阴影）
        private val normalBg = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(Color.TRANSPARENT)
        }

        init {
            // 监听器创建时挂一次、事件时按 bindingAdapterPosition 取当前条目：
            // 旧版每次 bind 新建 4 个闭包并重挂，滚动中新行 6 张卡同帧分配+失效，是掉帧来源之一
            card.background = normalBg
            card.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos in 0 until itemCount) onTap(getItem(pos))
            }
            card.setOnLongClickListener {
                val pos = bindingAdapterPosition
                if (pos in 0 until itemCount) onLongPress(getItem(pos))
                true
            }
            card.setOnFocusChangeListener { _, focused ->
                applyFocusStyle(focused)
                if (focused) {
                    val pos = bindingAdapterPosition
                    if (pos !in 0 until itemCount) return@setOnFocusChangeListener
                    FluentGridMemory.gridOwnsFocus = true
                    if (pos == pendingFocusPos) pendingFocusPos = -1
                    FluentGridMemory.lastFocusedKey = getItem(pos).fluentKey()
                    // 不用 bringToFront：绕过 RecyclerView 的 ChildHelper 重排子项（滚动错位）；
                    // 焦点只白框无阴影，不需要 z 序
                    onFocusNearEnd(pos)
                    prefetchNextRow(pos, card.context)
                }
            }
            card.setOnKeyListener { view, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                // 连按时以待落目标为基准累进，不按还停着的旧卡重复算
                val pos = pendingFocusPos.takeIf { it in 0 until itemCount }
                    ?: bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return@setOnKeyListener false
                val col = pos % columns
                // 四个方向全部显式移焦并消费：不退回系统 focusSearch（它会按几何找
                // 视口外预布局行/分类行，触发任意偏移滚动，整页窜动）。长按连按的
                // ACTION_DOWN 重复事件逐次走一行，滚动目标由 LayoutManager 按行累计
                when (keyCode) {
                    KeyEvent.KEYCODE_MENU -> { onLongPress(getItem(pos)); true }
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

        fun bind(item: VodItem, position: Int) {
            // 文本没变不 setText：setText 触发 ellipsize 重测，回收复用同名/同备注时白测
            if (title.text?.toString() != item.name) title.text = item.name
            val noteText = item.note.ifBlank { item.yearText }
            if (note.text?.toString() != noteText) note.text = noteText
            val noteVis = if (noteText.isBlank()) View.GONE else View.VISIBLE
            if (note.visibility != noteVis) note.visibility = noteVis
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
                // 快速滚动中不启新图，停稳后 loadPending 只补可见卡；旧请求一并取消防串图
                poster.dispose()
                poster.setImageDrawable(null)
                boundPicKey = null
                pendingItem = item
            } else {
                pendingItem = null
                loadPoster(item)
            }
            applyFocusStyle(card.isFocused)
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
            if (card.background !== normalBg) card.background = normalBg
            frame.visibility = View.GONE
            styledFocused = false
            posterBox.elevation = 0f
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
            val w = posterWidthPx()
            val h = posterHeightPx()
            val key = item.pic + "|" + w + "x" + h
            // 同图同尺寸已在卡上（重绑/尺寸修正）不重复走 Coil 解析+入队
            if (key == boundPicKey && poster.drawable != null) return
            boundPicKey = key
            val parsed = picDataAndHeaders(item.pic)
            if (parsed == null) {
                poster.dispose()
                poster.setImageDrawable(null)
            } else {
                // 按海报实际像素解码（不再统一 480 方图），与预取同尺寸同缓存键
                poster.load(parsed.first) {
                    size(w, h)
                    crossfade(0)
                    parsed.second?.let { httpHeaders(it) }
                }
            }
        }

        private fun applyFocusStyle(focused: Boolean) {
            // 只描边不缩放、无动画、无阴影：白框覆盖层只包海报图四边，标题不进框。
            // 状态没变直接返回：bind/focus 每次都碰 background/elevation/translationZ
            // 会让整卡失效重绘，连按时新旧两卡同帧重画海报图
            if (styledFocused == focused) return
            styledFocused = focused
            if (focused) {
                if (frame.background !== focusedPosterFg) frame.background = focusedPosterFg
                frame.visibility = View.VISIBLE
            } else {
                frame.visibility = View.GONE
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
