package com.github.tvbox.osc.mobile.data.live

import com.github.tvbox.osc.util.EpgUtil
import com.github.tvbox.osc.util.HawkConfig
import com.github.tvbox.osc.util.OkGoHelper
import com.google.gson.JsonObject
import com.orhanobut.hawk.Hawk
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.regex.Matcher
import java.util.regex.Pattern
import javax.xml.parsers.DocumentBuilderFactory

/** 节目单 + 台标解析 */
object LiveEpg {
    const val DEFAULT_EPG_ADDRESS = "http://epg.51zmt.top:8000/api/diyp/?ch={name}&date={date}"
    private const val REPLAY_DAYS = 7
    /** 一天少于这么多条就算这个源没给全，换下一个源 */
    private const val MIN_DAY_PROGRAMS = 3

    private val GMT8: TimeZone = TimeZone.getTimeZone("GMT+8:00")
    // 主线程读（cached）、IO 线程写（补齐后缓存），普通 HashMap 并发读写不安全
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<LiveEpgProgram>>()

    data class Resolved(val logo: String, val tagName: String)

    /** 台标与 EPG 查询名：配置 logo 模板优先，"false" 关闭，否则查内置 epg_data.json */
    fun resolve(channel: LiveChannel, logoTemplate: String?): Resolved {
        val realName = normalize(firstPart(channel.name))
        var tagName = realName
        val logo: String? = when {
            logoTemplate.isNullOrEmpty() -> {
                val info = runCatching { EpgUtil.getEpgInfo(realName) }.getOrNull()
                if (info != null && info.getOrNull(1).orEmpty().isNotEmpty()) tagName = info[1]
                info?.getOrNull(0)
            }
            logoTemplate == "false" -> null
            else -> logoTemplate.replace("{name}", tagName)
        }
        return Resolved(logo = channel.logo.ifBlank { logo.orEmpty() }, tagName = tagName)
    }

    fun address(configEpg: String): String {
        if (configEpg.trim().length >= 5) return configEpg.trim()
        val fromSource = Hawk.get(HawkConfig.EPG_URL, "").orEmpty().trim()
        if (fromSource.length >= 5) return fromSource
        return DEFAULT_EPG_ADDRESS
    }

    fun cached(channel: LiveChannel): List<LiveEpgProgram>? = cache[cacheKey(channel)]

    /**
     * 一次换台的 EPG 拉取会话（阻塞调用，放 IO 线程）：
     * 先 [Session.today] 发布今天、再 [Session.rest] 后台补过去 6 天供回看。
     * 原版七天串行全回来才发布，弱网转圈十几秒；且取消不生效，
     * 快速换台时多个七天拉取在 IO 线程池里叠着跑抢 CPU/网络。
     * 会话内同 URL 只下载/解析一次：XMLTV 源七天是同一份大文件，
     * 原版下载七遍、DOM 解析七遍。
     */
    fun session(channel: LiveChannel, tagName: String, configEpg: String): Session =
        Session(channel, tagName, configEpg)

