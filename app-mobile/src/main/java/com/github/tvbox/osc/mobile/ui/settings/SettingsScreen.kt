package com.github.tvbox.osc.mobile.ui.settings

import com.github.tvbox.osc.mobile.ui.component.tvCenteredVerticalMove
import com.github.tvbox.osc.mobile.ui.component.tvHasFocusRing
import com.github.tvbox.osc.mobile.ui.component.scrollItemCentered
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import com.github.tvbox.osc.mobile.ui.adaptive.readableWidth
import com.github.tvbox.osc.mobile.ui.adaptive.tabContentPadding

import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.osc.mobile.ui.theme.ThemeState
import com.github.tvbox.osc.mobile.ui.theme.isTvUi
import kotlinx.coroutines.launch

/** 设置页：大标题 + 分组列表（内容源 / 播放 / 个性化 / 服务与存储 / 其他） */
@Composable
fun SettingsScreen(
    onEditApi: () -> Unit,
    onLiveConfig: () -> Unit = {},
    onAbout: () -> Unit,
    onTmdbConfig: () -> Unit = {},
    onExtensionEntry: (com.github.tvbox.osc.mobile.extension.SettingsEntry) -> Unit = {},
    onShortDramaSources: () -> Unit = {},
    onThemeSetting: () -> Unit = {},
    onDanmakuStyleSetting: () -> Unit = {},
    onPlaybackSetting: () -> Unit = {},
    onChangelog: () -> Unit = {},
    onCacheCleared: () -> Unit = {},
    onCacheManage: () -> Unit = {},
    onLogSettings: () -> Unit = {},
    onBackupSync: () -> Unit = {},
    onLocalBackup: () -> Unit = {},
    onLocalRestore: () -> Unit = {},
    onOpenLetter: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeConfig by ThemeState.config.collectAsStateWithLifecycle()
    // 从弹幕外观页返回时设置页重新组合，读一次当前快照版本刷新副标题
    val danmakuStyleVersion = com.github.tvbox.osc.player.danmu.DanmuStyle.current().version
    var cacheSize by remember { mutableStateOf<String?>(null) }
    var showDisclaimer by remember { mutableStateOf(false) }
    val tmdbConfigured = remember { com.github.tvbox.osc.mobile.tmdb.TmdbApi.isConfigured }

    LaunchedEffect(Unit) {
        // 首帧后再扫盘：缓存统计要递归遍历整个 cacheDir，与进页组合/右栏首帧抢 IO/CPU。
        // 副标题先显示「计算中…」，扫完再填，不挡切页。
        kotlinx.coroutines.delay(400)
        // 和「存储与缓存」页同一份统计（同样的目录归类、同样的单位换算），两边数字对得上
        cacheSize = runCatching {
            formatBytes(com.github.tvbox.osc.mobile.cache.CacheCenter.scan(context).total)
        }.getOrNull()
    }

    // 扩展插件登记的设置项：order < 0 排在该组本体行前面，其余排在后面；
    // 不认识的分组标题各自成组，放在「其他」前面
    val extensionEntries = remember { com.github.tvbox.osc.mobile.extension.MobileExtensions.registry.settingsEntries }
    val knownGroups = setOf("内容源", "播放", "个性化", "服务与存储", "其他")
    fun extensionRows(group: String, before: Boolean) = extensionEntries.filter { it.group == group && (it.order < 0) == before }
    /** 本体最后一行后面还有扩展行时，它要画分隔线 */
    fun hasTrailing(group: String) = extensionRows(group, before = false).isNotEmpty()
    @Composable
    fun ExtensionRows(group: String, before: Boolean) {
        val entries = extensionRows(group, before)
        entries.forEachIndexed { index, entry ->
            SettingsRow(
                icon = entry.icon,
                iconColor = entry.iconColor,
                title = entry.title,
                value = entry.value(),
                onClick = { onExtensionEntry(entry) },
                divider = before || index < entries.lastIndex,
            )
        }
    }

    if (isTvUi()) {
        // 方案C蜂蜜骨架：左整行列表（本体项+追剧扩展项，插件管理已摘）、右说明面板；
        // 上下显式焦点链、确认进、返回恢复到原行（见 TvSettingsHome）
        val tvItems = buildList {
            add(TvSettingsItem(Icons.Rounded.Link, SettingsTint.Blue, "接口配置", null, "点播接口、线路与站点配置", onEditApi) { back ->
                TvApiPane(onBackToLeft = back)
            })
            add(TvSettingsItem(Icons.Rounded.LiveTv, SettingsTint.Red, "直播配置", null, "直播源订阅与频道配置", onLiveConfig) { back ->
                com.github.tvbox.osc.mobile.ui.live.LiveConfigScreen(onBack = back, onSaved = {})
            })
            add(TvSettingsItem(Icons.Rounded.VideoLibrary, SettingsTint.Orange, "短剧源归类", null, "短剧源的归类与显示", onShortDramaSources) { back ->
                com.github.tvbox.osc.mobile.ui.shortdrama.ShortDramaSourceAssignments(onBack = back)
            })
            add(TvSettingsItem(Icons.Rounded.Movie, SettingsTint.Teal, "TMDB 配置", if (tmdbConfigured) "已配置" else "未配置", "海报、评分与演职员信息", onTmdbConfig) { back ->
                var showMatch by remember { mutableStateOf(false) }
                if (showMatch) {
                    com.github.tvbox.osc.mobile.ui.tmdb.TmdbSourceMatchScreen(onBack = { showMatch = false })
                } else {
                    com.github.tvbox.osc.mobile.ui.tmdb.TmdbConfigScreen(onBack = back, onOpenSourceMatch = { showMatch = true })
                }
            })
            add(TvSettingsItem(Icons.Rounded.SmartDisplay, SettingsTint.Green, "播放设置", playbackSubtitle(), "播放内核、跳过片头片尾与倍速", onPlaybackSetting) { back ->
                var showRules by remember { mutableStateOf(false) }
                if (showRules) {
                    EpisodeRuleSettingScreen(onBack = { showRules = false })
                } else {
                    PlaybackSettingScreen(onBack = back, onOpenEpisodeRules = { showRules = true })
                }
            })
            add(TvSettingsItem(Icons.Rounded.Subtitles, SettingsTint.Pink, "弹幕外观", com.github.tvbox.osc.mobile.ui.danmaku.danmakuStyleSubtitle(), "弹幕字号、透明度与显示区域", onDanmakuStyleSetting) { back ->
                DanmakuStyleSettingScreen(onBack = back)
            })
            add(TvSettingsItem(Icons.Rounded.Palette, SettingsTint.Purple, "主题与外观", themeConfig.fluentTheme.label, "四套实心深色主题", onThemeSetting) { _ ->
                TvThemePane()
            })
            add(TvSettingsItem(Icons.Rounded.Backup, SettingsTint.Blue, "备份与同步", "本地备份 · WebDAV", "配置备份、恢复与云同步", onBackupSync) { back ->
                BackupSyncScreen(onBack = back, onLocalBackup = onLocalBackup, onLocalRestore = onLocalRestore)
            })
            add(TvSettingsItem(Icons.Rounded.CleaningServices, SettingsTint.Teal, "存储与缓存", cacheSize ?: "计算中…", "缓存占用与清理", onCacheManage) { back ->
                CacheManageScreen(onBack = back, onSpiderCleared = onCacheCleared)
            })
            add(TvSettingsItem(Icons.Rounded.BugReport, SettingsTint.Red, "日志与诊断", "崩溃日志 · 问题排查", "运行日志与故障排查", onLogSettings) { back ->
                LogSettingScreen(onBack = back)
            })
            extensionEntries.forEach { entry ->
                add(TvSettingsItem(entry.icon, entry.iconColor, entry.title, entry.value(), entry.group, { onExtensionEntry(entry) }) { back ->
                    when (entry.id) {
                        "zhuiju.recommend" -> com.github.tvbox.osc.mobile.ext.zhuiju.settings.RecommendSettingScreen(onBack = back)
                        "zhuiju.settings" -> com.github.tvbox.osc.mobile.ext.zhuiju.settings.ZhuijuSettingsScreen(onBack = back)
                        else -> TvIneffectivePane(entry.title, "这一项在右栏暂无直接控件，确认进入整页操作。", "进入${entry.title}", { onExtensionEntry(entry) })
                    }
                })
            }
            add(TvSettingsItem(Icons.Rounded.History, SettingsTint.Cyan, "更新日志", "v${versionName(context)}", "每个版本的更新内容", onChangelog) { back ->
                ChangelogScreen(onBack = back)
            })
            add(TvSettingsItem(Icons.Rounded.Gavel, SettingsTint.Brown, "免责声明", null, "使用前请先阅读", { showDisclaimer = true }) { _ ->
                TvDisclaimerPane()
            })
            add(TvSettingsItem(Icons.Rounded.Info, SettingsTint.Blue, "关于 FeiPlay", "v${versionName(context)}", "版本信息与开源说明", onAbout) { _ ->
                TvAboutPane(versionName(context), onOpenLetter)
            })
        }
        TvSettingsHome(tvItems)
        if (showDisclaimer) {
            DisclaimerDialog(onDismiss = { showDisclaimer = false })
        }
        return
    }

    val layout = com.github.tvbox.osc.mobile.ui.adaptive.windowLayout()
    // 宽屏（横屏/平板/折叠屏展开）分组排成左右两栏，竖屏保持单列
    val twoColumns = layout.widthDp >= 720
    val settingsScroll = rememberScrollState()
    com.github.tvbox.osc.mobile.ui.adaptive.NavigationScrollToTop(settingsScroll)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .tabContentPadding()
            .verticalScroll(settingsScroll)
            .padding(
                start = 16.dp,
                top = 8.dp,
                end = 16.dp,
                bottom = com.github.tvbox.osc.mobile.ui.adaptive.bottomNavClearance(
                    132.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
            )
            .then(if (twoColumns) Modifier else Modifier.readableWidth()),
    ) {
        Text(
            "设置",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp),
        )

        val contentGroups: @Composable () -> Unit = {
            SettingsGroup("内容源") {
                ExtensionRows("内容源", before = true)
                SettingsRow(icon = Icons.Rounded.Link, iconColor = SettingsTint.Blue, title = "接口配置", onClick = onEditApi)
                SettingsRow(icon = Icons.Rounded.LiveTv, iconColor = SettingsTint.Red, title = "直播配置", onClick = onLiveConfig)
                SettingsRow(icon = Icons.Rounded.VideoLibrary, iconColor = SettingsTint.Orange, title = "短剧源归类", onClick = onShortDramaSources)
                SettingsRow(icon = Icons.Rounded.Movie, iconColor = SettingsTint.Teal, title = "TMDB 配置",
                    value = if (tmdbConfigured) "已配置" else "未配置",
                    onClick = onTmdbConfig,
                    divider = hasTrailing("内容源"),
                )
                ExtensionRows("内容源", before = false)
            }

            SettingsGroup("播放") {
                ExtensionRows("播放", before = true)
                SettingsRow(icon = Icons.Rounded.SmartDisplay, iconColor = SettingsTint.Green, title = "播放设置", value = playbackSubtitle(), onClick = onPlaybackSetting)
                SettingsRow(icon = Icons.Rounded.Subtitles, iconColor = SettingsTint.Pink, title = "弹幕外观",
                    value = remember(danmakuStyleVersion) { com.github.tvbox.osc.mobile.ui.danmaku.danmakuStyleSubtitle() },
                    onClick = onDanmakuStyleSetting,
                    divider = hasTrailing("播放"),
                )
                ExtensionRows("播放", before = false)
            }
        }
        val otherGroups: @Composable () -> Unit = {
            SettingsGroup("个性化") {
                ExtensionRows("个性化", before = true)
                SettingsRow(icon = Icons.Rounded.Palette, iconColor = SettingsTint.Purple, title = "主题与外观", value = themeSubtitle(themeConfig), onClick = onThemeSetting)
                ExtensionRows("个性化", before = false)
            }

            SettingsGroup("服务与存储") {
                ExtensionRows("服务与存储", before = true)
                SettingsRow(icon = Icons.Rounded.Backup, iconColor = SettingsTint.Blue, title = "备份与同步",
                    value = "本地备份 · WebDAV", onClick = onBackupSync)
                SettingsRow(icon = Icons.Rounded.CleaningServices, iconColor = SettingsTint.Teal, title = "存储与缓存",
                    value = cacheSize ?: "计算中…",
                    onClick = onCacheManage,
                )
                SettingsRow(icon = Icons.Rounded.BugReport, iconColor = SettingsTint.Red, title = "日志与诊断",
                    value = "崩溃日志 · 问题排查",
                    onClick = onLogSettings,
                    divider = hasTrailing("服务与存储"),
                )
                ExtensionRows("服务与存储", before = false)
            }

            extensionEntries.map { it.group }.distinct().filter { it !in knownGroups }.forEach { group ->
                SettingsGroup(group) {
                    val entries = extensionEntries.filter { it.group == group }
                    entries.forEachIndexed { index, entry ->
                        SettingsRow(
                            icon = entry.icon,
                            iconColor = entry.iconColor,
                            title = entry.title,
                            value = entry.value(),
                            onClick = { onExtensionEntry(entry) },
                            divider = index < entries.lastIndex,
                        )
                    }
                }
            }
        }
        val tailGroups: @Composable () -> Unit = {
            SettingsGroup("其他") {
                ExtensionRows("其他", before = true)
                SettingsRow(icon = Icons.Rounded.History, iconColor = SettingsTint.Cyan, title = "更新日志",
                    value = "v${versionName(context)}",
                    onClick = onChangelog,
                )
                SettingsRow(icon = Icons.Rounded.Gavel, iconColor = SettingsTint.Brown, title = "免责声明", onClick = { showDisclaimer = true })
                SettingsRow(icon = Icons.Rounded.Info, iconColor = SettingsTint.Blue, title = "关于 FeiPlay",
                    value = "v${versionName(context)}",
                    onClick = onAbout,
                    divider = hasTrailing("其他"),
                )
                ExtensionRows("其他", before = false)
            }
        }

        if (twoColumns) {
            // 右栏本来就比左栏长，「其他」挪到左边，两栏高度差不多
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f)) {
                    contentGroups()
                    tailGroups()
                }
                Column(Modifier.weight(1f)) { otherGroups() }
            }
        } else {
            contentGroups()
            otherGroups()
            tailGroups()
        }
    }

    if (showDisclaimer) {
        DisclaimerDialog(onDismiss = { showDisclaimer = false })
    }
}

