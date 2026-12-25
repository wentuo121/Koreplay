package com.github.tvbox.osc.mobile.ui.player

import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.github.tvbox.osc.mobile.ui.search.isTvDevice
import java.util.WeakHashMap

/**
 * [owning] = 播放器本体（手势层）持有，退出播放时恢复原亮度；
 * 亮度面板传 false，关面板不还原，调好的亮度一直生效到退出播放。
 */
@Composable
internal fun rememberPlayerBrightness(owning: Boolean = true): PlayerBrightness {
    val window = LocalActivity.current?.window
    val tv = isTvDevice()
    val brightness = remember(window, tv, owning) { PlayerBrightness(window, tv, owning) }
    DisposableEffect(brightness) { onDispose(brightness::release) }
    return brightness
}

/**
 * TV 视频亮度（SurfaceView 版）：渲染层退回 SurfaceView 保画面后，ColorMatrix 增益
 * 用不了（那需要 TextureView，而 TextureView 在盒子上真机有声音没画面）。
 * 改黑遮罩：只盖视频层、控件/弹幕在它之上不受影响。黑遮罩是像素乘 (1-alpha)，
 * 黑位还是黑、色相不变，不像旧白遮罩把黑位抬高发灰发白。
 * 为留出往上调亮的余量，50% 基准带 15% 黑遮罩，100% 遮罩为 0（原画面全亮，
 * 相对基准约 1.18 倍），2% 遮罩 88%（约 0.12 倍）。代价：默认 50% 比原画面略暗，
 * 想要全亮拉到 100%。点播小窗/全屏/直播共用，退出播放 level 复位 50%。
 */
@Composable
internal fun PlayerDimOverlay() {
    if (!isTvDevice()) return
    val level = playerOverlayLevel.floatValue
    val alpha = when {
        level >= 1f -> 0f
        level > 0.5f -> 0.15f * (1f - level) / 0.5f
        else -> 0.15f + (0.5f - level).coerceAtLeast(0f) / 0.48f * 0.73f
    }.coerceIn(0f, 0.88f)
    if (alpha > 0.001f) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = alpha)))
    }
}

/** TV 视频亮度 0.02~1，0.5 = 基准（15% 黑遮罩），1 = 原画面全亮。点播/直播/面板共享一份。 */
internal val playerOverlayLevel = mutableFloatStateOf(0.5f)

/** 点播和直播共用 Activity 窗口。内联播放叠在另一播放器上时，按最后一次手势决定亮度。 */
internal class PlayerBrightness(
    private val window: Window?,
    private val tv: Boolean = false,
    private val owning: Boolean = true,
) {
    private val owner = Any()

    /** 重置档：50% 为基准，TV 是原画面、还能往上调亮；手机窗口亮度 50% 为中档。 */
    val defaultLevel: Float get() = 0.5f

    val gestureStart: Float
        get() = if (tv) playerOverlayLevel.floatValue
        else window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f

    fun set(value: Float) {
        if (tv) {
            playerOverlayLevel.floatValue = value.coerceIn(0.02f, 1f)
            return
        }
        val window = window ?: return
        val active = windows.getOrPut(window) { Overrides(window.attributes.screenBrightness) }
        val key = if (owning) owner else panelOwner
        active.levels.remove(key)
        active.levels[key] = value
        window.attributes = window.attributes.apply { screenBrightness = value }
    }

    fun release() {
        if (!owning) return
        if (tv) {
            playerOverlayLevel.floatValue = 0.5f
            return
        }
        val window = window ?: return
        val active = windows[window] ?: return
        val last = active.levels.keys.lastOrNull()
        val wasCurrent = last === owner || last === panelOwner
        val removedOwn = active.levels.remove(owner)
        val removedPanel = active.levels.remove(panelOwner)
        if (removedOwn == null && removedPanel == null) return
        if (active.levels.isEmpty()) windows.remove(window)
        if (wasCurrent) {
            window.attributes = window.attributes.apply { screenBrightness = active.levels.values.lastOrNull() ?: active.original }
        }
    }

    private class Overrides(val original: Float) {
        val levels = LinkedHashMap<Any, Float>()
    }

    private companion object {
        val windows = WeakHashMap<Window, Overrides>()

        /** 亮度面板（非持有者）共用的登记键，退出播放时随本体一起清掉。 */
        val panelOwner = Any()
    }
}
