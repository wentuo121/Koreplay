package com.github.tvbox.osc.mobile.ui.live

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.github.tvbox.osc.mobile.ui.component.tvFocusHighlight
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.tvbox.osc.mobile.data.live.LiveEpgProgram
import com.github.tvbox.osc.mobile.data.live.LiveNotice
import com.github.tvbox.osc.mobile.data.live.LiveUiState
import com.github.tvbox.osc.mobile.ui.component.TvFocusMemory
import com.github.tvbox.osc.mobile.ui.player.PlayerDimOverlay
import com.github.tvbox.osc.mobile.ui.player.rememberPlayerBrightness
import kotlinx.coroutines.delay
import xyz.doikki.videoplayer.player.VideoView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** 页面层能力，播放器和各面板都通过它回调 */
class LiveActions(
    val toggleFullscreen: () -> Unit,
    val browseGroup: (Int) -> Unit,
    val selectChannel: (Int, Int) -> Unit,
    val toggleFavorite: (Int, Int) -> Unit,
    val selectLine: (Int) -> Unit,
    val previous: () -> Unit,
    val next: () -> Unit,
    val canPrevious: () -> Boolean,
    val canNext: () -> Boolean,
    val replay: (LiveEpgProgram) -> Unit,
    val replayReason: (LiveEpgProgram) -> String,
    val selectEpgDay: (String) -> Unit,
    val resumeLive: () -> Unit,
    val retry: () -> Unit,
    val toggleDarkLogo: () -> Unit,
    val openLines: () -> Unit,
    val rotate: () -> Unit,
    val settings: @Composable (LivePalette) -> Unit,
)

enum class FullPanel { None, Channels, Lines, Programs, Settings }

private data class Hud(val icon: ImageVector, val label: String, val progress: Float?)

/**
 * 直播播放器宿主：内嵌和全屏共用同一个 [LivePlayer]，只换外层尺寸和控件层。
 * 控件采用紧凑的手机布局。
 */
