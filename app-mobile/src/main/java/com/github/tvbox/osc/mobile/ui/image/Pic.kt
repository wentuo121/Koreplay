package com.github.tvbox.osc.mobile.ui.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.request.crossfade
import coil3.size.Scale
import com.google.gson.JsonParser

/** 按域名补 Referer：豆瓣、腾讯、优酷这些图源都有防盗链 */
private fun autoReferer(url: String): String? {
    val lower = url.lowercase()
    return when {
        lower.contains("doubanio.com") || lower.contains("douban.com") -> "https://movie.douban.com/"
        lower.contains("qpic.cn") || lower.contains("v.qq.com") -> "https://v.qq.com/"
        lower.contains("ykimg.com") || lower.contains("youku.com") -> "https://www.youku.com/"
        lower.contains("iqiyipic.com") || lower.contains("iqiyi.com") -> "https://www.iqiyi.com/"
        lower.contains("mgtv.com") || lower.contains("hunantv.com") -> "https://www.mgtv.com/"
        lower.contains("sohucs.com") || lower.contains("sohu.com") -> "https://tv.sohu.com/"
        lower.contains("sinaimg.cn") || lower.contains("weibo.com") -> "https://weibo.com/"
        lower.contains("126.net") || lower.contains("163.com") -> "https://music.163.com/"
        lower.contains("hdslb.com") || lower.contains("bilibili.com") -> "https://www.bilibili.com/"
        lower.contains("tmdb.org") || lower.contains("themoviedb.org") -> "https://www.themoviedb.org/"
        else -> runCatching {
            val uri = Uri.parse(url)
            val host = uri.host
            if (host.isNullOrEmpty()) null else "${uri.scheme ?: "http"}://$host/"
        }.getOrNull()
    }
}

/** 解析 TVBox 图片地址，规则同 core 的 ImgUtil.getUrl */
private fun parse(raw: String): Pair<String, NetworkHeaders?> {
    if (raw.startsWith("data:")) return raw to null
    val url = raw.substringBefore('@')
    if (url.isEmpty()) return "" to null

    val builder = NetworkHeaders.Builder()
    var hasHeader = false
    var hasReferer = false

    raw.substringAfter("@Headers=", "")
        .takeIf { it.isNotEmpty() }
        ?.substringBefore('@')
        ?.let { encoded ->
            runCatching { JsonParser.parseString(Uri.decode(encoded)).asJsonObject }
                .getOrNull()
                ?.entrySet()
                ?.forEach { (k, v) ->
                    builder.set(k, v.asString)
                    hasHeader = true
                    if (k.equals("Referer", ignoreCase = true)) hasReferer = true
                }
        }

    fun valueOf(key: String): String? =
        raw.substringAfter("@$key=", "").takeIf { it.isNotEmpty() }?.substringBefore('@')

    valueOf("Cookie")?.let { builder.set("Cookie", it); hasHeader = true }
    valueOf("User-Agent")?.let { builder.set("User-Agent", it); hasHeader = true }
    valueOf("Referer")?.let { builder.set("Referer", it); hasHeader = true; hasReferer = true }

    // 地址没带 Referer 时按域名补一个，防盗链的图才拉得到
    if (!hasReferer) {
        autoReferer(url)?.let { builder.set("Referer", it); hasHeader = true }
    }

    return url to if (hasHeader) builder.build() else null
}

/** 旧签名保持不动：已发布的插件按这个 ABI 调用，签名一变它们就得重发 */
@Composable
fun rememberPicModel(raw: String?, sizePx: Int? = null): ImageRequest? =
    rememberPicModelFade(raw, sizePx ?: 480, 0) // 流畅版：海报按卡片实际尺寸解码上限480px，无交叉淡入重绘

/** 详情大图专用：按显示像素解码，放宽 TV 960 上限（单张大图，内存可控） */
@Composable
fun rememberPicModelLarge(raw: String?, widthPx: Int, heightPx: Int): ImageRequest? {
    val context = LocalContext.current
    // 上限 1600x1600：整屏英雄图/大海报够清晰，单张 ARGB 约 10MB 内，不给小卡走这条
    val w = widthPx.coerceIn(1, 1600)
    val h = heightPx.coerceIn(1, 1600)
    return remember(raw, w, h, context) {
        if (raw.isNullOrBlank()) return@remember null
        val (url, headers) = parse(raw)
        if (url.isEmpty()) null
        else ImageRequest.Builder(context)
            .data(url)
            .apply { headers?.let { httpHeaders(it) } }
            .size(w, h)
            .crossfade(0)
            .build()
    }
}

/** 主题预览要自己定渐变时长 */
@Composable
fun rememberPicModelFade(raw: String?, sizePx: Int? = null, crossfadeMs: Int = 180): ImageRequest? {
    val context = LocalContext.current
    // 流畅版 TV：显式 ImageRequest 不带 size 会绕过布局约束按原图全尺寸解码
    // （推荐屏 w780 海报/w1280 剧照给小卡用），且交叉淡入每图多画十几帧。
    // TV 上统一封顶 960px、关淡入；调用方传了更小尺寸照用小的。手机原样。
    val tv = com.github.tvbox.osc.mobile.ui.theme.isTvUi()
    val effSizePx = if (tv) minOf(sizePx ?: 960, 960) else sizePx
    val effCrossfadeMs = if (tv) 0 else crossfadeMs
    return remember(raw, effSizePx, effCrossfadeMs, context) {
        if (raw.isNullOrBlank()) return@remember null
        val (url, headers) = parse(raw)
        if (url.isEmpty()) null
        else ImageRequest.Builder(context)
            .data(url)
            .apply { headers?.let { httpHeaders(it) } }
            // sizePx 用于动图 logo：容器虽小，但按较大分辨率解码，避免动图被压成单帧
            .apply { effSizePx?.let { size(it) } }
            .crossfade(effCrossfadeMs)
            .build()
    }
}

/** 缩略取样请求：压到 [sidePx] 边长、等比缩放、关硬件位图，要读像素算背景亮度 */
fun picSampleRequest(context: Context, raw: String?, sidePx: Int): ImageRequest? {
    if (raw.isNullOrBlank()) return null
    val (url, headers) = parse(raw)
    if (url.isEmpty()) return null
    return ImageRequest.Builder(context)
        .data(url)
        .apply { headers?.let { httpHeaders(it) } }
        .size(sidePx)
        .scale(Scale.FIT)
        .allowHardware(false)
        .bitmapConfig(Bitmap.Config.ARGB_8888)
        .build()
}

/** 原生 View 海报墙用：解析后的地址+请求头，规则与 Compose 版一致 */
internal fun picDataAndHeaders(raw: String?): Pair<String, NetworkHeaders?>? {
    if (raw.isNullOrBlank()) return null
    val parsed = parse(raw)
    return if (parsed.first.isEmpty()) null else parsed
}