    class Session internal constructor(
        private val channel: LiveChannel,
        private val tagName: String,
        configEpg: String,
    ) {
        private val names = queryNames(channel.name, tagName)
        // 自定义 EPG 只给了最近一段时（如 m3u 的 x-tvg-url 回看单）靠内置源补齐
        private val sources = address(configEpg).let { address ->
            if (address == DEFAULT_EPG_ADDRESS) listOf(address) else listOf(address, DEFAULT_EPG_ADDRESS)
        }
        private val bodyCache = HashMap<String, String>()
        private val xmlCache = HashMap<String, List<LiveEpgProgram>>()
        private val todayDate = Date()

        fun today(shouldContinue: () -> Boolean): List<LiveEpgProgram> = day(0, shouldContinue)

        /** 补齐过去 6 天并缓存完整结果；中途取消返回 null，不缓存半成品 */
        fun rest(todayPrograms: List<LiveEpgProgram>, shouldContinue: () -> Boolean): List<LiveEpgProgram>? {
            val all = ArrayList(todayPrograms)
            val seen = HashSet<String>()
            for (program in todayPrograms) {
                seen.add("${program.start.time}|${program.stop.time}|${program.title}")
            }
            for (offset in 1 until REPLAY_DAYS) {
                if (!shouldContinue()) return null
                for (program in day(offset, shouldContinue)) {
                    val key = "${program.start.time}|${program.stop.time}|${program.title}"
                    if (seen.add(key)) all.add(program)
                }
            }
            if (!shouldContinue()) return null
            val result = all.sortedBy { it.start }
            cache[cacheKey(channel)] = result
            return result
        }

        private fun day(offset: Int, shouldContinue: () -> Boolean): List<LiveEpgProgram> {
            val date = Calendar.getInstance().apply {
                time = todayDate
                add(Calendar.DAY_OF_YEAR, -offset)
            }.time
            return bestDay(date, shouldContinue)
        }

        /** 一天里取条数最多的那份节目单，够 [MIN_DAY_PROGRAMS] 条就不再问下一个源 */
        private fun bestDay(date: Date, shouldContinue: () -> Boolean): List<LiveEpgProgram> {
            var best = emptyList<LiveEpgProgram>()
            for (source in sources) {
                val queryNames = if (isTemplate(source)) names else names.take(1)
                for (name in queryNames) {
                    if (!shouldContinue()) return best
                    val list = requestDay(buildUrl(source, name, date), date)
                    if (list.size > best.size) best = list
                    if (best.size >= MIN_DAY_PROGRAMS) return best
                }
            }
            return best
        }

        private fun requestDay(url: String, date: Date): List<LiveEpgProgram> {
            val body = bodyCache.getOrPut(url) { fetchBody(url) }
            val trim = body.trim()
            return when {
                trim.isEmpty() -> emptyList()
                trim.startsWith("<?xml") || trim.startsWith("<tv") || trim.contains("<programme") -> {
                    // 整份 XML 只解析一次，七天按日期切片
                    val all = xmlCache.getOrPut(url) { parseXmlAll(body, tagName) }
                    val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = GMT8 }
                    val dayStart = dayFormat.parse(dayFormat.format(date))!!
                    val dayEnd = Date(dayStart.time + TimeUnit.DAYS.toMillis(1))
                    all.filter { it.stop.after(it.start) && it.start.before(dayEnd) && it.stop.after(dayStart) }
                }
                body.contains("epg_data") || trim.startsWith("{") -> parseJson(body, date)
                else -> emptyList()
            }
        }
    }

    private fun isTemplate(address: String): Boolean =
        address.contains("{name}") || address.contains("{date}")

    private fun cacheKey(channel: LiveChannel): String =
        channel.name + "_" + SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date())

    /** 下载原文，失败返回空串（会话内按 URL 缓存，XMLTV 七天共用一份） */
    private fun fetchBody(url: String): String = runCatching {
        val client = OkGoHelper.getDefaultClient() ?: com.github.catvod.net.OkHttp.client()
        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (resp.code() != 200) "" else resp.body()?.string().orEmpty()
        }
    }.getOrDefault("")

    private fun queryNames(channelName: String, tagName: String): List<String> {
        val list = ArrayList<String>()
        fun add(v: String?) {
            val t = v?.trim().orEmpty()
            if (t.isNotEmpty() && t !in list) list.add(t)
        }
        add(tagName)
        add(normalize(firstPart(channelName)))
        add(firstPart(channelName))
        add(channelName)
        if (list.isEmpty()) list.add("")
        return list
    }

    private fun buildUrl(address: String, name: String, date: Date): String {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = GMT8 }.format(date)
        return when {
            address.contains("{name}") || address.contains("{date}") ->
                address.replace("{name}", encode(name)).replace("{date}", day)
            address.lowercase(Locale.ROOT).substringBefore('?').endsWith(".xml") -> address
            else -> address + (if (address.contains("?")) "&" else "?") + "ch=" + encode(name) + "&date=" + day
        }
    }

    private fun parseJson(response: String, date: Date): List<LiveEpgProgram> {
        val list = ArrayList<LiveEpgProgram>()
        val obj = runCatching { JSONObject(response) }.getOrNull() ?: return list
        val channelName = obj.optString("channel_name", obj.optString("channel", ""))
        if (unavailable(channelName)) return list
        val array = findArray(obj) ?: return list
        // 格式化器整份只建一次复用：原版每条节目 start/end 各新建至多 4 个 SimpleDateFormat
        val formats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
            .map { pattern -> SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = GMT8; isLenient = false } }
        val dayPrefix = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = GMT8 }.format(date)
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val title = item.optString("title", item.optString("name", ""))
                .replace(" --免费使用", "").replace("--免费使用", "").trim()
            if (title.isEmpty() || unavailable(title)) continue
            val start = parseJsonDate(dayPrefix, formats, item.optString("start", item.optString("start_time", item.optString("starttime", "")))) ?: continue
            var end = parseJsonDate(dayPrefix, formats, item.optString("end", item.optString("end_time", item.optString("endtime", "")))) ?: continue
            if (!end.after(start)) end = Date(end.time + TimeUnit.DAYS.toMillis(1))
            list.add(LiveEpgProgram(title, start, end))
        }
        return list
    }

    private fun findArray(obj: JSONObject): JSONArray? {
        obj.optJSONArray("epg_data")?.let { return it }
        obj.optJSONArray("data")?.let { return it }
        obj.optJSONArray("list")?.let { return it }
        obj.optJSONObject("data")?.let { data ->
            data.optJSONArray("epg_data")?.let { return it }
            return data.optJSONArray("list")
        }
        return null
    }

    /** formats 前两个解析带日期文本，后两个解析补上 [dayPrefix] 的纯时间文本 */
    private fun parseJsonDate(dayPrefix: String, formats: List<SimpleDateFormat>, text: String): Date? {
        val t = text.trim()
        if (t.isEmpty()) return null
        if (t.contains('-')) {
            for (format in formats.take(2)) {
                runCatching { return format.parse(t) }
            }
        } else {
            for (format in formats.drop(2)) {
                runCatching { return format.parse("$dayPrefix $t") }
            }
        }
        return null
    }

    private fun unavailable(text: String) = text.contains("未提供") || text.contains("暂无")

    /** 整份 XMLTV 一次解析出该频道全部日期的节目，会话内缓存后按天切片 */
    private fun parseXmlAll(xml: String, channelName: String): List<LiveEpgProgram> {
        val list = ArrayList<LiveEpgProgram>()
        runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isIgnoringComments = true
                isCoalescing = true
                runCatching {
                    setFeature("http://xml.org/sax/features/external-general-entities", false)
                    setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                    setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
                }
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> org.xml.sax.InputSource(StringReader("")) }
            val doc = builder.parse(org.xml.sax.InputSource(StringReader(xml)))
            val target = normalize(channelName)
            val ids = HashSet<String>()
            val channels = doc.getElementsByTagName("channel")
            for (i in 0 until channels.length) {
                val el = channels.item(i) as? Element ?: continue
                val id = el.getAttribute("id")
                if (target == normalize(id)) { ids.add(id); continue }
                val names = el.getElementsByTagName("display-name")
                for (j in 0 until names.length) {
                    if (target == normalize(names.item(j).textContent)) { ids.add(id); break }
                }
            }
            // 格式化器整份复用：原版每条 programme 新建两个 SimpleDateFormat
            val withZone = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.getDefault())
            val plain = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).apply { timeZone = GMT8 }
            val programmes = doc.getElementsByTagName("programme")
            for (i in 0 until programmes.length) {
                val el = programmes.item(i) as? Element ?: continue
                val channel = el.getAttribute("channel")
                if (channel !in ids && target != normalize(channel)) continue
                val start = parseXmlDate(el.getAttribute("start"), withZone, plain) ?: continue
                val end = parseXmlDate(el.getAttribute("stop"), withZone, plain) ?: continue
                if (!end.after(start)) continue
                val titles = el.getElementsByTagName("title")
                list.add(LiveEpgProgram(if (titles.length > 0) titles.item(0).textContent else "", start, end))
            }
        }
        return list.sortedBy { it.start }
    }

    private fun parseXmlDate(text: String, withZone: SimpleDateFormat, plain: SimpleDateFormat): Date? {
        val t = text.trim()
        if (t.isEmpty()) return null
        runCatching { return withZone.parse(t) }
        runCatching { return plain.parse(t) }
        return null
    }

    private fun firstPart(str: String): String = str.substringBefore(' ')

    fun normalize(name: String?): String {
        if (name == null) return ""
        val trim = name.trim()
        val compact = trim.replace("-", "").replace(" ", "")
        val m = CCTV.matcher(compact)
        if (m.matches()) return m.group(1)!!.uppercase(Locale.ROOT)
        if (compact.uppercase(Locale.ROOT).startsWith("CCTV")) return compact.uppercase(Locale.ROOT)
        return trim
    }

    private fun encode(value: String): String =
        runCatching { URLEncoder.encode(value, "UTF-8").replace("+", "%20") }.getOrDefault(value)

    private val CCTV: Pattern = Pattern.compile("(?i)^(CCTV\\d+(?:\\+|K)?)(?:[\\u4e00-\\u9fa5].*|$)")
}