@Composable
fun LivePlayerView(
    player: LivePlayer,
    state: LiveUiState,
    fullscreen: Boolean,
    pip: Boolean,
    actions: LiveActions,
    onOpenCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var controls by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(FullPanel.None) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    var seekPreview by remember { mutableFloatStateOf(-1f) }
    var interact by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    // 全屏根焦点：确认/上下键都挂在根节点预览事件上，根没焦点遥控全失效。
    // 注册进 TvFocusMemory：根拿到焦点即推进 focusGeneration，作废 350ms 延迟恢复，
    // 不让它在进全屏/关面板后把焦点抢回旧节点（原根节点没登记，恢复照常触发）。
    val rootFocus = remember { FocusRequester() }
    val rootFocusKey = remember { Any() }
    var rootFocused by remember { mutableStateOf(false) }
    var rootHasFocus by remember { mutableStateOf(false) }
    val rootHasFocusNow by rememberUpdatedState(rootHasFocus)
    DisposableEffect(rootFocusKey) {
        TvFocusMemory.register(rootFocusKey, rootFocus)
        onDispose { TvFocusMemory.disposed(rootFocusKey) }
    }
    // 进全屏 / 关面板：焦点回根。等一帧让隐藏列表 canFocus=false 与抽屉移除先生效，
    // 原固定等 120ms 期间按键全丢、且延迟恢复有机会先抢。已有子节点焦点（底栏钮）不抢。
    LaunchedEffect(fullscreen, panel) {
        if (!fullscreen || panel != FullPanel.None) return@LaunchedEffect
        repeat(4) {
            withFrameNanos { }
            if (rootHasFocusNow) return@LaunchedEffect
            if (runCatching { rootFocus.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(60)
        }
    }
    // 底栏自动隐藏时焦点钮随之移除，焦点回根，上下/确认才继续有效
    LaunchedEffect(fullscreen, controls, panel) {
        if (!fullscreen || controls || panel != FullPanel.None) return@LaunchedEffect
        repeat(4) {
            withFrameNanos { }
            if (rootHasFocusNow) return@LaunchedEffect
            if (runCatching { rootFocus.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(60)
        }
    }
    // 切台横幅：频道号+台名，静态实心，2.6s 自动消失；只在全屏切台时出现
    var bannerChannel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var seenChannel by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(state.playGroup, state.playChannel, fullscreen) {
        val current = state.playGroup to state.playChannel
        if (current.first < 0 || current.second < 0) return@LaunchedEffect
        val previous = seenChannel
        seenChannel = current
        if (!fullscreen) {
            bannerChannel = null
            return@LaunchedEffect
        }
        if (previous != null && previous != current) {
            bannerChannel = current
            delay(2600)
            if (bannerChannel == current) bannerChannel = null
        }
    }

    LaunchedEffect(fullscreen) {
        controls = true
        if (!fullscreen) {
            locked = false
            panel = FullPanel.None
            // 根焦点修饰符随全屏分支移除，回调未必补发失焦，清掉残留免得下次进全屏误判已有焦点
            rootFocused = false
            rootHasFocus = false
        }
    }
    LaunchedEffect(controls, interact, panel, seekPreview, player.playing) {
        if (controls && panel == FullPanel.None && seekPreview < 0f && player.playing) {
            delay(if (fullscreen) 3500 else 4500)
            controls = false
        }
    }
    LaunchedEffect(hud) {
        if (hud != null) {
            delay(700)
            hud = null
        }
    }
    androidx.activity.compose.BackHandler(enabled = fullscreen && (panel != FullPanel.None || locked)) {
        if (panel != FullPanel.None) panel = FullPanel.None else locked = false
    }

    val connecting = state.playback != null && state.notice != LiveNotice.FATAL && (
        player.playState == VideoView.STATE_PREPARING ||
            player.playState == VideoView.STATE_BUFFERING ||
            player.playState == VideoView.STATE_IDLE
        )
    // derivedStateOf：原直接读 duration，1s ticker 每次变化整棵播放器控件树重组；现在只在有/无时间轴翻转时
    val hasTimeline by remember(player) { derivedStateOf { player.duration > 1000 } }

    Box(
        modifier.background(Color.Black)
            .then(
                if (fullscreen) {
                    Modifier
                        .focusRequester(rootFocus)
                        .onFocusChanged {
                            rootFocused = it.isFocused
                            rootHasFocus = it.hasFocus
                            if (it.isFocused) TvFocusMemory.focused(rootFocusKey)
                        }
                        .onPreviewKeyEvent { e ->
                            // 预览事件先于焦点子节点：面板开着时放行给面板，锁定放行给解锁钮；
                            // 其余确认/上下在根上截住。原确认只在 rootFocused 时切换底栏、
                            // 底栏钮聚焦时被按钮点击吞掉，频道面板永远唤不出。
                            if (e.type != KeyEventType.KeyDown || panel != FullPanel.None || locked) false
                            else when (e.key) {
                                Key.Menu -> { controls = !controls; interact++; true }
                                // 确认唤频道/线路/节目单面板；只有焦点已进底栏钮（底栏可见且根失焦）
                                // 时放行让按钮被点击，底栏隐藏时确认必开面板
                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter ->
                                    if (!controls || rootFocused) {
                                        panel = FullPanel.Channels; controls = false; interact++; true
                                    } else false
                                // 上下恒切台（原底栏可见时放行成焦点移动，看着像切不了台）
                                Key.DirectionUp -> {
                                    if (actions.canPrevious()) actions.previous(); interact++; true
                                }
                                Key.DirectionDown -> {
                                    if (actions.canNext()) actions.next(); interact++; true
                                }
                                Key.DirectionLeft ->
                                    if (!controls && state.lineCount > 1) {
                                        actions.selectLine((state.playLine - 1 + state.lineCount) % state.lineCount); interact++; true
                                    } else false
                                Key.DirectionRight ->
                                    if (!controls && state.lineCount > 1) {
                                        actions.selectLine((state.playLine + 1) % state.lineCount); interact++; true
                                    } else false
                                Key.ChannelUp -> { if (actions.canPrevious()) actions.previous(); interact++; true }
                                Key.ChannelDown -> { if (actions.canNext()) actions.next(); interact++; true }
                                Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> { player.togglePlay(); controls = true; interact++; true }
                                else -> false
                            }
                        }
                        .focusable()
                } else {
                    Modifier
                },
            ),
    ) {
        AndroidView(
            factory = {
                (player.host.parent as? ViewGroup)?.removeView(player.host)
                player.host.keepScreenOn = true
                player.host
            },
            modifier = Modifier.fillMaxSize(),
        )

        // TV 亮度遮罩：盖视频不盖控件，手机上不渲染
        PlayerDimOverlay()

        GestureLayer(
            player = player,
            enabled = fullscreen && !locked && panel == FullPanel.None && !pip,
            hasTimeline = hasTimeline,
            onTap = { x, width ->
                interact++
                when {
                    pip -> Unit
                    !fullscreen -> controls = !controls
                    locked -> controls = !controls
                    panel != FullPanel.None -> panel = FullPanel.None
                    !controls && x <= width * 0.24f -> panel = FullPanel.Channels
                    else -> controls = !controls
                }
            },
            onHud = { hud = it },
            onSeekPreview = { seekPreview = it },
            onSeekCommit = {
                player.seekTo(it)
                seekPreview = -1f
                controls = true
                interact++
            },
        )

        if (connecting && !pip) ConnectingHint(state, player, Modifier.align(Alignment.Center))
        if (state.notice == LiveNotice.FATAL && !pip) {
            FatalHint(
                onRetry = actions.retry,
                onLines = if (state.lineCount > 1) ({ if (fullscreen) panel = FullPanel.Lines else actions.openLines() }) else null,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        hud?.let { HudView(it, Modifier.align(Alignment.Center)) }

        if (!pip) {
            if (fullscreen) {
                FullscreenChrome(
                    player = player,
                    state = state,
                    visible = controls && !locked && panel == FullPanel.None,
                    hasTimeline = hasTimeline,
                    seekPreview = seekPreview,
                    onSeekPreview = { seekPreview = it; interact++ },
                    onSeekCommit = {
                        player.seekTo(it.toLong())
                        seekPreview = -1f
                        interact++
                    },
                    actions = actions,
                    onPanel = {
                        panel = it
                        controls = false
                    },
                    onLock = {
                        locked = true
                        controls = true
                    },
                    onPip = { com.github.tvbox.osc.mobile.ui.player.PipController.enter(context) },
                    onCast = onOpenCast,
                )
                AnimatedVisibility(
                    visible = locked && controls,
                    enter = EnterTransition.None,
                    exit = ExitTransition.None,
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Row(
                        Modifier
                            .padding(start = sideInset() + 20.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x99101418))
                            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                            .clickable {
                                locked = false
                                controls = true
                                interact++
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LockOpen, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("解锁", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                FullscreenDrawers(
                    state = state,
                    panel = panel,
                    onPanel = { panel = it },
                    actions = actions,
                    onFocusFallback = { runCatching { rootFocus.requestFocus() } },
                )
            } else {
                InlineChrome(player, state, controls, actions, onCast = onOpenCast)
            }
            NoticePill(state.notice, fullscreen, Modifier.align(Alignment.TopCenter))
            if (fullscreen && panel == FullPanel.None &&
                bannerChannel == (state.playGroup to state.playChannel)
            ) {
                ChannelBanner(state, Modifier.align(Alignment.TopStart))
            }
        }
    }
}

// ---------------------------------------------------------------- 内嵌

/** 竖屏内嵌：频道信息已在播放器下方，这里只留播放器本身的控件 */
@Composable
private fun InlineChrome(player: LivePlayer, state: LiveUiState, visible: Boolean, actions: LiveActions, onCast: () -> Unit) {
    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent))),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveBadge(replay = state.replay != null)
                Spacer(Modifier.weight(1f))
                InlineMetaText(player)
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))),
            )
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChromeIcon(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "播放") { player.togglePlay() }
                ChromeIcon(Icons.Rounded.SkipNext, "下一台", enabled = actions.canNext(), onClick = actions.next)
                Spacer(Modifier.weight(1f))
                if (state.replay != null) {
                    GlassPill("返回直播", icon = Icons.Rounded.LiveTv, onClick = actions.resumeLive)
                    Spacer(Modifier.width(4.dp))
                }
                ChromeIcon(Icons.Rounded.Cast, "投屏", onClick = onCast)
                ChromeIcon(Icons.Rounded.Fullscreen, "全屏", onClick = actions.toggleFullscreen)
            }
        }
    }
}

