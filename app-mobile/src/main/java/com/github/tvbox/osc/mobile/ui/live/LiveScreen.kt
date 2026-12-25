package com.github.tvbox.osc.mobile.ui.live

import com.github.tvbox.osc.mobile.ui.adaptive.releaseOrientation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.tvbox.osc.mobile.data.live.LiveConfigStore
import com.github.tvbox.osc.mobile.data.live.LiveUiState
import com.github.tvbox.osc.mobile.data.live.LiveViewModel
import com.github.tvbox.osc.mobile.ui.player.BackgroundPlaybackService
import com.github.tvbox.osc.mobile.ui.player.PlaybackPrefs
import com.github.tvbox.osc.mobile.ui.player.TvFrostedTheme
import com.github.tvbox.osc.mobile.ui.player.panelTvFocusEnabled
import com.github.tvbox.osc.mobile.ui.player.rememberTvFrostedPalette
import com.github.tvbox.osc.mobile.ui.player.tvFrostedGlass
import com.github.tvbox.osc.mobile.ui.component.TvWhitePillButton
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import com.github.tvbox.osc.mobile.ui.component.tvHasFocusRing
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.github.tvbox.osc.mobile.ui.theme.SystemBarIconClaim
import com.github.tvbox.osc.mobile.ui.theme.isTvUi
import com.github.tvbox.osc.mobile.ui.theme.isDarkTone
import com.github.tvbox.osc.mobile.ui.wallpaper.WallpaperStore
import com.github.tvbox.osc.mobile.ui.wallpaper.isActive
import com.github.tvbox.osc.mobile.ui.wallpaper.BaseThemeOverlay
import com.github.tvbox.osc.util.HawkConfig
import com.orhanobut.hawk.Hawk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map

private enum class LiveSheet { None, Lines, Configs, Settings }

private enum class LiveEntryFocus { Channel, Preview, Program }

/** 退全屏焦点守卫状态（不进组合读取，写它不触发重组） */
private class LiveFocusState {
    var channelFocused = false
    var previewFocused = false
    var programFocused = false
    var userMovedAt = 0L
    /** 进全屏前焦点在哪：退全屏落回原处，不再一律甩回频道行 */
    var entry = LiveEntryFocus.Channel
}

