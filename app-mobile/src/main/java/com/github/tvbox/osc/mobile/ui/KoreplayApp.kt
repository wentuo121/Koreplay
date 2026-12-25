package com.github.tvbox.osc.mobile.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.tvbox.osc.mobile.MainActivity
import com.github.tvbox.osc.mobile.ui.settings.Disclaimer
import com.github.tvbox.osc.mobile.ui.settings.DisclaimerGate
import com.github.tvbox.osc.mobile.ui.theme.KoreplayTheme
import com.github.tvbox.osc.mobile.ui.theme.SystemBarIconApplier
import com.github.tvbox.osc.mobile.ui.theme.ThemeState
import com.github.tvbox.osc.mobile.ui.theme.isDark

/** 主题外壳：沉浸页声明栈顶优先，无声明跟随深浅模式 */
@Composable
fun KoreplayApp(onDecline: () -> Unit = {}) {
    val config by ThemeState.config.collectAsStateWithLifecycle()
    val dark = config.isDark()
    val context = LocalContext.current
    val activity = context as? MainActivity
    DisposableEffect(activity) {
        activity?.registerHomeUpdateUi()
        onDispose {}
    }
    val pluginManagerVisibleState = if (activity != null) {
        activity.pluginManagerVisible.collectAsStateWithLifecycle()
    } else {
        null
    }
    val pluginManagerVisible = pluginManagerVisibleState?.value == true
    val window = (context as? ComponentActivity)?.window
    val systemBarController = remember(window) {
        window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    SystemBarIconApplier(defaultLightIcons = dark) { lightStatusIcons, lightNavigationIcons ->
        systemBarController?.let { controller ->
            val darkStatusIcons = !lightStatusIcons
            val darkNavigationIcons = !lightNavigationIcons
            if (controller.isAppearanceLightStatusBars != darkStatusIcons) {
                controller.isAppearanceLightStatusBars = darkStatusIcons
            }
            if (controller.isAppearanceLightNavigationBars != darkNavigationIcons) {
                controller.isAppearanceLightNavigationBars = darkNavigationIcons
            }
        }
    }

    KoreplayTheme(config) {
        var accepted by remember { mutableStateOf(Disclaimer.isAccepted()) }
        if (accepted) {
            // 原 UI 原样，只改内部与遥控焦点
            androidx.compose.runtime.LaunchedEffect(Unit) { cleanRemovedPresetApis() }
            MobileRoot()
            if (activity != null && pluginManagerVisible) {
                activity.PluginToolsContent()
            }
        } else {
            DisclaimerGate(
                onAccept = {
                    Disclaimer.accept()
                    accepted = true
                },
                onDecline = onDecline,
            )
        }
    }
}

/**
 * 不预置任何接口，用户自己添加。旧版曾预置过两个接口，
 * 这里按地址哈希清掉已写入的条目，覆盖安装也不再出现。
 */
private fun cleanRemovedPresetApis() {
    // 一次性迁移：清完打标记，之后每次启动不再全表哈希 + 回写 Hawk
    if (com.orhanobut.hawk.Hawk.get("kp_preset_cleaned_v1", false)) return
    runCatching {
        val removedHashes = setOf(
            "e34ff723d16fbe96ed73db4cc52cc1153d0a8be7cb3fedab5825d15ae22f8e09",
            "25dd007a50f1105281b58f576c8896b5a3dc717a466166ede65da289d0c644d7",
        )
        fun isRemoved(url: String): Boolean {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(url.trim().toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) } in removedHashes
        }
        val lines = com.orhanobut.hawk.Hawk.get(
            com.github.tvbox.osc.util.HawkConfig.API_LINE_LIST, ArrayList<String>()
        ).filter {
            it.isNotBlank() &&
                !isRemoved(com.github.tvbox.osc.util.HistoryHelper.getApiLineUrl(it))
        }
        com.orhanobut.hawk.Hawk.put(
            com.github.tvbox.osc.util.HawkConfig.API_LINE_LIST, ArrayList(lines)
        )
        var active = com.orhanobut.hawk.Hawk.get(
            com.github.tvbox.osc.util.HawkConfig.API_URL, ""
        ).orEmpty().trim()
        if (isRemoved(active)) {
            active = ""
            com.orhanobut.hawk.Hawk.put(com.github.tvbox.osc.util.HawkConfig.API_URL, "")
        }
        if (active.isBlank() && lines.isNotEmpty()) {
            val first = com.github.tvbox.osc.util.HistoryHelper.getApiLineUrl(lines.first())
            if (first.isNotBlank()) {
                com.orhanobut.hawk.Hawk.put(com.github.tvbox.osc.util.HawkConfig.API_URL, first)
            }
        }
        com.orhanobut.hawk.Hawk.put("kp_preset_cleaned_v1", true)
    }
}