/** 网速/分辨率小文本：1s ticker 只重组这一行，不连带整个内嵌控件层 */
@Composable
private fun InlineMetaText(player: LivePlayer) {
    val meta = listOf(player.videoSize, formatNetSpeed(player.tcpSpeed)).filter { it.isNotEmpty() }.joinToString("  ")
    if (meta.isNotEmpty()) Text(meta, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
}

// ---------------------------------------------------------------- 全屏

@Composable
private fun sideInset(): Dp {
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    return maxOf(cutout.calculateLeftPadding(LayoutDirection.Ltr), cutout.calculateRightPadding(LayoutDirection.Ltr))
}

@Composable
private fun FullscreenChrome(
    player: LivePlayer,
    state: LiveUiState,
    visible: Boolean,
    hasTimeline: Boolean,
    seekPreview: Float,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    actions: LiveActions,
    onPanel: (FullPanel) -> Unit,
    onLock: () -> Unit,
    onPip: () -> Unit,
    onCast: () -> Unit,
) {
    val side = sideInset()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(Modifier.fillMaxSize()) {
            // 顶部
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = side + 8.dp, end = side + 16.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChromeIcon(Icons.AutoMirrored.Rounded.ArrowBack, "退出全屏", onClick = actions.toggleFullscreen)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiveBadge(replay = state.replay != null, compact = true)
                        Spacer(Modifier.width(8.dp))
                        val number = state.channel?.numberLabel.orEmpty()
                        if (number.isNotEmpty()) {
                            Text(number, color = LiveRed, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            state.channel?.name.orEmpty(),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        listOfNotNull(
                            state.playingGroup?.name,
                            state.lineTitle.takeIf { state.lineCount > 1 },
                            player.videoSize.takeIf { it.isNotEmpty() },
                        ).joinToString(" · "),
                        color = Color.White.copy(alpha = 0.66f),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                StatusCluster(player)
            }

            // 中央换台 / 播放
            Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransportButton(Icons.Rounded.SkipPrevious, 48.dp, actions.canPrevious(), actions.previous)
                TransportButton(if (player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 60.dp, true) { player.togglePlay() }
                TransportButton(Icons.Rounded.SkipNext, 48.dp, actions.canNext(), actions.next)
            }

            // 右侧竖排
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = side + 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RailButton(Icons.Rounded.Lock, "锁定", onLock)
                RailButton(Icons.Rounded.PictureInPictureAlt, "小窗", onPip)
                RailButton(Icons.Rounded.Cast, "投屏", onCast)
                RailButton(Icons.Rounded.ScreenRotation, "旋转", actions.rotate)
            }

            // 底部
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(if (hasTimeline) 150.dp else 120.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))),
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = side + 18.dp, end = side + 18.dp, bottom = navBottom + 10.dp),
            ) {
                if (hasTimeline) {
                    TimelineRow(player, state, seekPreview, onSeekPreview, onSeekCommit, actions.resumeLive)
                    Spacer(Modifier.height(4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelLogo(state.logo, state.channel?.name.orEmpty(), 30.dp, state.darkLogo)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (state.replay != null) "正在回看" else state.currentProgram()?.let { "正在播 · ${it.timeRange()}" } ?: "正在播",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                        )
                        Text(
                            (state.replay ?: state.currentProgram())?.title ?: state.headline,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (state.replay != null) ToolButton(Icons.Rounded.LiveTv, "直播", actions.resumeLive)
                    ToolButton(Icons.Rounded.LiveTv, "频道") { onPanel(FullPanel.Channels) }
                    ToolButton(Icons.AutoMirrored.Rounded.EventNote, "节目") { onPanel(FullPanel.Programs) }
                    ToolButton(Icons.AutoMirrored.Rounded.AltRoute, "线路") { onPanel(FullPanel.Lines) }
                    ToolButton(if (state.darkLogo) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, if (state.darkLogo) "黑底" else "白底", actions.toggleDarkLogo)
                    ToolButton(Icons.Rounded.Tune, "设置") { onPanel(FullPanel.Settings) }
                    ToolButton(Icons.Rounded.FullscreenExit, "退出", actions.toggleFullscreen)
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(
    player: LivePlayer,
    state: LiveUiState,
    seekPreview: Float,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onResumeLive: () -> Unit,
) {
    val duration = player.duration.toFloat().coerceAtLeast(1f)
    val value = if (seekPreview >= 0f) seekPreview else player.position.toFloat()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatClock(value.toLong()), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Slider(
            value = value.coerceIn(0f, duration),
            onValueChange = onSeekPreview,
            onValueChangeFinished = { onSeekCommit(if (seekPreview >= 0f) seekPreview else value) },
            valueRange = 0f..duration,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = LiveRed,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
            ),
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp).height(28.dp),
        )
        Text(formatClock(player.duration), color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
        if (state.replay != null) {
            Spacer(Modifier.width(10.dp))
            GlassPill("返回直播", icon = Icons.Rounded.LiveTv, onClick = onResumeLive)
        }
    }
}

@Composable
private fun StatusCluster(player: LivePlayer) {
    val clock = rememberClock()
    val battery = rememberBattery()
    Row(verticalAlignment = Alignment.CenterVertically) {
        val speed = formatNetSpeed(player.tcpSpeed)
        if (speed.isNotEmpty()) {
            Text(speed, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text(clock, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        if (battery.first >= 0) {
            Spacer(Modifier.width(8.dp))
            BatteryGlyph(battery.first, battery.second)
        }
    }
}

@Composable
private fun BatteryGlyph(level: Int, charging: Boolean) {
    val color = if (!charging && level <= 20) Color(0xFFFF5A5F) else Color.White
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 22.dp, height = 11.dp)
                .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
                .padding(1.5.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(level / 100f)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (charging) Color(0xFF4CD964) else color),
            )
        }
        Box(Modifier.size(width = 1.5.dp, height = 4.dp).background(Color.White.copy(alpha = 0.8f)))
        Spacer(Modifier.width(4.dp))
        Text("$level", color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun FullscreenDrawers(
    state: LiveUiState,
    panel: FullPanel,
    onPanel: (FullPanel) -> Unit,
    actions: LiveActions,
    /** 面板内无落点（设置/空节目单）时焦点回全屏根，方向键再几何进面板，不至无焦点 */
    onFocusFallback: () -> Unit = {},
) {
    var lastLeft by remember { mutableStateOf(FullPanel.Channels) }
    if (panel == FullPanel.Channels || panel == FullPanel.Lines || panel == FullPanel.Programs) lastLeft = panel
    val leftOpen = panel == FullPanel.Channels || panel == FullPanel.Lines || panel == FullPanel.Programs
    val rightOpen = panel == FullPanel.Settings
    val side = sideInset()
    // 面板落点：频道=当前频道行、线路=当前线路、节目单=直播中那行。
    // 原抽屉里 ChannelBrowser/ProgramList 没开 tvFocus、没人请求焦点，
    // 焦点留在全屏根上，上下键只能靠几何猜、行上还没有白框。
    val channelFocus = remember { FocusRequester() }
    val lineFocus = remember { FocusRequester() }
    val programFocus = remember { FocusRequester() }
    val latestState by rememberUpdatedState(state)
    var previousPanel by remember { mutableStateOf(FullPanel.None) }
    LaunchedEffect(panel) {
        val opening = previousPanel == FullPanel.None && panel != FullPanel.None
        previousPanel = panel
        if (!opening) return@LaunchedEffect
        val target = when (panel) {
            FullPanel.Channels -> {
                // 先把浏览分组对齐正在播分组，落点行才是当前频道而不是别的组首行
                val st = latestState
                if (st.playGroup >= 0 && st.browseGroup != st.playGroup && !st.isLocked(st.playGroup)) {
                    actions.browseGroup(st.playGroup)
                }
                channelFocus
            }
            FullPanel.Lines -> lineFocus
            FullPanel.Programs -> programFocus
            else -> {
                withFrameNanos { }
                onFocusFallback()
                return@LaunchedEffect
            }
        }
        // 抽屉首帧列表从第0行组合、滚动到落点行后该行才存在，请求要等它组合出来；
        // 落上即停（行上白框+TvFocusMemory 登记），上限约 0.6s 不空转
        repeat(12) {
            withFrameNanos { }
            if (runCatching { target.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(50)
        }
        onFocusFallback()
    }

    AnimatedVisibility(visible = leftOpen || rightOpen, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(
            Modifier
                .fillMaxSize()
                .focusProperties { canFocus = false }
                // 无半透明遮罩层：原全屏黑28%盖在视频上逐帧混合，抽屉本身已是实心面板
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPanel(FullPanel.None) },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = (maxWidth * 0.46f).coerceIn(320.dp, 440.dp)
        AnimatedVisibility(
            visible = leftOpen,
            enter = EnterTransition.None, exit = ExitTransition.None,
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Column(
                Modifier
                    .width(width + side)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp))
                    .background(LiveDark.Panel)
                    .focusGroup().focusProperties { exit = { FocusRequester.Cancel } }
                    // 只挡触摸穿透到遮罩，不许整块抽屉吃焦点（原 clickable 让焦点落整块、确认无动作）
                    .focusProperties { canFocus = false }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(start = side + 10.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DrawerTab("频道", lastLeft == FullPanel.Channels) { onPanel(FullPanel.Channels) }
                    DrawerTab("线路", lastLeft == FullPanel.Lines) { onPanel(FullPanel.Lines) }
                    DrawerTab("节目单", lastLeft == FullPanel.Programs) { onPanel(FullPanel.Programs) }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.Close,
                        "关闭",
                        tint = LiveDark.TextSub,
                        modifier = Modifier
                            .clip(CircleShape)
                            .tvFocusHighlight(CircleShape, scaleAmount = 1f, outlineInset = 1.dp)
                            .clickable { onPanel(FullPanel.None) }
                            .padding(6.dp)
                            .size(20.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))) {
                    when (lastLeft) {
                        FullPanel.Lines -> LineList(state, DarkPalette, {
                            actions.selectLine(it)
                            onPanel(FullPanel.None)
                        }, Modifier.fillMaxSize(), tvFocus = true, targetFocus = lineFocus)
                        FullPanel.Programs -> ProgramList(
                            programs = state.programs,
                            epgLoading = state.epgLoading,
                            epgDay = state.epgDay,
                            replay = state.replay,
                            supportsCatchup = state.supportsCatchup,
                            palette = DarkPalette,
                            replayReason = actions.replayReason,
                            onReplay = {
                                actions.replay(it)
                                onPanel(FullPanel.None)
                            },
                            onResumeLive = {
                                actions.resumeLive()
                                onPanel(FullPanel.None)
                            },
                            onSelectDay = actions.selectEpgDay,
                            modifier = Modifier.fillMaxSize(),
                            tvFocus = true,
                            firstFocus = programFocus,
                        )
                        else -> ChannelBrowser(
                            state = state,
                            palette = DarkPalette,
                            onBrowseGroup = actions.browseGroup,
                            onToggleFavorite = actions.toggleFavorite,
                            onSelectChannel = { g, c ->
                                actions.selectChannel(g, c)
                                onPanel(FullPanel.None)
                            },
                            modifier = Modifier.fillMaxSize(),
                            railWidth = 96.dp,
                            dense = true,
                            tvFocus = true,
                            channelFocus = channelFocus,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = rightOpen,
            enter = EnterTransition.None, exit = ExitTransition.None,
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Column(
                Modifier
                    .width(340.dp + side)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
                    .background(LiveDark.Panel)
                    .focusGroup().focusProperties { exit = { FocusRequester.Cancel } }
                    .focusProperties { canFocus = false }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(end = side, top = 14.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("播放设置", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                actions.settings(DarkPalette)
            }
        }
    }
}

@Composable
private fun RowScope.DrawerTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else LiveDark.TextSub,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .tvFocusHighlight(RoundedCornerShape(10.dp), scaleAmount = 1f, outlineInset = 1.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

// ---------------------------------------------------------------- 切台横幅

/** 切台反馈：频道号 + 台名（+当前节目），静态实心深色无动画，靠 LaunchedEffect 计时消失 */
@Composable
private fun ChannelBanner(state: LiveUiState, modifier: Modifier) {
    val channel = state.channel ?: return
    Column(
        modifier
            .padding(start = sideInset() + 20.dp, top = 20.dp)
            .widthIn(max = 460.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0D131A))
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (channel.numberLabel.isNotEmpty()) {
                Text(channel.numberLabel, color = Color.White.copy(alpha = 0.65f), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                channel.name,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        state.currentProgram()?.let { program ->
            Spacer(Modifier.height(3.dp))
            Text(
                "正在播 · ${program.title}",
                color = Color.White.copy(alpha = 0.66f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------- 手势

@Composable
private fun GestureLayer(
    player: LivePlayer,
    enabled: Boolean,
    hasTimeline: Boolean,
    onTap: (Float, Float) -> Unit,
    onHud: (Hud) -> Unit,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Long) -> Unit,
) {
    val context = LocalContext.current
    val brightness = rememberPlayerBrightness()
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val density = LocalDensity.current
    val edge = with(density) { 40.dp.toPx() }
    val slop = with(density) { 15.dp.toPx() }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentTimeline by rememberUpdatedState(hasTimeline)
    val currentTap by rememberUpdatedState(onTap)

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { currentTap(it.x, size.width.toFloat()) })
            }
            .pointerInput(brightness) {
                var mode = 0 // 0 未定 1 亮度 2 音量 3 进度 -1 忽略
                var total = Offset.Zero
                var startValue = 0f
                var startPos = 0L
                var target = 0L
                var lastAppliedValue = Float.NaN
                var lastAppliedVolume = -1
                var lastHudPercent = -1
                detectDragGestures(
                    onDragStart = { start ->
                        total = Offset.Zero
                        lastAppliedValue = Float.NaN
                        lastAppliedVolume = -1
                        lastHudPercent = -1
                        mode = if (!currentEnabled || start.x < edge || start.x > size.width - edge ||
                            start.y < edge || start.y > size.height - edge
                        ) -1 else 0
                        if (mode == 0) {
                            startPos = player.position
                            target = startPos
                            val left = start.x < size.width / 2f
                            startValue = if (left) {
                                brightness.gestureStart
                            } else {
                                val max = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
                                (audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0) / max.toFloat()
                            }
                            mode = if (left) -11 else -12
                        }
                    },
                    onDragEnd = {
                        when (mode) {
                            1 -> {
                                val value = (startValue - total.y / size.height).coerceIn(0f, 1f)
                                brightness.set(value.coerceAtLeast(0.01f))
                            }
                            2 -> {
                                val value = (startValue - total.y / size.height).coerceIn(0f, 1f)
                                val max = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
                                audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (value * max).toInt(), 0)
                            }
                            3 -> onSeekCommit(target)
                        }
                        mode = -1
                    },
                    onDragCancel = {
                        if (mode == 3) onSeekPreview(-1f)
                        lastAppliedValue = Float.NaN
                        lastAppliedVolume = -1
                        lastHudPercent = -1
                        mode = -1
                    },
                ) { change, drag ->
                    if (mode == -1) return@detectDragGestures
                    total += drag
                    if (mode == -11 || mode == -12) {
                        if (total.getDistance() < slop) return@detectDragGestures
                        mode = when {
                            abs(total.x) > abs(total.y) * 2 && currentTimeline -> 3
                            abs(total.y) > abs(total.x) * 2 -> if (mode == -11) 1 else 2
                            abs(total.x) > abs(total.y) * 2 -> -1
                            else -> return@detectDragGestures
                        }
                    }
                    change.consume()
                    when (mode) {
                        1, 2 -> {
                            val value = (startValue - total.y / size.height).coerceIn(0f, 1f)
                            val percent = (value * 100).toInt()
                            if (mode == 1) {
                                if (lastAppliedValue.isNaN() || kotlin.math.abs(value - lastAppliedValue) >= 0.005f) {
                                    brightness.set(value.coerceAtLeast(0.01f))
                                    lastAppliedValue = value
                                }
                                if (percent != lastHudPercent) {
                                    onHud(Hud(Icons.Rounded.Brightness6, "亮度 ${percent}%", value))
                                    lastHudPercent = percent
                                }
                            } else {
                                val max = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
                                val volume = (value * max).toInt()
                                if (volume != lastAppliedVolume) {
                                    audio?.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                                    lastAppliedVolume = volume
                                }
                                if (percent != lastHudPercent) {
                                    onHud(Hud(if (value <= 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, "音量 ${percent}%", value))
                                    lastHudPercent = percent
                                }
                            }
                        }
                        3 -> {
                            val duration = player.duration
                            val range = (duration / 4).coerceIn(90_000L, 900_000L)
                            target = (startPos + (total.x / size.width * range).toLong()).coerceIn(0L, duration)
                            onSeekPreview(target.toFloat())
                            val delta = (target - startPos) / 1000
                            onHud(
                                Hud(
                                    if (delta < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                                    "${formatClock(target)} / ${formatClock(duration)}  ${if (delta >= 0) "+" else "-"}${formatClock(abs(delta) * 1000)}",
                                    null,
                                ),
                            )
                        }
                    }
                }
            },
    )
}

@Composable
private fun HudView(hud: Hud, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(hud.icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Text(hud.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        hud.progress?.let {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { it },
                modifier = Modifier.width(110.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.24f),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

// ---------------------------------------------------------------- 状态

@Composable
private fun ConnectingHint(state: LiveUiState, player: LivePlayer, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(Modifier.size(28.dp), color = Color.White.copy(alpha = 0.9f), strokeWidth = 2.4.dp)
        Spacer(Modifier.height(10.dp))
        val label = when {
            player.playState == VideoView.STATE_BUFFERING -> "缓冲中"
            state.lineCount > 1 -> "正在连接${state.lineTitle}"
            else -> "正在连接"
        }
        val speed = formatNetSpeed(player.tcpSpeed)
        Text(
            if (speed.isNotEmpty()) "$label · $speed" else label,
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun FatalHint(onRetry: () -> Unit, onLines: (() -> Unit)?, modifier: Modifier) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(LiveNotice.FATAL, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("可能是源已失效或网络受限", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HintButton(Icons.Rounded.Refresh, "重试", onRetry)
            if (onLines != null) HintButton(Icons.AutoMirrored.Rounded.AltRoute, "换线路", onLines)
        }
    }
}

@Composable
private fun HintButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NoticePill(notice: String, fullscreen: Boolean, modifier: Modifier) {
    var shown by remember { mutableStateOf("") }
    LaunchedEffect(notice) {
        if (notice.isBlank() || notice == LiveNotice.FATAL) {
            shown = ""
            return@LaunchedEffect
        }
        shown = notice
        delay(3500)
        shown = ""
    }
    AnimatedVisibility(visible = shown.isNotEmpty(), enter = EnterTransition.None, exit = ExitTransition.None, modifier = modifier) {
        Text(
            shown,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .padding(top = if (fullscreen) 72.dp else 44.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

// ---------------------------------------------------------------- 小控件

@Composable
private fun ChromeIcon(icon: ImageVector, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .tvFocusHighlight(CircleShape, scaleAmount = 1f, outlineInset = 2.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun TransportButton(icon: ImageVector, size: Dp, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .tvFocusHighlight(CircleShape, scaleAmount = 1f, outlineInset = 2.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
private fun RailButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .tvFocusHighlight(CircleShape, scaleAmount = 1f, outlineInset = 2.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .tvFocusHighlight(RoundedCornerShape(12.dp), scaleAmount = 1f, outlineInset = 2.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun rememberClock(): String {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000)
        }
    }
    return remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
}

@Composable
private fun rememberBattery(): Pair<Int, Boolean> {
    val context = LocalContext.current
    var value by remember { mutableStateOf(-1 to false) }
    LaunchedEffect(Unit) {
        while (true) {
            val intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            value = (if (level < 0) -1 else level * 100 / scale) to
                (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
            delay(30_000)
        }
    }
    return value
}