/** 频道 Tab：竖屏播放器 + 正在播卡片 + 频道/节目单；点全屏横屏铺满 */
@Composable
fun LiveScreen(
    onFullscreenChanged: (Boolean) -> Unit = {},
    onOpenConfig: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.liveActivity() }
    val vm: LiveViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val revision by LiveConfigStore.revision.collectAsStateWithLifecycle()
    val wallpaper by WallpaperStore.state.collectAsStateWithLifecycle()
    val wallpaperActive = wallpaper.isActive
    val player = remember(context) { LivePlayer(context) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var pip by remember { mutableStateOf(false) }
    // 0 横屏，1 竖屏全屏
    var portraitFull by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(LiveSheet.None) }
    var unlockGroup by remember { mutableStateOf<Int?>(null) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val tv = isTvUi()
    // TV 三栏焦点落点：频道栏正在播那行 / 左栏小窗信息行 / 节目单直播中那行
    val channelFocus = remember { FocusRequester() }
    val previewFocus = remember { FocusRequester() }
    val programFocus = remember { FocusRequester() }
    val focusState = remember { LiveFocusState() }
    val onChannelFocusChanged = remember { { focused: Boolean -> focusState.channelFocused = focused } }
    val onPreviewFocusChanged = remember { { focused: Boolean -> focusState.previewFocused = focused } }
    val onProgramFocusChanged = remember { { focused: Boolean -> focusState.programFocused = focused } }
    // 全屏期间冻结小窗布局边距：导航隐藏/系统栏变化会改 insets，
    // 原隐藏页跟着整页重排、退全屏再排回来，过渡闪跳
    var frozenInsets by remember { mutableStateOf<Triple<Dp, Dp, Dp>?>(null) }
    // 保活后直播页切走只隐藏：隐藏时停播/停轮询/停焦点守卫，可见时恢复当前频道。
    // 等价于原销毁语义（离开即停、回来重播当前台），只是播放器与频道列表不再重建。
    val pageVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current

    LaunchedEffect(revision, pageVisible) { if (pageVisible) vm.ensureLoaded() }

    DisposableEffect(player) {
        player.onStall = { wasPlaying -> vm.onPlaybackStalled(wasPlaying) }
        player.onStarted = { vm.onPlaybackStarted() }
        onDispose {
            Hawk.put(HawkConfig.PLAYER_IS_LIVE, false)
            BackgroundPlaybackService.disable(context, player)
            player.release()
        }
    }
    // 每次重新加载配置后 playerType / 比例可能变了，先套内核，套完把正在播的地址接回去。
    // 保活返回不重复套内核（applyConfig 会 release+init 播放器，是进页重活）：
    // 只在 groups 真换了一份且页面可见时套，隐藏期间换的配置等可见时补套。
    var appliedGroups by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(state.groups, pageVisible) {
        if (!pageVisible || state.groups.isEmpty() || state.groups === appliedGroups) return@LaunchedEffect
        appliedGroups = state.groups
        val pb = state.playback
        player.applyConfig()
        if (pb != null && player.hasSource && !pb.switchDecoder) player.play(pb.url, pb.headers)
    }
    // 直接收集播放请求，确保 Activity 停止重组后通知切台及断线重连仍会应用到播放器。
    // 隐藏时停播并退出收集（切台/重连请求不在后台起播），可见时重新收集、
    // 当前 playback 立即重播，效果与原销毁重建一致。
    LaunchedEffect(player, vm, pageVisible) {
        if (!pageVisible) {
            Hawk.put(HawkConfig.PLAYER_IS_LIVE, false)
            BackgroundPlaybackService.disable(context, player)
            player.stop()
            return@LaunchedEffect
        }
        Hawk.put(HawkConfig.PLAYER_IS_LIVE, true)
        vm.state.map { it.playback }.distinctUntilChangedBy { it?.token }.collect { pb ->
            if (pb == null) {
                player.stop()
            } else if (pb.switchDecoder) {
                if (!player.switchDecoderAndReplay()) vm.onPlaybackStalled()
            } else {
                player.play(pb.url, pb.headers)
            }
        }
    }

    val backgroundPlayback = PlaybackPrefs.backgroundPlay
    val shouldRunBackgroundService = pageVisible && backgroundPlayback && state.playback != null && !state.loading && state.revision == revision
    DisposableEffect(player, shouldRunBackgroundService) {
        if (shouldRunBackgroundService) {
            BackgroundPlaybackService.enable(
                context,
                player,
                title = {
                    val current = vm.state.value
                    listOfNotNull(current.channel?.name, current.currentProgram()?.title)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                },
                previous = vm::previousChannel,
                next = vm::nextChannel,
            )
        } else {
            BackgroundPlaybackService.disable(context, player)
        }
        onDispose { BackgroundPlaybackService.disable(context, player) }
    }

    // 后台播放和小窗共用同一开关策略；仅恢复生命周期主动暂停的播放。
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, player, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.onBackground(
                    keepPlaying = PlaybackPrefs.backgroundPlay || activity?.isInPictureInPictureMode == true ||
                        com.github.tvbox.osc.mobile.ui.player.PipController.inPip,
                )
                Lifecycle.Event.ON_START -> player.onForeground()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(activity, pageVisible, com.github.tvbox.osc.mobile.ui.player.PipController.inPip) {
        if (!pageVisible) return@LaunchedEffect
        while (true) {
            val inPip = com.github.tvbox.osc.mobile.ui.player.PipController.inPip ||
                activity?.isInPictureInPictureMode == true
            if (inPip != pip) pip = inPip
            delay(300)
        }
    }
    // 小窗按钮：上一台 / 播放暂停 / 下一台；自动画中画同样生效
    val pipTarget = remember(player) {
        com.github.tvbox.osc.mobile.ui.player.PipController.Target(
            aspect = { player.videoAspect },
            playing = { player.playing },
            hasPrev = { vm.canPrevious },
            hasNext = { vm.canNext },
            onToggle = { player.togglePlay() },
            onPrev = { vm.previousChannel() },
            onNext = { vm.nextChannel() },
            sourceView = { player.host },
        )
    }
    DisposableEffect(pipTarget) {
        com.github.tvbox.osc.mobile.ui.player.PipController.register(pipTarget)
        onDispose { com.github.tvbox.osc.mobile.ui.player.PipController.unregister(pipTarget) }
    }
    LaunchedEffect(pipTarget, player.playing, player.videoAspect, state.playback?.token) {
        com.github.tvbox.osc.mobile.ui.player.PipController.refresh()
    }

    val immersive = fullscreen || pip
    LaunchedEffect(immersive, pageVisible) { onFullscreenChanged(immersive && pageVisible) }
    LaunchedEffect(fullscreen, portraitFull) {
        // TV 本就是横屏且无系统栏遮挡：藏/显系统栏+请求方向只会改 insets
        // 触发整页重排，进出全屏闪跳，TV 直接跳过
        if (tv) return@LaunchedEffect
        val act = activity ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            act.requestedOrientation = if (portraitFull) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            act.releaseOrientation()
            portraitFull = false
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            onFullscreenChanged(false)
            activity?.let {
                WindowCompat.getInsetsController(it.window, it.window.decorView).show(WindowInsetsCompat.Type.systemBars())
                if (!tv) it.releaseOrientation()
            }
        }
    }
    BackHandler(enabled = pageVisible && fullscreen) { fullscreen = false }
    LaunchedEffect(fullscreen) {
        if (fullscreen) {
            // 小窗开着的底部弹层/密码框进全屏后不可见却还吃返回键，
            // 按返回先关它、画面纹丝不动，就是「退出全屏失灵」
            sheet = LiveSheet.None
            unlockGroup = null
            // 导航行随全屏隐藏、按钮销毁记下待恢复，退全屏重现会抢当前频道行焦点
            com.github.tvbox.osc.mobile.ui.navigation.clearPendingTvNavFocus()
        }
    }
    LaunchedEffect(tv, fullscreen, state.hasData, pageVisible) {
        if (!pageVisible || !tv || fullscreen || !state.hasData) return@LaunchedEffect
        // 退全屏落回进全屏前的位置（频道行/小窗信息行/节目单行），导航只保持
        // 「直播」选中态。顶导航重组后有 250ms pending 恢复、TvFocusMemory
        // 有 350ms 延迟恢复，都会在落焦后抢走，所以核对落点真聚焦并在
        // 约 1.5s 守卫窗内被抢走就补回；用户自己按方向键移动则立刻停守。
        if (state.playGroup >= 0 && state.browseGroup != state.playGroup && !state.isLocked(state.playGroup)) {
            vm.browseGroup(state.playGroup)
        }
        val entry = focusState.entry
        var programTarget = entry == LiveEntryFocus.Program && state.programs.isNotEmpty()
        val target = {
            when {
                entry == LiveEntryFocus.Channel -> channelFocus
                programTarget -> programFocus
                else -> previewFocus
            }
        }
        val targetFocused = {
            when {
                entry == LiveEntryFocus.Channel -> focusState.channelFocused
                programTarget -> focusState.programFocused
                else -> focusState.previewFocused
            }
        }
        focusState.channelFocused = false
        focusState.previewFocused = false
        focusState.programFocused = false
        focusState.userMovedAt = 0L
        val start = System.currentTimeMillis()
        var attempts = 0
        // 不等 60ms：原先退全屏先无焦点一小段，连按方向键会丢/几何乱跳；
        // 立刻落焦、被延迟恢复抢走再补回即可
        while (System.currentTimeMillis() - start < 1500) {
            if (focusState.userMovedAt > start) break
            if (targetFocused() && System.currentTimeMillis() - start > 700) break
            if (!targetFocused()) {
                // 节目单滚远时直播中那行未组合、请求落空：几次不成就回退信息行，不丢焦
                if (programTarget && ++attempts > 4) programTarget = false
                runCatching { target().requestFocus() }
            }
            delay(80)
        }
    }

    val currentState by rememberUpdatedState(state)
    val askUnlockOrBrowse: (Int) -> Unit = { index ->
        if (currentState.isLocked(index)) unlockGroup = index
        vm.browseGroup(index)
    }
    val copyUrl: () -> Unit = {
        val url = currentState.playback?.url.orEmpty()
        if (url.isNotBlank()) {
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?.setPrimaryClip(ClipData.newPlainText("live", url))
            Toast.makeText(context, "播放地址已复制", Toast.LENGTH_SHORT).show()
        }
    }
    val settingsContent: @Composable (LivePalette) -> Unit = { palette ->
        var timeout by remember { mutableIntStateOf(Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 1)) }
        LiveSettingsContent(
            model = LiveSettingsModel(
                scale = player.scale,
                decoder = player.decoder,
                timeout = timeout,
                speed = player.speed,
                showSpeed = currentState.replay != null,
                url = currentState.playback?.url.orEmpty(),
            ),
            palette = palette,
            onScale = player::changeScale,
            onDecoder = player::changeDecoder,
            onTimeout = {
                timeout = it
                Hawk.put(HawkConfig.LIVE_CONNECT_TIMEOUT, it)
            },
            onSpeed = player::changeSpeed,
            onCopyUrl = copyUrl,
        )
    }
    // remember 住 actions：原每次重组新建整套 lambda，下游所有行/面板都无法跳过重组
    val actions = remember(vm, player, tv) { LiveActions(
        toggleFullscreen = {
            if (!fullscreen) {
                focusState.entry = when {
                    focusState.programFocused -> LiveEntryFocus.Program
                    focusState.previewFocused -> LiveEntryFocus.Preview
                    else -> LiveEntryFocus.Channel
                }
            }
            fullscreen = !fullscreen
        },
        browseGroup = askUnlockOrBrowse,
        selectChannel = { group, channel ->
            vm.selectChannel(group, channel)
            if (tv) {
                focusState.entry = LiveEntryFocus.Channel
                fullscreen = true
            }
        },
        toggleFavorite = vm::toggleFavorite,
        selectLine = vm::selectLine,
        previous = vm::previousChannel,
        next = vm::nextChannel,
        canPrevious = { vm.canPrevious },
        canNext = { vm.canNext },
        replay = { program ->
            vm.playReplay(program)?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                ?: Toast.makeText(context, "开始回看：${program.title}", Toast.LENGTH_SHORT).show()
        },
        selectEpgDay = vm::selectEpgDay,
        resumeLive = {
            vm.resumeLive()
            Toast.makeText(context, "已返回直播", Toast.LENGTH_SHORT).show()
        },
        retry = vm::retry,
        toggleDarkLogo = vm::toggleDarkLogo,
        openLines = { sheet = LiveSheet.Lines },
        rotate = { portraitFull = !portraitFull },
        settings = settingsContent,
    ) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarBg = MaterialTheme.colorScheme.background
    val showPlayer = state.hasConfig && (state.hasData || state.playback != null)
    // 播放器顶在状态栏下，非壁纸模式下状态栏随主题底色并匹配图标明暗
    if (!wallpaperActive && !immersive && state.hasConfig && (showPlayer || state.loading)) {
        SystemBarIconClaim(lightIcons = statusBarBg.isDarkTone())
    }

    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            // 只记录不拦截：焦点已在当前频道行时用户按方向键 = 主动移动，退全屏守卫停手
            if (!fullscreen && e.type == KeyEventType.KeyDown &&
                (focusState.channelFocused || focusState.previewFocused || focusState.programFocused) &&
                (e.key == Key.DirectionUp || e.key == Key.DirectionDown ||
                    e.key == Key.DirectionLeft || e.key == Key.DirectionRight)
            ) {
                focusState.userMovedAt = System.currentTimeMillis()
            }
            false
        },
    ) {
        // 横屏（非全屏）：左边播放器 + 正在播，右边频道/节目单；让出左侧导航栏与右侧安全区
        val railInset = com.github.tvbox.osc.mobile.ui.adaptive.LocalNavRailInset.current
        val rawEndInset = com.github.tvbox.osc.mobile.ui.adaptive.safeEndInset()
        val rawStartInset = if (railInset > 0.dp) railInset else com.github.tvbox.osc.mobile.ui.adaptive.safeStartInset()
        SideEffect { if (!immersive) frozenInsets = Triple(rawStartInset, rawEndInset, statusTop) }
        val frozen = if (immersive) frozenInsets else null
        val startInset = frozen?.first ?: rawStartInset
        val endInset = frozen?.second ?: rawEndInset
        val layoutStatusTop = frozen?.third ?: statusTop
        val split = maxWidth > maxHeight && maxWidth >= 560.dp
        val usableWidth = maxWidth - startInset - endInset
        // 播放器宽度：最多占 60%，并保证下面还放得下一行「正在播」
        val leftWidth = if (split) {
            minOf(usableWidth * 0.6f, (maxHeight - layoutStatusTop - 64.dp) * 16f / 9f).coerceAtLeast(240.dp)
        } else {
            0.dp
        }
        // TV 三栏镜像（Koh 定版）：左预览+台名/节目单（约55%）/ 右分组+频道
        val tvThree = tv && usableWidth >= 720.dp
        val tvHeaderHeight = 52.dp
        val tvGroupWidth = (usableWidth * 0.125f).coerceIn(128.dp, 168.dp) // 分组加宽不截断，频道列相应收紧
        val tvPreviewWidth = minOf(
            usableWidth * 0.57f,
            (maxHeight - layoutStatusTop - tvHeaderHeight - 190.dp).coerceAtLeast(180.dp) * 16f / 9f + 22.dp,
        ).coerceIn(320.dp, usableWidth * 0.60f)
        val tvBrowserWidth = (usableWidth - tvPreviewWidth - 1.dp).coerceAtLeast(300.dp)
        // 页面常驻组合、全屏时只藏起来：原 if(!immersive) 把三栏整页移出组合，
        // 进全屏销毁、退全屏整页重组+两条懒列表重建+台标重解码，又卡又丢焦点落点。
        // 现在进出只切播放层尺寸，列表滚动/落点行节点都保留；隐藏期不绘制
        // （原 alpha0 图层仍录制整页绘制命令）、onEnter Cancel 挡方向键、语义清空。
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (immersive) {
                        Modifier
                            .drawWithContent { }
                            .focusGroup()
                            .focusProperties {
                                canFocus = false
                                onEnter = { FocusRequester.Cancel }
                            }
                            .clearAndSetSemantics { }
                    } else {
                        Modifier
                    },
                ),
        ) {
            val pagePadding = Modifier.padding(start = startInset, end = endInset)
            when {
                !state.hasConfig -> EmptyState(
                    icon = Icons.Rounded.LiveTv,
                    title = "还没有直播源",
                    subtitle = "支持 TVBox 直播配置、m3u / txt 订阅和本地文件",
                    action = "添加直播源",
                    onAction = onOpenConfig,
                    modifier = pagePadding.padding(top = layoutStatusTop),
                )
                !state.hasData && state.loading -> Box(pagePadding) {
                    LoadingSkeleton(layoutStatusTop, state.configName, wallpaperActive)
                }
                !state.hasData && state.error.isNotEmpty() -> EmptyState(
                    icon = Icons.Rounded.CloudOff,
                    title = "直播源加载失败",
                    subtitle = state.error,
                    action = "重新加载",
                    onAction = { vm.load(force = true) },
                    secondary = "切换直播源" to { sheet = LiveSheet.Configs },
                    modifier = pagePadding.padding(top = layoutStatusTop),
                )
                else -> Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(layoutStatusTop)
                            .then(if (wallpaperActive) Modifier else Modifier.background(statusBarBg)),
                    )
                    val strip: @Composable () -> Unit = {
                        ChannelStrip(
                            state = state,
                            player = player,
                            onLines = { sheet = LiveSheet.Lines },
                            onSettings = { sheet = LiveSheet.Settings },
                            onPrograms = {
                                // TV 三栏：小窗信息行确认 = 全屏放大（下键进节目单上下看）；
                                // 非三栏保持原样，点整行切到节目单页
                                if (tvThree) { focusState.entry = LiveEntryFocus.Preview; fullscreen = true } else page = 1
                            },
                            onResumeLive = actions.resumeLive,
                            // TV 三栏左栏落点：分组栏左键先落这里，不再直接全屏
                            previewFocus = if (tvThree) previewFocus else null,
                            onPreviewLeftExit = if (tvThree) ({ focusState.entry = LiveEntryFocus.Preview; fullscreen = true }) else null,
                            onPreviewFocusChanged = if (tvThree) onPreviewFocusChanged else null,
                            previewRightFocus = if (tvThree) channelFocus else null,
                            // 节目单为空时下键停在信息行，不几何乱跳到右栏
                            previewDownTrap = tvThree && state.programs.isEmpty(),
                        )
                    }
                    val browser: @Composable (Modifier) -> Unit = { modifier ->
                        BrowserPanel(
                            state = state,
                            page = page,
                            onPage = { page = it },
                            actions = actions,
                            onConfigs = { sheet = LiveSheet.Configs },
                            onRefresh = { vm.load(force = true) },
                            onManage = onOpenConfig,
                            modifier = modifier,
                        )
                    }
                    if (tvThree) {
                        // 顶栏：直播标题 + 直播源切换/刷新/直播配置（原 BrowserPanel 头部功能不丢）
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(tvHeaderHeight)
                                .then(pagePadding)
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "直播",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(16.dp))
                            Row(
                                Modifier
                                    .widthIn(max = 320.dp)
                                    .tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f, outlineInset = 2.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(999.dp))
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null,
                                    ) { sheet = LiveSheet.Configs }
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    listOfNotNull(
                                        state.configName.ifBlank { null },
                                        state.variants.getOrNull(state.variantIndex)?.takeIf { state.variants.size > 1 },
                                    ).joinToString(" · ").ifBlank { "直播源" },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    Icons.Rounded.ExpandMore, "切换直播源",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            PanelIcon(Icons.Rounded.Refresh, "刷新") { vm.load(force = true) }
                            Spacer(Modifier.width(12.dp))
                            PanelIcon(Icons.Rounded.Settings, "直播配置", onOpenConfig)
                        }
                        Row(Modifier.fillMaxWidth().weight(1f).then(pagePadding)) {
                            Column(
                                Modifier
                                    .width(tvPreviewWidth)
                                    .fillMaxHeight()
                                    .padding(start = 12.dp, end = 10.dp, bottom = 12.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    // 实心底（原黑26%半透明大面积叠层，滚动节目单时整栏 alpha 混合）
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                            ) {
                                // 预览占位：播放器节点叠在这里，全屏时同一节点铺满不重建
                                Spacer(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                                strip()
                                ProgramList(
                                    programs = state.programs,
                                    epgLoading = state.epgLoading,
                                    epgDay = state.epgDay,
                                    replay = state.replay,
                                    supportsCatchup = state.supportsCatchup,
                                    palette = themePalette(),
                                    onReplay = actions.replay,
                                    onResumeLive = actions.resumeLive,
                                    onSelectDay = actions.selectEpgDay,
                                    modifier = Modifier.weight(1f),
                                    bottomPadding = com.github.tvbox.osc.mobile.ui.adaptive.bottomNavClearance(24.dp),
                                    tvFocus = true,
                                    firstFocus = programFocus,
                                    onFirstFocusChanged = onProgramFocusChanged,
                                    rightFocus = channelFocus,
                                    onLeftExit = { focusState.entry = LiveEntryFocus.Program; fullscreen = true },
                                )
                            }
                            Box(
                                Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )
                            ChannelBrowser(
                                state = state,
                                palette = themePalette(),
                                onBrowseGroup = actions.browseGroup,
                                onSelectChannel = actions.selectChannel,
                                onToggleFavorite = actions.toggleFavorite,
                                modifier = Modifier
                                    .width(tvBrowserWidth)
                                    .fillMaxHeight(),
                                railWidth = tvGroupWidth,
                                bottomPadding = com.github.tvbox.osc.mobile.ui.adaptive.bottomNavClearance(24.dp),
                                tvFocus = true,
                                // 频道左键到分组、分组左键到左栏小窗信息行（可上下进节目单），
                                // 在信息行确认/左键才全屏，不再左键直接全屏
                                leftFocus = previewFocus,
                                channelFocus = channelFocus,
                                onChannelFocusChanged = onChannelFocusChanged,
                            )
                        }
                    } else if (split) {
                        Row(Modifier.fillMaxSize().then(pagePadding)) {
                            Column(
                                Modifier
                                    .width(leftWidth)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                // 播放器叠在这块占位上，全屏时同一个节点直接铺满，切换不重建画面
                                Spacer(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                                strip()
                            }
                            Box(
                                Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )
                            browser(Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        Column(Modifier.fillMaxSize().then(pagePadding)) {
                            // 播放器叠在这块占位上，全屏时同一个节点直接铺满，切换不重建画面
                            Spacer(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                            strip()
                            browser(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (showPlayer) {
            LivePlayerView(
                player = player,
                state = state,
                fullscreen = immersive,
                pip = pip,
                actions = actions,
                modifier = when {
                    immersive -> Modifier.fillMaxSize()
                    tvThree -> Modifier
                        .padding(
                            start = startInset + 12.dp,
                            top = layoutStatusTop + tvHeaderHeight,
                        )
                        .width(tvPreviewWidth - 22.dp)
                        .aspectRatio(16f / 9f)
                    split -> Modifier
                        .padding(start = startInset, top = layoutStatusTop)
                        .width(leftWidth)
                        .aspectRatio(16f / 9f)
                    else -> Modifier
                        .padding(start = startInset, top = layoutStatusTop, end = endInset)
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                },
            )
        }
    }

    if (sheet != LiveSheet.None && !immersive) {
        LiveBottomSheet(
            sheet = sheet,
            state = state,
            onDismiss = { sheet = LiveSheet.None },
            onSelectLine = {
                vm.selectLine(it)
                sheet = LiveSheet.None
            },
            onSelectConfig = {
                vm.selectConfig(it)
                sheet = LiveSheet.None
            },
            onSelectVariant = {
                vm.selectVariant(it)
                sheet = LiveSheet.None
            },
            onManage = {
                sheet = LiveSheet.None
                onOpenConfig()
            },
            settings = { settingsContent(themePalette()) },
        )
    }
    unlockGroup?.let { index ->
        PasswordDialog(
            groupName = state.groups.getOrNull(index)?.name.orEmpty(),
            onDismiss = { unlockGroup = null },
            onConfirm = { pwd ->
                if (vm.unlock(index, pwd)) {
                    unlockGroup = null
                    true
                } else false
            },
        )
    }
}

/** 底部悬浮导航胶囊让位 */
private val NAV_CLEARANCE = 112.dp

// ---------------------------------------------------------------- 正在播

/**
 * 播放器下的一行频道信息：台标 + 频道名 + 当前节目，右侧线路 / 设置；
 * 底边细线是当前节目的播出进度。非三栏点整行切到节目单；
 * TV 三栏它是左栏焦点落点：确认全屏、左键全屏、下键进节目单、右键回频道。
 */
@Composable
private fun ChannelStrip(
    state: LiveUiState,
    player: LivePlayer,
    onLines: () -> Unit,
    onSettings: () -> Unit,
    onPrograms: () -> Unit,
    onResumeLive: () -> Unit,
    previewFocus: FocusRequester? = null,
    onPreviewFocusChanged: ((Boolean) -> Unit)? = null,
    onPreviewLeftExit: (() -> Unit)? = null,
    previewRightFocus: FocusRequester? = null,
    previewDownTrap: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val channel = state.channel
    val replay = state.replay
    val program = replay ?: state.currentProgram()
    Column(
        Modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainer)
            .then(
                // 焦点在本行或行内线路/设置钮时左键都全屏（与节目单区左键出口一致）
                if (onPreviewLeftExit != null) Modifier.onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) {
                        onPreviewLeftExit(); true
                    } else false
                } else Modifier,
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(previewFocus?.let { Modifier.focusRequester(it) } ?: Modifier)
                .onFocusChanged { onPreviewFocusChanged?.invoke(it.isFocused) }
                .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
                .then(
                    if (previewFocus != null) Modifier.focusProperties {
                        if (previewRightFocus != null) right = previewRightFocus
                        if (previewDownTrap) down = previewFocus
                    } else Modifier,
                )
                .clickable(onClick = onPrograms)
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogo(state.logo, channel?.name.orEmpty(), 34.dp, state.darkLogo)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        channel?.name ?: "正在载入频道…",
                        color = scheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (state.supportsCatchup && replay == null) {
                        Spacer(Modifier.width(6.dp))
                        TinyTag("可回看")
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        replay != null -> "回看 · ${replay.timeRange()} ${replay.title}"
                        program != null -> "${program.title} · ${program.timeRange()}"
                        state.epgLoading -> "节目单加载中…"
                        else -> listOfNotNull(state.playingGroup?.name, player.videoSize.ifEmpty { null }).joinToString(" · ")
                    },
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            if (replay != null) {
                StripChip("返回直播", Icons.Rounded.LiveTv, highlighted = true, onClick = onResumeLive)
            } else if (state.lineCount > 1) {
                StripChip("线路 ${state.playLine + 1}/${state.lineCount}", Icons.AutoMirrored.Rounded.AltRoute, onClick = onLines)
            }
            Box(
                Modifier
                    .size(40.dp)
                    .tvFocusHighlight(CircleShape, scaleAmount = 1f, outlineInset = 2.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tune, "播放设置", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        // 30s 时钟隔离在进度条小组件里：原 now 在 ChannelStrip 顶层，每30s整行重组
        StripProgress(program = if (replay == null) program else null)
    }
}

@Composable
private fun StripProgress(program: com.github.tvbox.osc.mobile.data.live.LiveEpgProgram?) {
    val scheme = MaterialTheme.colorScheme
    var now by remember { mutableStateOf(java.util.Date()) }
    LaunchedEffect(program) {
        while (true) {
            now = java.util.Date()
            delay(30_000)
        }
    }
    val progress = program?.progress(now)
    Box(Modifier.fillMaxWidth().height(2.dp).background(scheme.outlineVariant)) {
        if (progress != null) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(scheme.primary))
        }
    }
}

@Composable
private fun StripChip(label: String, icon: ImageVector, highlighted: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = if (highlighted) scheme.primary else scheme.onSurface
    Row(
        Modifier
            .tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f, outlineInset = 2.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) scheme.primary.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ---------------------------------------------------------------- 频道 / 节目单

/** 频道 / 节目单切换栏，右侧收纳直播源切换、刷新、配置入口 */
@Composable
private fun BrowserPanel(
    state: LiveUiState,
    page: Int,
    onPage: (Int) -> Unit,
    actions: LiveActions,
    onConfigs: () -> Unit,
    onRefresh: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = themePalette()
    Column(modifier.fillMaxWidth().background(scheme.surfaceContainer)) {
        Row(
            Modifier.fillMaxWidth().height(46.dp).padding(start = 4.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentTab("频道", page == 0) { onPage(0) }
            SegmentTab("节目单", page == 1) { onPage(1) }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .widthIn(max = 150.dp)
                    .tvFocusHighlight(RoundedCornerShape(999.dp), scaleAmount = 1f, outlineInset = 2.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onConfigs)
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    listOfNotNull(
                        state.configName.ifBlank { null },
                        state.variants.getOrNull(state.variantIndex)?.takeIf { state.variants.size > 1 },
                    ).joinToString(" · ").ifBlank { "直播源" },
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.ExpandMore, "切换直播源", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
            PanelIcon(Icons.Rounded.Refresh, "刷新", onRefresh)
            PanelIcon(Icons.Rounded.Settings, "直播配置", onManage)
        }
        Box(Modifier.fillMaxWidth().height(1.dp)) {
            Box(Modifier.fillMaxSize().background(scheme.outlineVariant.copy(alpha = 0.6f)))
            if (state.loading) {
                LinearProgressIndicator(Modifier.fillMaxSize(), color = scheme.primary, trackColor = Color.Transparent)
            }
        }
        AnimatedContent(
            targetState = page,
            transitionSpec = { androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None },
            label = "livePage",
            modifier = Modifier.weight(1f),
        ) { p ->
            if (p == 0) {
                ChannelBrowser(
                    state = state,
                    palette = palette,
                    onBrowseGroup = actions.browseGroup,
                    onSelectChannel = actions.selectChannel,
                    onToggleFavorite = actions.toggleFavorite,
                    modifier = Modifier.fillMaxSize(),
                    bottomPadding = com.github.tvbox.osc.mobile.ui.adaptive.bottomNavClearance(NAV_CLEARANCE),
                )
            } else {
                ProgramList(
                    programs = state.programs,
                    epgLoading = state.epgLoading,
                    epgDay = state.epgDay,
                    replay = state.replay,
                    supportsCatchup = state.supportsCatchup,
                    palette = palette,
                    onReplay = actions.replay,
                    onResumeLive = actions.resumeLive,
                    onSelectDay = actions.selectEpgDay,
                    modifier = Modifier.fillMaxSize(),
                    bottomPadding = com.github.tvbox.osc.mobile.ui.adaptive.bottomNavClearance(NAV_CLEARANCE),
                )
            }
        }
    }
}

@Composable
private fun PanelIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .tvFocusHighlight(CircleShape, scaleAmount = 1f, outlineInset = 2.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun SegmentTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val width = if (selected) 16.dp else 0.dp
    val color = if (selected) scheme.onSurface else scheme.onSurfaceVariant
    Column(
        Modifier
            .tvFocusHighlight(RoundedCornerShape(10.dp), scaleAmount = 1f, outlineInset = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = color, fontSize = 15.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        Box(Modifier.width(width).height(3.dp).clip(RoundedCornerShape(2.dp)).background(scheme.primary))
    }
}

// ---------------------------------------------------------------- 空态 / 骨架

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: String,
    onAction: () -> Unit,
    secondary: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    // TV 空状态：主按钮统一白焦点（不再青底），可见时落焦；
    // 上键直达导航「直播」——按钮居中，几何搜索按中心距会落到「历史」
    val actionFocus = remember { FocusRequester() }
    val pageVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    var wasVisible by remember { mutableStateOf(pageVisible) }
    LaunchedEffect(pageVisible) {
        // 只在从隐藏变可见时落焦（切 tab 回来/直播源配置返回），首次进页靠导航下键几何落点
        val returning = pageVisible && !wasVisible
        wasVisible = pageVisible
        if (!returning || !isTvUi()) return@LaunchedEffect
        delay(150)
        if (com.github.tvbox.osc.mobile.ui.navigation.hasPendingTvNavFocus()) return@LaunchedEffect
        runCatching { actionFocus.requestFocus() }
    }
    val upToNav = Modifier.onPreviewKeyEvent { event ->
        if (isTvUi() && event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
            com.github.tvbox.osc.mobile.ui.navigation.requestTvNavFocusNow("channel")
            true
        } else false
    }
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp).padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, color = scheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
        Spacer(Modifier.height(22.dp))
        TvWhitePillButton(action, onAction, Modifier.focusRequester(actionFocus).then(upToNav))
        if (secondary != null) {
            Spacer(Modifier.height(10.dp))
            // 次按钮上键先回主按钮（几何），不能也直达导航跳过主按钮
            TvWhitePillButton(secondary.first, secondary.second)
        }
    }
}

@Composable
private fun LoadingSkeleton(statusTop: Dp, configName: String, wallpaperActive: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val block = scheme.onSurface.copy(alpha = 0.06f)
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(statusTop)
                .then(if (wallpaperActive) Modifier else Modifier.background(scheme.background)),
        )
        // 横屏时 16:9 占位按屏高收窄，不顶出屏幕
        val landscape = com.github.tvbox.osc.mobile.ui.adaptive.windowLayout().landscape
        Box(
            Modifier
                .then(if (landscape) Modifier.fillMaxWidth(0.6f) else Modifier.fillMaxWidth())
                .aspectRatio(16f / 9f)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(Modifier.size(26.dp), color = Color.White.copy(alpha = 0.8f), strokeWidth = 2.4.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (configName.isNotBlank()) "正在加载「$configName」" else "正在加载直播源…",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                )
            }
        }
        Column(Modifier.fillMaxSize().background(scheme.surfaceContainer).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp, 34.dp).clip(RoundedCornerShape(9.dp)).background(block))
                Spacer(Modifier.width(10.dp))
                Column {
                    Box(Modifier.size(120.dp, 15.dp).clip(RoundedCornerShape(6.dp)).background(block))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.size(180.dp, 11.dp).clip(RoundedCornerShape(6.dp)).background(block))
                }
            }
            Spacer(Modifier.height(22.dp))
            repeat(8) {
                Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp, 20.dp).clip(RoundedCornerShape(6.dp)).background(block))
                    Spacer(Modifier.width(20.dp))
                    Box(Modifier.size(46.dp, 32.dp).clip(RoundedCornerShape(8.dp)).background(block))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).height(15.dp).clip(RoundedCornerShape(6.dp)).background(block))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 底部弹层

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveBottomSheet(
    sheet: LiveSheet,
    state: LiveUiState,
    onDismiss: () -> Unit,
    onSelectLine: (Int) -> Unit,
    onSelectConfig: (String) -> Unit,
    onSelectVariant: (Int) -> Unit,
    onManage: () -> Unit,
    settings: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = com.github.tvbox.osc.mobile.ui.adaptive.adaptiveSheetHeight(0.72f)
    BaseThemeOverlay {
        val scheme = MaterialTheme.colorScheme
        val tvFrosted = panelTvFocusEnabled()
        val frosted = rememberTvFrostedPalette()
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = if (tvFrosted) Color.Transparent else scheme.surface,
            contentColor = if (tvFrosted) frosted.label else scheme.onSurface,
            shape = sheetShape,
            dragHandle = if (tvFrosted) {
                {}
            } else {
                { androidx.compose.material3.BottomSheetDefaults.DragHandle() }
            },
        ) {
          TvFrostedTheme(frosted, enabled = tvFrosted) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxHeight)
                    .then(if (tvFrosted) Modifier.tvFrostedGlass(sheetShape, frosted) else Modifier)
                    .navigationBarsPadding(),
            ) {
                if (tvFrosted) {
                    Box(
                        Modifier.align(Alignment.CenterHorizontally)
                            .padding(top = 10.dp, bottom = 6.dp).size(width = 42.dp, height = 5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(frosted.secondary.copy(alpha = 0.35f)),
                    )
                }
                when (sheet) {
                    LiveSheet.Lines -> {
                        SheetTitle("切换线路", state.channel?.name.orEmpty())
                        // 打开落当前线路行 + 白框；原来没传 tvFocus，遥控进弹层无可见焦点
                        val lineFocus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { delay(120); runCatching { lineFocus.requestFocus() } }
                        LineList(state, themePalette(), onSelectLine, Modifier.fillMaxWidth(), tvFocus = true, targetFocus = lineFocus)
                    }
                    LiveSheet.Settings -> {
                        SheetTitle("播放设置", state.channel?.name.orEmpty())
                        val settingsFocus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { delay(120); runCatching { settingsFocus.requestFocus() } }
                        Column(
                            Modifier.focusRequester(settingsFocus).focusGroup()
                                .focusProperties { canFocus = false }
                                .verticalScroll(rememberScrollState()),
                        ) { settings() }
                    }
                    LiveSheet.Configs -> ConfigSwitcher(state, onSelectConfig, onSelectVariant, onManage)
                    LiveSheet.None -> Unit
                }
            }
          }
        }
    }
}

