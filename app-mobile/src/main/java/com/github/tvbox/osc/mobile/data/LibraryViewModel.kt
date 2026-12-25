package com.github.tvbox.osc.mobile.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import com.github.tvbox.osc.api.ApiConfig
import com.github.tvbox.osc.base.App
import com.github.tvbox.osc.bean.VodInfo
import com.github.tvbox.osc.cache.RoomDataManger
import com.github.tvbox.osc.cache.VodCollect
import com.github.tvbox.osc.data.AppDataManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 收藏条目，对应 VodCollect 表 */
data class FavoriteItem(
    val rowId: Int,
    val vodId: String,
    val sourceKey: String,
    val name: String,
    val pic: String,
    val updateTime: Long,
    val sourceName: String?,
) {
    val vodItem: VodItem
        get() = VodItem(
            id = vodId,
            name = name,
            pic = pic,
            note = "",
            year = 0,
            type = "",
            area = "",
            sourceKey = sourceKey,
            tag = "",
        )
}

/** 历史条目：VodInfo 全量在手（删除/续播定位都要用），time 取 VodRecord.updateTime */
data class HistoryItem(
    val historyApi: String,
    val vodInfo: VodInfo,
    val updateTime: Long,
    val sourceName: String?,
) {
    val hasProgress: Boolean
        get() = vodInfo.playPosition > 0 && vodInfo.totalDuration > 0
    val progressRatio: Float
        get() = if (hasProgress) (vodInfo.playPosition.toFloat() / vodInfo.totalDuration).coerceIn(0f, 1f) else 0f
    val episodeName: String?
        get() = vodInfo.seriesMap?.get(vodInfo.playFlag)?.getOrNull(vodInfo.playIndex)?.name

    /**
     * 「看到的第几集」：供历史卡片展示。
     * seriesMap 不落库，优先用 saveHistory 快照的 watchedEpisodeName，其次现算 episodeName，
     * 再退回片源备注 note；全空时返回 null（卡片不显示这一行）。
     */
    val watchedText: String?
        get() = listOf(vodInfo.watchedEpisodeName, episodeName, vodInfo.note)
            .firstOrNull { !it.isNullOrBlank() }?.trim()
    val vodItem: VodItem
        get() = VodItem(
            id = vodInfo.id.orEmpty(),
            name = vodInfo.name.orEmpty(),
            pic = vodInfo.pic.orEmpty(),
            note = vodInfo.note.orEmpty(),
            year = vodInfo.year,
            type = vodInfo.type.orEmpty(),
            area = vodInfo.area.orEmpty(),
            sourceKey = vodInfo.sourceKey.orEmpty(),
            tag = "",
        )
}

data class LibraryUiState(
    val favorites: List<FavoriteItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val favoritesLoading: Boolean = true,
    val historyLoading: Boolean = true,
    val historyApi: String? = null,
    val totalWatchedMs: Long = 0L,
)

/** 收藏页/历史页的 Room 存储（RoomDataManger + 两个 DAO） */
class LibraryViewModel : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private val gson = Gson()

    private var favoritesObserver: Job? = null
    private var historyObserver: Job? = null

    // 启动懒加载：构造时不预查 Room（历史全表 + 逐条 Gson 解析）。
    // 进历史/收藏页时由 MobileRoot 调 loadHistory/loadFavorites，观察建立后 flow 自动推送。

    fun loadFavorites() {
        // 已在观察就别重查：Room flow 变化自动推送。原每次进收藏页都取消观察、
        // 全表重查+重映射，进页 CPU 与首帧抢资源。
        if (favoritesObserver?.isActive == true) return
        favoritesObserver?.cancel()
        favoritesObserver = viewModelScope.launch {
            AppDataManager.get().vodCollectDao.observeAll().asFlow().map { rows -> rows.map { it.toItem() } }
                .flowOn(Dispatchers.IO).collect { list -> _state.update { it.copy(favorites = list, favoritesLoading = false) } }
        }
    }

    fun loadHistory(apiUrl: String = RoomDataManger.currentHistoryApi()) {
        // 同接口已在观察就别重查：原每次进历史页都全表重查+逐条 Gson 解析 dataJson，
        // 条目多时进页明显卡；新记录由 Room flow 自动推送。
        if (historyObserver?.isActive == true && _state.value.historyApi == apiUrl) return
        historyObserver?.cancel()
        if (_state.value.historyApi != apiUrl) {
            _state.update { it.copy(historyApi = apiUrl, history = emptyList(), historyLoading = true, totalWatchedMs = 0) }
        }
        historyObserver = viewModelScope.launch {
            launch {
                WatchTimeStore.initialize(App.getInstance())
                WatchTimeStore.totalWatchedMs(apiUrl).collect { total ->
                    _state.update { it.copy(totalWatchedMs = total) }
                }
            }
            AppDataManager.get().vodRecordDao.observeHistory(apiUrl).asFlow().map { records ->
                records.mapNotNull { record ->
                    val info = parseVodInfo(record.dataJson) ?: return@mapNotNull null
                    if (info.name.isNullOrBlank()) return@mapNotNull null
                    info.sourceKey = record.sourceKey
                    HistoryItem(apiUrl, info, record.updateTime, ApiConfig.get().getSource(record.sourceKey)?.name)
                }
            }.flowOn(Dispatchers.IO).collect { list ->
                _state.update { it.copy(history = list, historyLoading = false) }
            }
        }
    }

    fun deleteFavorite(item: FavoriteItem) {
        viewModelScope.launch(Dispatchers.IO) {
            RoomDataManger.deleteVodCollect(item.rowId)
        }
    }

    fun clearFavorites() {
        viewModelScope.launch(Dispatchers.IO) {
            RoomDataManger.deleteVodCollectAll()
        }
    }

    fun deleteHistory(item: HistoryItem) {
        viewModelScope.launch(Dispatchers.IO) {
            AppDataManager.get().vodRecordDao.delete(item.historyApi, item.vodInfo.sourceKey, item.vodInfo.id)
        }
    }

    fun clearHistory() {
        val apiUrl = _state.value.historyApi ?: return
        viewModelScope.launch(Dispatchers.IO) { AppDataManager.get().vodRecordDao.deleteAll(apiUrl) }
    }

    private fun parseVodInfo(json: String?): VodInfo? = runCatching {
        json?.takeIf { it.isNotBlank() }?.let { gson.fromJson<VodInfo>(it, object : TypeToken<VodInfo>() {}.type) }
    }.getOrNull()

    private fun VodCollect.toItem() = FavoriteItem(
        rowId = id,
        vodId = vodId.orEmpty(),
        sourceKey = sourceKey.orEmpty(),
        name = name.orEmpty(),
        pic = pic.orEmpty(),
        updateTime = updateTime,
        sourceName = ApiConfig.get().getSource(sourceKey)?.name,
    )
}
