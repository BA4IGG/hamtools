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
import com.ham.tools.util.AppStrings
import com.ham.tools.R

enum class LogbookSyncPhase { LOCAL_ONLY, SYNCING, SYNCED, FAILED }

data class LogbookSyncUi(
    val phase: LogbookSyncPhase = LogbookSyncPhase.LOCAL_ONLY,
    val signedIn: Boolean = false,
    val detail: String = "",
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
                    (bandFilter == AppStrings.get(R.string.logbookviewmodel_391e3cab) && record.band.isBlank())) &&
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
                    LogbookSyncUi(
                        phase = LogbookSyncPhase.LOCAL_ONLY,
                        signedIn = false,
                        detail = AppStrings.get(R.string.logbook_sync_local_only)
                    )
                } else {
                    LogbookSyncUi(
                        phase = LogbookSyncPhase.LOCAL_ONLY,
                        signedIn = true,
                        detail = AppStrings.get(R.string.logbook_sync_signing_in)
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
        _state.update { it.copy(message = AppStrings.get(R.string.logbookviewmodel_3fc459c0, normalized.call, normalized.qsoDate, normalized.timeOn)) }
        return true
    }

    fun delete(id: String) {
        persist(LogbookMerge.softDelete(_state.value.data, id))
        _state.update { it.copy(message = AppStrings.get(R.string.logbookviewmodel_31d50f2d)) }
    }

    fun restore(id: String) {
        persist(LogbookMerge.restore(_state.value.data, id))
        _state.update { it.copy(message = AppStrings.get(R.string.logbookviewmodel_151844d8)) }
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
                it.copy(message = if (adif) AppStrings.get(R.string.logbookviewmodel_b1016ad1) else AppStrings.get(R.string.logbookviewmodel_58a0bb2c))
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
            it.copy(message = AppStrings.get(R.string.logbookviewmodel_1558e909, added, updated, merged.liveCount))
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
                    message = if (localOk) AppStrings.get(R.string.logbookviewmodel_6eda8881) else AppStrings.get(R.string.logbookviewmodel_d0f5e67b)
                )
            }
            syncReady = false
            if (api != null) {
                when (val result = api.clear()) {
                    is LogbookCloudResult.Success -> Unit
                    is LogbookCloudResult.Failure -> _state.update {
                        it.copy(message = AppStrings.get(R.string.logbookviewmodel_302bd6bd, describe(result)))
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
                        detail = AppStrings.get(R.string.logbookviewmodel_8e4ec3b3)
                    )
                )
            }
            return
        }
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _state.update { it.copy(sync = it.sync.copy(phase = LogbookSyncPhase.SYNCING, detail = AppStrings.get(R.string.logbookviewmodel_8b788d77))) }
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
                                        detail = AppStrings.get(R.string.logbookviewmodel_c8d305cd, merged.liveCount),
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
                                        detail = AppStrings.get(R.string.logbookviewmodel_f08cd279, describe(pushed))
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
                _state.update { it.copy(message = AppStrings.get(R.string.logbookviewmodel_18d2a2c4)) }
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
                            detail = AppStrings.get(R.string.logbookviewmodel_c8d305cd, _state.value.data.liveCount),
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
                                detail = AppStrings.get(R.string.logbookviewmodel_ab4e2e04, describe(result))
                            )
                        )
                    }
                }
            }
        }
    }

    private fun describe(failure: LogbookCloudResult.Failure): String = when (failure.code) {
        LogbookSyncError.NOT_DEPLOYED -> AppStrings.get(R.string.logbookviewmodel_f3b20427)
        LogbookSyncError.NETWORK -> AppStrings.get(R.string.logbookviewmodel_07b7f128)
        LogbookSyncError.AUTH -> AppStrings.get(R.string.logbookviewmodel_a621def7)
        LogbookSyncError.SERVER -> failure.message.ifBlank { AppStrings.get(R.string.logbookviewmodel_c94d1945) }
        LogbookSyncError.BAD_RESPONSE -> AppStrings.get(R.string.logbookviewmodel_ccd2d930)
        LogbookSyncError.TOO_LARGE -> failure.message.ifBlank { AppStrings.get(R.string.logbookviewmodel_d67621dd) }
    }

    companion object {
        private const val PUSH_DEBOUNCE_MS = 800L
    }
}