private fun versionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
}.getOrDefault("")

/** TV 设置一行的数据（本体项 + 追剧扩展项共用） */
private data class TvSettingsItem(
    val icon: ImageVector,
    val iconColor: Color,
    val title: String,
    val value: String?,
    val desc: String,
    val onClick: () -> Unit,
    /** 右栏真实内容区：参数为焦点回左栏 */
    val pane: @Composable (backToLeft: () -> Unit) -> Unit,
)

/** 返回恢复：记住上次焦点行，进二级页再回来还落在这一行（进程内有效） */
private object TvSettingsFocus {
    var index: Int = 0
}

/**
 * TV 设置主页：左整行列表、右真实内容区（19 项全部）。
 * 左栏上下选、首项上键回顶部导航「设置」、导航下键回左栏当前行（首项上去即首项）；
 * 右键/确认显式进右栏首项直接操作；右栏左键经焦点组 exit 回左栏
 * 对应行（滑杆左键先调值、到界才回），返回回左栏对应行；
 * 焦点停稳 220ms 才组合右栏内容，快速滑动不触发扫盘/网络/缩略图等重活，
 * 但右键/确认进栏时立即切内容，不等停稳。
 */
@Composable
@OptIn(ExperimentalComposeUiApi::class)
private fun TvSettingsHome(items: List<TvSettingsItem>) {
    val scheme = MaterialTheme.colorScheme
    var focusedIndex by remember { mutableIntStateOf(TvSettingsFocus.index.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    var paneIndex by remember { mutableIntStateOf(focusedIndex) }
    var paneFocused by remember { mutableStateOf(false) }
    var enterRequests by remember { mutableIntStateOf(0) }
    val requesters = remember(items.size) { List(items.size) { FocusRequester() } }
    val paneFocus = remember { FocusRequester() }
    // 左栏长列表中间焦点：先滚目标行到中间再落焦。
    // 旧版 focusProperties.down 直指下一行 requester，行在视口外未组合时落焦失败，
    // 焦点卡在中段下不去、后面多项看不到
    val leftListState = rememberLazyListState()
    val leftScope = rememberCoroutineScope()
    var pendingLeftIndex by remember { mutableIntStateOf(-1) }
    var leftMoveJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun moveLeft(delta: Int): Boolean {
        val base = if (pendingLeftIndex >= 0) pendingLeftIndex else focusedIndex
        if (delta < 0 && base == 0) {
            // 首项上键回顶部导航「设置」（显式落焦，不靠几何搜索斜跳到首页）；
            // 取消在途的左栏滚动落焦，免得它随后把焦点从导航抢回左栏。
            // 导航下键回来走右栏组 enter(Down) 重定向（见下）。
            leftMoveJob?.cancel()
            leftMoveJob = null
            pendingLeftIndex = -1
            com.github.tvbox.osc.mobile.ui.navigation.requestTvNavFocusNow("settings")
            return true
        }
        val target = (base + delta).coerceIn(0, items.lastIndex)
        if (target == base) return true
        pendingLeftIndex = target
        // 取消在途移焦：连按时旧任务排队逐个 scrollToItem+requestFocus，
        // 焦点移动像慢半拍、松手后还继续走。只保留最后一次。
        leftMoveJob?.cancel()
        leftMoveJob = leftScope.launch {
            leftListState.scrollItemCentered(target)
            // 滚完目标行已组合，落焦；失败补一次
            if (!runCatching { requesters[target].requestFocus() }.getOrDefault(false)) {
                kotlinx.coroutines.delay(60)
                runCatching { requesters[target].requestFocus() }
            }
        }
        return true
    }
    // 保活后设置页不销毁：每次重新可见都把焦点还给左栏当前行（原靠重组触发）
    val settingsVisible = com.github.tvbox.osc.mobile.ui.LocalPageVisible.current
    LaunchedEffect(settingsVisible) {
        if (!settingsVisible) return@LaunchedEffect
        kotlinx.coroutines.delay(120)
        if (focusedIndex > 0) leftListState.scrollItemCentered(focusedIndex)
        runCatching { requesters.getOrNull(focusedIndex)?.requestFocus() }
    }
    // 停稳才组合右栏：滑过缓存/日志/追剧等重活不触发。
    // 380ms 而非 220ms：逐行浏览的自然停顿约 300ms，220ms 时几乎每停一行
    // 就组合一整块重右栏（接口刷新/扫盘/日志），焦点移动被右栏首帧拖卡；
    // 右键/确认进栏仍走 enterPane 立即切内容，不等停稳。
    LaunchedEffect(focusedIndex) {
        kotlinx.coroutines.delay(380)
        paneIndex = focusedIndex
    }
    // 右键/确认进右栏：内容已由 enterPane 立即切过来（不等 220ms 停稳占位，
    // 占位期右栏无可聚焦子项，方向搜索必然落空——这正是右键失灵的根因之一）。
    // 方向 Right 让焦点组选左上首项；个别右栏内容异步组合，落焦失败重试几次。
    LaunchedEffect(enterRequests) {
        if (enterRequests == 0) return@LaunchedEffect
        repeat(4) { attempt ->
            if (runCatching { paneFocus.requestFocus(FocusDirection.Right) }.getOrDefault(false)) {
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(if (attempt == 0) 60 else 120)
        }
    }
    fun enterPane(index: Int) {
        focusedIndex = index
        TvSettingsFocus.index = index
        paneIndex = index
        enterRequests++
    }
    // 回左栏回调保持稳定实例：左栏滑动时 focusedIndex 变化不重组右栏内容
    val focusedIndexState = rememberUpdatedState(focusedIndex)
    val exitLeftToRow: () -> Boolean = remember(requesters) {
        { runCatching { requesters.getOrNull(focusedIndexState.value)?.requestFocus() }.getOrNull() == true }
    }
    val backToLeft: () -> Unit = remember(exitLeftToRow) { { exitLeftToRow() } }
    // 行回调稳定转发：moveLeft/enterPane 本身每次重组都是新 lambda，
    // 直接传给行会让每行都无法跳过重组
    val moveLeftState = rememberUpdatedState(::moveLeft)
    val enterPaneState = rememberUpdatedState(::enterPane)
    BackHandler(enabled = settingsVisible && paneFocused) { backToLeft() }
    val current = items.getOrNull(paneIndex)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .tabContentPadding()
            .padding(start = 28.dp, end = 28.dp, top = 10.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("设置", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            Spacer(Modifier.weight(1f))
            Text(
                "共 ${items.size} 项 · 上下选择 · 右键进右栏操作 · 返回回左栏",
                fontSize = 14.sp,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            LazyColumn(
                state = leftListState,
                modifier = Modifier.weight(0.42f).fillMaxHeight(),
                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(items, key = { index, item -> "$index:${item.title}" }) { index, item ->
                    // 行级 onClick/modifier 按 index 稳定：焦点移动只重组新旧两行，
                    // 不再全可见行陪跑（BoxWithConstraints 子组合重测很贵）
                    val rowClick = remember(index) { { enterPaneState.value(index) } }
                    val rowModifier = remember(index, requesters, paneFocus) {
                        Modifier
                            .heightIn(min = 58.dp)
                            .tvCenteredVerticalMove { delta -> moveLeftState.value(delta) }
                            // 右键显式进右栏：旧版只靠 focusProperties.right 指向右栏
                            // focusGroup 做方向搜索，组本身不可聚焦且无 enter 落点，
                            // 搜索落空右键失灵（确认键走程序落焦才进得去）。
                            // 这里直接切内容+程序落焦右栏首项，抬起也吞掉免得落到右栏控件。
                            .onPreviewKeyEvent { e ->
                                if (e.key != Key.DirectionRight) false
                                else {
                                    if (e.type == KeyEventType.KeyDown) enterPaneState.value(index)
                                    true
                                }
                            }
                            .focusRequester(requesters[index])
                            .focusProperties {
                                left = requesters[index]
                                right = paneFocus
                            }
                            .onFocusChanged {
                                if (it.hasFocus) {
                                    focusedIndex = index
                                    TvSettingsFocus.index = index
                                    if (pendingLeftIndex == index) pendingLeftIndex = -1
                                }
                            }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(scheme.surfaceContainer),
                    ) {
                        SettingsRow(
                            icon = item.icon,
                            iconColor = item.iconColor,
                            title = item.title,
                            value = item.value,
                            divider = false,
                            onClick = rowClick,
                            modifier = rowModifier,
                        )
                    }
                }
            }
            // 右栏真实内容区
            Box(
                Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(scheme.background)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .focusRequester(paneFocus)
                    .focusProperties {
                        enter = { direction ->
                            // 导航下键是几何搜索，设置钮正下方先命中右栏组——
                            // 重定向回左栏当前行（首项上键去导航时即首项），不落右栏控件。
                            // 左栏右键/确认进右栏走 Right 方向，照常 Default 进右栏首项；
                            // 栏内上下移动不触发 enter，不受影响。
                            if (direction == FocusDirection.Down) {
                                requesters.getOrNull(focusedIndex) ?: FocusRequester.Default
                            } else {
                                FocusRequester.Default
                            }
                        }
                        // 左键离开右栏组时直达左栏当前行，不靠几何搜索（旧版几何
                        // 可能落到导航或无候选）；栏内横向移动（选项块等）不触发 exit。
                        // 滑杆左键先在 settingsSliderKeys 调值、到界才走 exitLeftToRow。
                        // 上/下/右出口封死（Cancel）：栏内该方向无候选时旧版 Default
                        // 几何搜索会逃出右栏落到左栏行/顶部导航、或无候选落空，
                        // 就是「右栏上下滑丢焦点」。封死后焦点留在原控件，
                        // 离开右栏只走左键/返回。栏内上下移动不触发 exit，不受影响。
                        exit = { direction ->
                            if (direction == FocusDirection.Left) {
                                requesters.getOrNull(focusedIndex) ?: FocusRequester.Default
                            } else {
                                FocusRequester.Cancel
                            }
                        }
                    }
                    .focusGroup()
                    .onFocusChanged { paneFocused = it.hasFocus },
            ) {
                if (current != null) {
                    if (paneIndex != focusedIndex && !paneFocused) {
                        // 滑动中：只显示标题，等停稳再组合真内容
                        Column {
                            Text(current.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                            Spacer(Modifier.height(8.dp))
                            Text(current.desc, fontSize = 14.sp, color = scheme.onSurfaceVariant)
                            if (!current.value.isNullOrBlank()) {
                                Spacer(Modifier.height(14.dp))
                                Text(current.value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                            }
                        }
                    } else {
                        key(current.title) {
                            CompositionLocalProvider(
                                LocalSettingsEmbedded provides true,
                                // 滑杆左键到界直达左栏当前行（settingsSliderKeys 消费）
                                LocalSettingsExitLeft provides exitLeftToRow,
                            ) {
                                current.pane(backToLeft)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 右栏按钮：获焦白底深字，左键回左栏 */
@Composable
private fun TvPaneButton(label: String, focus: FocusRequester, backFocus: FocusRequester?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .focusRequester(focus)
            .focusProperties { if (backFocus != null) left = backFocus }
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(999.dp))
            .background(if (focused) Color.White else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null, onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 12.dp),
    ) {
        Text(label, color = if (focused) Color(0xFF141433) else MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 设置右栏·接口配置：顶部添加钮 + 接口列表（当前标记/切换/编辑/删除），底部信息卡填满不留大空 */
@Composable
private fun TvApiPane(onBackToLeft: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val vm: com.github.tvbox.osc.mobile.data.ApiConfigViewModel = viewModel()
    val lines by vm.lines.collectAsStateWithLifecycle()
    val activeUrl by vm.activeUrl.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<com.github.tvbox.osc.mobile.data.ApiLine?>(null) }
    var showEdit by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<com.github.tvbox.osc.mobile.data.ApiLine?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }
    // 旧版标题行/列表直接堆在右栏 Box 里叠放、下方大空；改 Column 顺序排布整栏填满
    Column(Modifier.fillMaxSize()) {
        Text("接口配置", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Text(
            "共 ${lines.size} 个接口 · 点行切换 · 右侧钮编辑/删除",
            fontSize = 13.sp, color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(14.dp))
        // 顶部添加钮：整宽、白焦点，进右栏首个落点
        var addFocused by remember { mutableStateOf(false) }
        Box(
            Modifier.fillMaxWidth().height(52.dp)
                .onFocusChanged { addFocused = it.isFocused }
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) {
                        onBackToLeft(); true
                    } else false
                }
                .clip(RoundedCornerShape(14.dp))
                .background(if (addFocused) Color.White else scheme.surfaceContainerHigh)
                .border(1.dp, if (addFocused) Color.White else scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) { editing = null; showEdit = true },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "＋ 添加接口",
                fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = if (addFocused) Color(0xFF141433) else scheme.onSurface,
            )
        }
        Spacer(Modifier.height(14.dp))
        if (lines.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("暂无接口，点上方「添加接口」", fontSize = 15.sp, color = scheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(lines, key = { it.raw }) { line ->
                    val isActive = line.url == activeUrl
                    var rowFocused by remember { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(scheme.surfaceContainerHigh)
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 主区域点选切换，焦点白底深字
                        Column(
                            Modifier.weight(1f)
                                .onFocusChanged { rowFocused = it.isFocused }
                                .onPreviewKeyEvent { e ->
                                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionLeft) {
                                        onBackToLeft(); true
                                    } else false
                                }
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (rowFocused) Color.White else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (activity != null) vm.apply(line, activity) {
                                        Toast.makeText(context, "已切换接口", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    line.name.ifBlank { "未命名接口" },
                                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    color = if (rowFocused) Color(0xFF141433) else scheme.onSurface,
                                )
                                if (isActive) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "当前", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        color = if (rowFocused) Color(0xFF141433) else Color.White,
                                        modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (rowFocused) Color(0xFF141433).copy(alpha = 0.14f)
                                                else Color.White.copy(alpha = 0.16f),
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                line.url, fontSize = 12.sp, maxLines = 1,
                                color = if (rowFocused) Color(0xFF141433).copy(alpha = 0.7f) else scheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        TvApiSmallButton("编辑") { editing = line; showEdit = true }
                        Spacer(Modifier.width(6.dp))
                        TvApiSmallButton("删除", danger = true) { deleting = line }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // 底部信息卡：当前接口 + 操作说明，列表少时也不留大空
        val activeLine = lines.firstOrNull { it.url == activeUrl }
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(scheme.surfaceContainer)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text("当前接口", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            Text(
                activeLine?.let { "${it.name.ifBlank { "未命名接口" }} · ${it.url}" } ?: "尚未选择接口",
                fontSize = 12.5.sp, color = scheme.onSurfaceVariant, maxLines = 2,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "确认切换接口，切换后首页按新接口重新加载；编辑可改名称与地址，删除当前接口会自动切到下一个。",
                fontSize = 12.5.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    if (showEdit && activity != null) {
        ApiEditDialog(
            original = editing,
            onDismiss = { showEdit = false },
            onConfirm = { name, url ->
                val target = editing
                showEdit = false
                vm.save(target, name, url, activity) {
                    Toast.makeText(context, if (target == null) "已添加接口" else "已更新接口", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
    deleting?.let { line ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = scheme.surface,
            title = { Text("删除接口", color = scheme.onSurface) },
            text = { Text("确定要删除接口\"${line.name.ifBlank { line.url }}\"吗？", color = scheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp)), onClick = {
                    deleting = null
                    if (activity != null) vm.remove(line, activity) {
                        Toast.makeText(context, "已删除接口", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("删除", color = scheme.error) }
            },
            dismissButton = { TextButton(modifier = Modifier.tvHasFocusRing(RoundedCornerShape(999.dp)), onClick = { deleting = null }) { Text("取消") } },
        )
    }
}

/** 接口行小钮：焦点统一白底深字 */
@Composable
private fun TvApiSmallButton(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(RoundedCornerShape(999.dp))
            .background(if (focused) Color.White else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null, onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = when {
                focused -> Color(0xFF141433)
                danger -> scheme.error
                else -> scheme.onSurface
            },
        )
    }
}

/** 右栏·主题与外观：流畅版四套实心深色主题直接切换 + 真生效的外观项。旧主题不用了。 */
@Composable
private fun TvThemePane() {
    val scheme = MaterialTheme.colorScheme
    val config by com.github.tvbox.osc.mobile.ui.theme.ThemeState.config.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("主题与外观", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Text(
            "四套实心深色主题，零模糊零玻璃，焦点统一白不变。点选即时生效全应用，重启保留。",
            fontSize = 13.sp, lineHeight = 19.sp, color = scheme.onSurfaceVariant,
        )
        com.github.tvbox.osc.mobile.ui.theme.FluentTheme.entries.chunked(2).forEach { rowThemes ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                rowThemes.forEach { theme ->
                    val selected = config.fluentTheme == theme
                    var focused by remember { mutableStateOf(false) }
                    val pal = theme.palette
                    Column(
                        Modifier.weight(1f)
                            .onFocusChanged { focused = it.isFocused }
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.background)
                            .border(
                                width = if (focused) 3.dp else 1.dp,
                                color = if (focused) Color.White else pal.line,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                            ) { com.github.tvbox.osc.mobile.ui.theme.ThemeState.setFluentTheme(theme) }
                            .padding(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(theme.label, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = pal.text, modifier = Modifier.weight(1f))
                            if (selected) {
                                Text(
                                    "当前", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.onAccent,
                                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(pal.accent)
                                        .padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(theme.desc, fontSize = 12.5.sp, color = pal.textSub)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(pal.surface, pal.surfaceHigh, pal.accent, pal.text).forEach { swatch ->
                                Box(
                                    Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(swatch)
                                        .border(1.dp, pal.line, RoundedCornerShape(8.dp)),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        // 迷你界面示意：导航胶囊 + 焦点白框卡
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.clip(RoundedCornerShape(999.dp)).background(pal.primaryContainer)
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) { Text("首页", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.text) }
                            Text("直播", fontSize = 12.sp, color = pal.textSub)
                            Box(
                                Modifier.size(width = 52.dp, height = 34.dp).clip(RoundedCornerShape(8.dp))
                                    .background(pal.surfaceHigh).border(2.5.dp, Color.White, RoundedCornerShape(8.dp)),
                            )
                        }
                    }
                }
            }
        }
        SettingsGroupTitle("首页布局")
        com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.entries.chunked(2).forEach { rowLayouts ->
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            rowLayouts.forEach { layout ->
                val selected = config.homeLayout == layout
                var focused by remember { mutableStateOf(false) }
                Column(
                    Modifier.weight(1f)
                        .onFocusChanged { focused = it.isFocused }
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainer)
                        .border(
                            width = if (focused) 3.dp else 1.dp,
                            color = if (focused) Color.White else scheme.outlineVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                        ) { com.github.tvbox.osc.mobile.ui.theme.ThemeState.setHomeLayout(layout) }
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(layout.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, modifier = Modifier.weight(1f))
                        if (selected) {
                            Text(
                                "当前", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10141A),
                                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(layout.desc, fontSize = 12.5.sp, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    // 迷你版式示意：海报墙=等高网格；奇异果=大横幅+右侧两卡+海报行；腾讯=横幅内三小图+横版卡行
                    if (layout == com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.EMBY_CINEMA) {
                        // Emby 示意：深绿横幅 + 右侧队列 + 胶片齿孔行
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.weight(1.9f).height(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0E2418)).border(2.dp, Color.White, RoundedCornerShape(8.dp)))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(3) {
                                    Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF0E2418)).border(1.dp, Color(0xFF52B54B), RoundedCornerShape(4.dp)))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                            repeat(10) { Box(Modifier.size(width = 8.dp, height = 5.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2E4A38))) }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(3) {
                                Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF0E2418)))
                            }
                        }
                    } else if (layout == com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.TENCENT_HOME) {
                        Box(
                            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp))
                                .background(scheme.surfaceContainerHighest)
                                .border(2.dp, Color(0xFFFF7A1A), RoundedCornerShape(8.dp)),
                        ) {
                            Column(
                                Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                repeat(3) { i ->
                                    Box(
                                        Modifier.size(width = 26.dp, height = 11.dp).clip(RoundedCornerShape(3.dp))
                                            .background(scheme.surfaceContainer)
                                            .then(
                                                if (i == 0) Modifier.border(1.5.dp, Color(0xFFFF7A1A), RoundedCornerShape(3.dp))
                                                else Modifier,
                                            ),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(3) {
                                Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceContainerHighest))
                            }
                        }
                    } else if (layout == com.github.tvbox.osc.mobile.ui.theme.HomeLayoutStyle.QIYIGUO_BANNER) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.weight(1.9f).height(44.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainerHighest).border(2.dp, Color.White, RoundedCornerShape(8.dp)))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.fillMaxWidth().height(19.dp).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceContainerHighest))
                                Box(Modifier.fillMaxWidth().height(19.dp).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceContainerHighest))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(4) {
                                Box(Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(6.dp)).background(scheme.surfaceContainerHighest))
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(4) { i ->
                                Box(
                                    Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(8.dp))
                                        .background(scheme.surfaceContainerHighest)
                                        .then(if (i == 0) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp)) else Modifier),
                                )
                            }
                        }
                    }
                }
            }
            if (rowLayouts.size == 1) Spacer(Modifier.weight(1f))
        }
        }
        SettingsGroupTitle("字体大小")
        SettingsChoices(
            com.github.tvbox.osc.mobile.ui.theme.FontScale.entries.map { it to it.label },
            config.fontScale,
            { scale -> com.github.tvbox.osc.mobile.ui.theme.ThemeState.update { it.copy(fontScale = scale) } },
        )
        SettingsGroupTitle("卡片圆角")
        SettingsChoices(
            com.github.tvbox.osc.mobile.ui.theme.CornerStyle.entries.map { it to it.label },
            config.corner,
            { corner -> com.github.tvbox.osc.mobile.ui.theme.ThemeState.update { it.copy(corner = corner) } },
        )
        SettingsGroupTitle("详情页标题字号")
        SettingsStepper(
            title = "详情页标题字号",
            value = config.detailTitleSizeSp ?: 16,
            unit = "sp",
            range = com.github.tvbox.osc.mobile.ui.theme.ThemeConfig.DETAIL_TITLE_SIZE_RANGE,
            onValueChange = { value -> com.github.tvbox.osc.mobile.ui.theme.ThemeState.update { it.copy(detailTitleSizeSp = value) } },
            onReset = { com.github.tvbox.osc.mobile.ui.theme.ThemeState.update { it.copy(detailTitleSizeSp = null) } },
            canReset = config.detailTitleSizeSp != null,
        )
        SettingsSwitchRow(
            title = "保留模块品牌色",
            subtitle = "短剧、直播等模块保留各自品牌色；关闭后统一用主题强调色",
            checked = config.brandColors,
            onCheckedChange = { on -> com.github.tvbox.osc.mobile.ui.theme.ThemeState.update { it.copy(brandColors = on) } },
            divider = false,
        )
        Text(
            "旧主题（浅色/强调色/壁纸取色/染色）不生效，已不在这里放假开关。",
            fontSize = 12.5.sp, color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
        )
        Spacer(Modifier.height(8.dp))
    }
}

/** 右栏·流畅版不生效项：明说原因，不做假开关，可进整页管理文件 */
@Composable
private fun TvIneffectivePane(title: String, body: String, button: String, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Spacer(Modifier.height(14.dp))
        Text(body, fontSize = 15.sp, lineHeight = 24.sp, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        TvPaneButton(button, remember { FocusRequester() }, null, onOpen)
    }
}

/** 右栏·免责声明全文，上下键滚动 */
@Composable
private fun TvDisclaimerPane() {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Text(Disclaimer.TITLE, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.weight(1f)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                        Key.DirectionDown -> if (scroll.canScrollForward) { scope.launch { scroll.animateScrollTo(scroll.value + 520) }; true } else false
                        Key.DirectionUp -> if (scroll.canScrollBackward) { scope.launch { scroll.animateScrollTo(scroll.value - 520) }; true } else false
                        else -> false
                    }
                }
                .focusable()
                .tvHasFocusRing(RoundedCornerShape(12.dp))
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(Disclaimer.LEAD, fontSize = 14.sp, lineHeight = 22.sp, color = scheme.onSurfaceVariant)
            DisclaimerClauseList()
            Text(Disclaimer.FOOTER, fontSize = 13.sp, lineHeight = 20.sp, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** 右栏·关于 FeiPlay 全文滚动 */
@Composable
private fun TvAboutPane(version: String, onOpenLetter: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Text("关于 FeiPlay", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            if (version.isBlank()) "开发版" else "版本 $version",
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AboutContent(onOpenLetter)
            Spacer(Modifier.height(8.dp))
        }
    }
}
