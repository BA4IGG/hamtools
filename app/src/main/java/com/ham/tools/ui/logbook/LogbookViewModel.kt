package com.ham.tools.ui.logbook

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ham.tools.data.logbook.AdifCodec
import com.ham.tools.data.logbook.Bands
import com.ham.tools.data.logbook.CsvCodec
import com.ham.tools.data.logbook.LogbookCloudApi
import com.ham.tools.data.logbook.LogbookCloudResult
import com.ham.tools.data.logbook.LogbookData
import com.ham.tools.data.logbook.LogbookIds
import com.ham.tools.data.logbook.LogbookMerge
import com.ham.tools.data.logbook.LogbookRepository
import com.ham.tools.data.logbook.LogbookStats
import com.ham.tools.data.logbook.LogbookStatsBuilder
import com.ham.tools.data.logbook.LogbookSyncError
import com.ham.tools.data.logbook.LogbookTime
import com.ham.tools.data.logbook.LogbookValidation
import com.ham.tools.data.logbook.QsoRecord
import com.ham.tools.data.logbook.QslFlag
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LogbookSyncPhase { LOCAL_ONLY, SYNCING, SYNCED, FAILED }

data class LogbookSyncUi(
    val phase: LogbookSyncPhase = LogbookSyncPhase.LOCAL_ONLY,
    val signedIn: Boolean = false,
    val detail: String = "未登录，日志仅保存在本机",
    val lastSyncedAt: Long = 0L
)

data class LogbookUiState(
    val loading: Boolean = true,
    val data: LogbookData = LogbookData(),
    val query: String = "",
    val bandFilter: String? = null,
    val modeFilter: String? = null,
    val yearFilter: String? = null,
    val sync: LogbookSyncUi = LogbookSyncUi(),
    val message: String? = null
) {
    val stats: LogbookStats
        get() = LogbookStatsBuilder.build(data)

    /** 当前筛选结果，已按 UTC 日期时间倒序。 */
    fun filtered(): List<QsoRecord> {
        val list = data.live.filter { record ->
            record.matches(query) &&
                (bandFilter == null || record.band == bandFilter ||
                    (bandFilter == "未填波段" && record.band.isBlank())) &&
                (modeFilter == null || record.mode == modeFilter) &&
                (yearFilter == null || LogbookTime.yearOf(record.qsoDate) == yearFilter)
        }
        return LogbookMerge.sort(list)
    }
}

/**
 * 通联日志的状态与业务逻辑。
 *
 * 本机文件始终是工作副本：未登录、服务端 404、网络失败都不影响记录、检索与导出。
 * 登录后才做「拉取 → 按 updatedAt 合并 → 回推」，失败时只更新同步状态，不改本地数据。
 */
class LogbookViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = LogbookRepository(application)
    private val _state = MutableStateFlow(LogbookUiState())
    val state: StateFlow<LogbookUiState> = _state.asStateFlow()

    private var cloudApi: LogbookCloudApi? = null
    private var boundToken: String? = null
    private var syncReady = false
    private var syncJob: Job? = null
    private var pushJob: Job? = null

    init {
        viewModelScope.launch {
            val data = repo.readAsync()
            _state.update { it.copy(loading = false, data = data) }
        }
    }

    fun bindSession(token: String?) {
        if (token == boundToken) return
        boundToken = token
        syncJob?.cancel()
        pushJob?.cancel()
        syncReady = false
        cloudApi = token?.takeIf { it.isNotBlank() }?.let { LogbookCloudApi(it) }
        _state.update {
            it.copy(
                sync = if (cloudApi == null) {
                    LogbookSyncUi(phase = LogbookSyncPhase.LOCAL_ONLY, signedIn = false)
                } else {
                    LogbookSyncUi(
                        phase = LogbookSyncPhase.LOCAL_ONLY,
                        signedIn = true,
                        detail = "已登录，正在同步…"
                    )
                }
            )
        }
        if (cloudApi != null) syncNow()
    }

    fun setQuery(value: String) = _state.update { it.copy(query = value) }

    fun showMessage(text: String) = _state.update { it.copy(message = text) }

    fun setBandFilter(value: String?) = _state.update { it.copy(bandFilter = value) }

    fun setModeFilter(value: String?) = _state.update { it.copy(modeFilter = value) }

    fun setYearFilter(value: String?) = _state.update { it.copy(yearFilter = value) }

    fun clearFilters() = _state.update {
        it.copy(bandFilter = null, modeFilter = null, yearFilter = null, query = "")
    }

    /** 新记录草稿：继承最近一条记录的「我的呼号/网格」，减少每次重复输入。 */
    fun draft(): QsoRecord {
        val latest = _state.value.data.live.firstOrNull { it.myCall.isNotBlank() }
        return QsoRecord(
            id = LogbookIds.newId(),
            call = "",
            qsoDate = LogbookTime.utcDate(),
            timeOn = LogbookTime.utcTime(),
            mode = "SSB",
            rstSent = "59",
            rstRcvd = "59",
            myCall = latest?.myCall.orEmpty(),
            myGrid = latest?.myGrid.orEmpty(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
    }

    /** 校验并保存；返回 true 表示已落盘。 */
    fun save(record: QsoRecord): Boolean {
        val now = System.currentTimeMillis()
        val normalized = record.copy(
            call = LogbookValidation.normalizeCallsign(record.call),
            myCall = LogbookValidation.normalizeCallsign(record.myCall),
            myGrid = record.myGrid.trim().uppercase(),
            theirGrid = record.theirGrid.trim().uppercase(),
            band = record.band.trim().ifBlank {
                Bands.fromFrequency(record.freqMhz).orEmpty()
            },
            mode = record.mode.trim().uppercase().ifBlank { "SSB" },
            rstSent = record.rstSent.trim().ifBlank { "59" },
            rstRcvd = record.rstRcvd.trim().ifBlank { "59" },
            createdAt = if (record.createdAt == 0L) now else record.createdAt,
            updatedAt = now
        )
        val error = LogbookValidation.validate(normalized)
        if (error.isNotEmpty()) {
            _state.update { it.copy(message = error) }
            return false
        }
        persist(LogbookMerge.upsert(_state.value.data, normalized))
        _state.update { it.copy(message = "已保存 ${normalized.call} ${normalized.qsoDate} ${normalized.timeOn}Z") }
        return true
    }

    fun delete(id: String) {
        persist(LogbookMerge.softDelete(_state.value.data, id))
        _state.update { it.copy(message = "记录已删除，可在回收站恢复") }
    }

    fun restore(id: String) {
        persist(LogbookMerge.restore(_state.value.data, id))
        _state.update { it.copy(message = "记录已恢复") }
    }

    fun updateQsl(id: String, sent: QslFlag? = null, rcvd: QslFlag? = null) {
        persist(LogbookMerge.updateQsl(_state.value.data, id, qslSent = sent, qslRcvd = rcvd))
    }

    /**
     * QSL 交换创建成功后回写日志：按「呼号 + UTC 日期」找最近一条记录，
     * 标记为「已申请」并记住交换 id，后续可在详情里看到关联状态。
     */
    fun attachExchange(call: String, qsoDate: String, exchangeId: Long) {
        val target = _state.value.data.live
            .filter {
                it.call.equals(LogbookValidation.normalizeCallsign(call), ignoreCase = true) &&
                    (qsoDate.isBlank() || it.qsoDate == qsoDate)
            }
            .maxByOrNull { it.qsoDate + it.timeOn }
            ?: return
        persist(
            LogbookMerge.updateQsl(
                _state.value.data,
                target.id,
                qslSent = QslFlag.REQUESTED,
                exchangeId = exchangeId
            )
        )
    }

    fun importText(text: String, adif: Boolean): Boolean {
        val now = System.currentTimeMillis()
        val parsed = if (adif) AdifCodec.parse(text, now) else CsvCodec.parse(text, now)
        if (parsed.isEmpty()) {
            _state.update {
                it.copy(message = if (adif) "没有解析到 ADIF 记录，请检查文件格式" else "没有解析到 CSV 记录，请检查表头")
            }
            return false
        }
        val existing = _state.value.data.records.map { it.id }.toSet()
        val added = parsed.count { it.id !in existing }
        val updated = parsed.size - added
        val merged = LogbookMerge.upsertAll(
            _state.value.data,
            parsed.map { it.copy(createdAt = now, updatedAt = now) }
        )
        persist(merged)
        _state.update {
            it.copy(message = "导入完成：新增 $added 条，覆盖 $updated 条，当前共 ${merged.liveCount} 条")
        }
        return true
    }

    fun exportAdif(): String = AdifCodec.export(_state.value.data.live)

    fun exportCsv(): String = CsvCodec.export(_state.value.data.live)

    fun clearAll() {
        val api = cloudApi
        viewModelScope.launch {
            val localOk = repo.clear()
            _state.update {
                it.copy(
                    data = LogbookData(),
                    message = if (localOk) "本机日志已清空" else "本机日志清空失败，请稍后重试"
                )
            }
            syncReady = false
            if (api != null) {
                when (val result = api.clear()) {
                    is LogbookCloudResult.Success -> Unit
                    is LogbookCloudResult.Failure -> _state.update {
                        it.copy(message = "本机已清空，但云端清除失败：${describe(result)}")
                    }
                }
            }
        }
    }

    fun syncNow() {
        val api = cloudApi ?: run {
            _state.update {
                it.copy(
                    sync = it.sync.copy(
                        phase = LogbookSyncPhase.LOCAL_ONLY,
                        detail = "未登录，日志仅保存在本机"
                    )
                )
            }
            return
        }
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _state.update { it.copy(sync = it.sync.copy(phase = LogbookSyncPhase.SYNCING, detail = "正在同步…")) }
            when (val fetched = api.fetch()) {
                is LogbookCloudResult.Success -> {
                    val merged = LogbookMerge.merge(_state.value.data, fetched.value)
                    persist(merged, push = false)
                    when (val pushed = api.push(merged)) {
                        is LogbookCloudResult.Success -> {
                            syncReady = true
                            _state.update {
                                it.copy(
                                    sync = it.sync.copy(
                                        phase = LogbookSyncPhase.SYNCED,
                                        detail = "已同步 ${merged.liveCount} 条记录",
                                        lastSyncedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                        is LogbookCloudResult.Failure -> {
                            syncReady = false
                            _state.update {
                                it.copy(
                                    sync = it.sync.copy(
                                        phase = LogbookSyncPhase.FAILED,
                                        detail = "拉取成功，回推失败：${describe(pushed)}"
                                    )
                                )
                            }
                        }
                    }
                }
                is LogbookCloudResult.Failure -> {
                    syncReady = false
                    _state.update {
                        it.copy(
                            sync = it.sync.copy(
                                phase = LogbookSyncPhase.FAILED,
                                detail = describe(fetched)
                            )
                        )
                    }
                }
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun persist(data: LogbookData, push: Boolean = true) {
        _state.update { it.copy(data = data) }
        viewModelScope.launch {
            val ok = repo.saveAsync(data)
            if (!ok) {
                _state.update { it.copy(message = "日志保存失败，请检查设备存储空间") }
            }
        }
        if (push) schedulePush()
    }

    private fun schedulePush() {
        if (!syncReady) return
        val api = cloudApi ?: return
        pushJob?.cancel()
        pushJob = viewModelScope.launch {
            delay(PUSH_DEBOUNCE_MS)
            when (val result = api.push(_state.value.data)) {
                is LogbookCloudResult.Success -> _state.update {
                    it.copy(
                        sync = it.sync.copy(
                            phase = LogbookSyncPhase.SYNCED,
                            detail = "已同步 ${_state.value.data.liveCount} 条记录",
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                }
                is LogbookCloudResult.Failure -> {
                    syncReady = false
                    _state.update {
                        it.copy(
                            sync = it.sync.copy(
                                phase = LogbookSyncPhase.FAILED,
                                detail = "本机已保存，上传失败：${describe(result)}"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun describe(failure: LogbookCloudResult.Failure): String = when (failure.code) {
        LogbookSyncError.NOT_DEPLOYED -> "服务端未部署日志接口，当前仅保存在本机"
        LogbookSyncError.NETWORK -> "网络不可用，当前仅保存在本机"
        LogbookSyncError.AUTH -> "登录已失效，请重新登录"
        LogbookSyncError.SERVER -> failure.message.ifBlank { "服务器错误，当前仅保存在本机" }
        LogbookSyncError.BAD_RESPONSE -> "服务端返回格式异常，当前仅保存在本机"
        LogbookSyncError.TOO_LARGE -> failure.message.ifBlank { "日志体积过大，请改用 ADIF 备份" }
    }

    companion object {
        private const val PUSH_DEBOUNCE_MS = 800L
    }
}
