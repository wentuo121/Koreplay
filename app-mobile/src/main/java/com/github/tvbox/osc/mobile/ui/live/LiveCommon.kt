package com.github.tvbox.osc.mobile.ui.live

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.github.tvbox.osc.mobile.ui.image.rememberPicModel

/** 直播强调红 #EE3552 */
val LiveRed = Color(0xFFEE3552)

/** 全屏暗色面板配色 */
object LiveDark {
    val Panel = Color(0xF00D131A)
    val Surface = Color(0xFF10161D)
    val SurfaceHigh = Color(0xFF18222B)
    val Accent = Color.White
    val AccentSoft = Color(0xFFA9C1FF)
    val Text = Color.White
    val TextSub = Color.White.copy(alpha = 0.7f)
    val TextHint = Color.White.copy(alpha = 0.5f)
    val Line = Color.White.copy(alpha = 0.10f)
}

/**
 * 台标：宽 = 高 × [widthFactor]，白底/黑底可切换。
 * 没有台标或加载失败时显示频道名首字。
 */
@Composable
fun ChannelLogo(
    url: String,
    name: String,
    height: Dp,
    dark: Boolean,
    modifier: Modifier = Modifier,
    widthFactor: Float = 1.42f,
) {
    val shape = RoundedCornerShape(height * 0.26f)
    // 流畅版实心深色底（原黑42%半透明）：白色/透明台标可见，滚动时不再逐行 alpha 混合（dark 参数保留兼容）
    val bg = Color(0xFF1F2631)
    val border = Color(0xFF333E4C)
    Box(
        modifier
            .size(width = height * widthFactor, height = height)
            .clip(shape)
            .background(bg)
            .border(0.5.dp, border, shape),
        contentAlignment = Alignment.Center,
    ) {
        val initials = remember(name) { logoInitials(name) }
        val fallback: @Composable () -> Unit = {
            Text(
                text = initials,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = (height.value * 0.34f).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        // 首字兜底常驻底层：透明/极浅台标加载成功时首字透出，不再空白白块
        fallback()
        // 按显示像素解码（原默认480px，32dp台标在TV上实际约91px）：解码/内存/滚动合成都按5倍浪费
        val density = LocalDensity.current
        val sizePx = remember(height, widthFactor, density) {
            with(density) { (height * widthFactor).roundToPx() }.coerceIn(48, 192)
        }
        val model = if (url.isBlank() || url.contains("{name}") || url == "false") null else rememberPicModel(url, sizePx)
        if (model != null) {
            // AsyncImage 而非 SubcomposeAsyncImage：每行少一层子组合，失败/加载中由底层首字兜底
            AsyncImage(
                model = model,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(height * 0.12f),
            )
        }
    }
}

private val LogoCctvRegex = Regex("(?i)^(CCTV|CGTN)[-\\s]?(\\d+\\+?|K)?")
private val LogoAsciiRegex = Regex("^[A-Za-z0-9+]+")

private fun logoInitials(name: String): String {
    val n = name.trim()
    if (n.isEmpty()) return "TV"
    val cctv = LogoCctvRegex.find(n)
    if (cctv != null) return (cctv.groupValues[1].uppercase().take(4) + cctv.groupValues[2]).take(6)
    val ascii = LogoAsciiRegex.find(n)?.value
    if (!ascii.isNullOrEmpty()) return ascii.take(5).uppercase()
    return n.take(2)
}

/** 直播 / 回看标记：半透明底 + 小圆点，不抢画面 */
@Composable
fun LiveBadge(replay: Boolean, modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1A212B))
            .padding(horizontal = if (compact) 6.dp else 7.dp, vertical = if (compact) 2.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (compact) 5.dp else 6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (replay) Color.White.copy(alpha=0.85f) else LiveRed),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = if (replay) "回看" else "直播",
            color = Color.White.copy(alpha = 0.92f),
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 视频上方的半透明信息胶囊 */
@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF1A212B))
            .border(0.5.dp, Color(0xFF333E4C), RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 列表里的小标签（回看 / 线路数） */
@Composable
fun TinyTag(text: String, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** 正在播放的跳动柱。animate=false 时静态柱且不建无限动画（全屏时列表常驻隐藏，不能在视频后空转60fps） */
@Composable
fun PlayingBars(color: Color, modifier: Modifier = Modifier, animate: Boolean = true) {
    if (!animate) {
        Row(modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            listOf(0.55f, 0.85f, 0.4f).forEach { h ->
                Box(
                    Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .graphicsLayer {
                            scaleY = h
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(color),
                )
            }
        }
        return
    }
    val transition = rememberInfiniteTransition(label = "bars")
    val phases = listOf(0, 180, 90)
    Row(modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        phases.forEach { delay ->
            val h by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(420, delayMillis = delay), RepeatMode.Reverse),
                label = "bar",
            )
            // 固定高度 + graphicsLayer 缩放：原 fillMaxHeight(h) 每帧改布局，常驻60fps重排整行
            Box(
                Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .graphicsLayer {
                        scaleY = h
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

internal fun Context.liveActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

internal fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

internal fun formatNetSpeed(bytesPerSecond: Long): String = when {
    bytesPerSecond < 1024 -> ""
    bytesPerSecond >= 1024 * 1024 -> "%.1f MB/s".format(bytesPerSecond / 1024f / 1024f)
    else -> "${bytesPerSecond / 1024} KB/s"
}
