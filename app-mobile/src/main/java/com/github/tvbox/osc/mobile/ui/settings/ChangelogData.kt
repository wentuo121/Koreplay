package com.github.tvbox.osc.mobile.ui.settings

// git 提交记录，由 syncChangelog 任务生成，作为更新日志数据
object ChangelogData {
    data class Entry(val hash: String, val date: String, val message: String)

    val entries: List<Entry> = listOf(
        Entry("023a0a9", "2026-12-22", "重构官网为双端统一克制风格，移除多主题并统一指向公开仓库"),
    )
}