/** 生成回看地址 */
object LiveCatchup {
    private val TOKEN: Pattern = Pattern.compile("(\\$?\\{[^}]*\\})")
    private val TAG: Pattern = Pattern.compile("\\{([^}]*)\\}")

    fun supported(url: String, channelCatchup: JsonObject?, configCatchup: JsonObject?): Boolean {
        if (url.isBlank()) return false
        val obj = pick(channelCatchup, configCatchup)
        if (hasSource(obj)) {
            val regex = value(obj, "regex")
            if (regex.isEmpty()) return true
            return runCatching { url.contains(regex) || Pattern.compile(regex).matcher(url).find() }.getOrDefault(false)
        }
        return url.contains("/PLTV/")
    }

    fun build(url: String, program: LiveEpgProgram, channelCatchup: JsonObject?, configCatchup: JsonObject?): String? {
        val obj = pick(channelCatchup, configCatchup)
        if (hasSource(obj)) {
            val source = formatSource(value(obj, "source"), program)
            return if ("default".equals(value(obj, "type"), ignoreCase = true)) source
            else append(url, value(obj, "replace"), source)
        }
        if (!url.contains("/PLTV/")) return null
        return append(url, "/PLTV/,/TVOD/", "?playseek=" + time(program.start, "yyyyMMddHHmmss") + "-" + time(program.stop, "yyyyMMddHHmmss"))
    }