@Composable
private fun SheetTitle(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = scheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun ConfigSwitcher(
    state: LiveUiState,
    onSelectConfig: (String) -> Unit,
    onSelectVariant: (Int) -> Unit,
    onManage: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val configs by LiveConfigStore.configs.collectAsStateWithLifecycle()
    val currentId by LiveConfigStore.currentId.collectAsStateWithLifecycle()
    // 打开落当前直播源行（有子配置先落当前子配置），关弹层靠行上的焦点登记原位恢复
    val currentFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { currentFocus.requestFocus() } }
    SheetTitle("切换直播源", "当前：${state.configName}") {
        TextButton(onClick = onManage, modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp))) {
            Icon(Icons.Rounded.Tune, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("管理")
        }
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.variants.size > 1) {
            item {
                Text("子配置", color = scheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
            }
            items(state.variants.size) { i ->
                ConfigRow(
                    icon = Icons.AutoMirrored.Rounded.AltRoute,
                    title = state.variants[i],
                    subtitle = "lives[$i]",
                    current = i == state.variantIndex,
                    pending = false,
                    focusRequester = if (i == state.variantIndex) currentFocus else null,
                    onClick = { onSelectVariant(i) },
                )
            }
            item {
                Text("直播源", color = scheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp))
            }
        }
        if (configs.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text("还没有直播源", color = scheme.outline, fontSize = 13.sp)
                }
            }
        }
        items(configs, key = { it.id }) { entry ->
            ConfigRow(
                icon = if (entry.isLocal) Icons.Rounded.Folder else Icons.Rounded.Language,
                title = entry.name,
                subtitle = "${entry.sourceTag} · ${entry.formatTag}",
                current = entry.id == currentId,
                pending = state.loading && entry.id == state.pendingConfigId,
                focusRequester = if (entry.id == currentId && state.variants.size <= 1) currentFocus else null,
                onClick = { onSelectConfig(entry.id) },
            )
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(RoundedCornerShape(14.dp), scaleAmount = 1f, outlineInset = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, scheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable(onClick = onManage)
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Add, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加直播源", color = scheme.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ConfigRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    current: Boolean,
    pending: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .tvFocusHighlight(RoundedCornerShape(14.dp), scaleAmount = 1f, outlineInset = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (current) scheme.primary.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.10f))
            .then(if (current) Modifier.border(1.dp, scheme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(if (current) scheme.primary else scheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (current) scheme.onPrimary else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = if (current) scheme.primary else scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
        }
        when {
            pending -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            current -> Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

// ---------------------------------------------------------------- 密码

@Composable
private fun PasswordDialog(groupName: String, onDismiss: () -> Unit, onConfirm: (String) -> Boolean) {
    var value by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); runCatching { fieldFocus.requestFocus() } }
    BaseThemeOverlay {
        val scheme = MaterialTheme.colorScheme
        val tvFrosted = panelTvFocusEnabled()
        val frosted = rememberTvFrostedPalette()
        TvFrostedTheme(frosted, enabled = tvFrosted) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = if (tvFrosted) Modifier.tvFrostedGlass(RoundedCornerShape(26.dp), frosted) else Modifier,
            containerColor = if (tvFrosted) Color.Transparent else scheme.surface,
            title = { Text("解锁 $groupName", color = if (tvFrosted) frosted.label else scheme.onSurface) },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        wrong = false
                    },
                    singleLine = true,
                    isError = wrong,
                    label = { Text("分组密码") },
                    supportingText = if (wrong) ({ Text("密码不正确") }) else null,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus).tvHasFocusRing(RoundedCornerShape(12.dp)),
                )
            },
            confirmButton = {
                TextButton(onClick = { if (!onConfirm(value)) wrong = true }, modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp))) { Text("解锁") }
            },
            dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp))) { Text("取消") } },
        )
        }
    }
}