    private fun pick(channel: JsonObject?, config: JsonObject?): JsonObject? = if (hasSource(channel)) channel else config

    private fun hasSource(obj: JsonObject?) = value(obj, "source").isNotEmpty()

    private fun value(obj: JsonObject?, key: String): String {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull) return ""
        return runCatching { obj.get(key).asString }.getOrDefault("")
    }

    private fun append(url: String, replace: String, source: String): String {
        var replay = url
        val parts = replace.split(",", limit = 2)
        if (parts.size == 2 && parts[0].isNotEmpty()) {
            replay = runCatching { replay.replace(Regex(parts[0]), parts[1]) }.getOrDefault(replay)
        }
        val q = replay.indexOf('?')
        val src = if (q >= 0 && q < replay.length - 1) source.replace("?", "&") else source
        return replay + src
    }

    private fun formatSource(source: String, program: LiveEpgProgram): String {
        val m = TOKEN.matcher(source)
        val sb = StringBuffer()
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(token(m.group(1)!!, program)))
        m.appendTail(sb)
        return sb.toString()
    }

    private fun token(token: String, program: LiveEpgProgram): String {
        val m = TAG.matcher(token)
        if (!m.find()) return ""
        val tag = m.group(1) ?: return ""
        if (tag.startsWith("utcend:")) return (program.stop.time / 1000).toString()
        if (tag.startsWith("utc:")) return (program.start.time / 1000).toString()
        val b = tag.indexOf(')')
        if (tag.startsWith("(b") && b >= 0) return time(program.start, tag.substring(b + 1))
        if (tag.startsWith("(e") && b >= 0) return time(program.stop, tag.substring(b + 1))
        return ""
    }

    private fun time(value: Date, pattern: String): String {
        if (pattern == "timestamp") return (value.time / 1000).toString()
        return runCatching { SimpleDateFormat(pattern, Locale.getDefault()).format(value) }.getOrDefault("")
    }
}
