package com.ham.tools.ui.qsl

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ham.tools.data.logbook.LogbookMerge
import com.ham.tools.data.logbook.LogbookRepository
import com.ham.tools.data.logbook.QslFlag
import com.ham.tools.data.qsl.QslCard
import com.ham.tools.data.qsl.QslContact
import com.ham.tools.data.qsl.QslDirectoryUser
import com.ham.tools.data.qsl.QslErrorCode
import com.ham.tools.data.qsl.QslExchange
import com.ham.tools.data.qsl.QslExchangeDraft
import com.ham.tools.data.qsl.QslProfile
import com.ham.tools.data.qsl.QslRepository
import com.ham.tools.data.qsl.QslResult
import com.ham.tools.data.qsl.QslSummary
import com.ham.tools.data.remote.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.ham.tools.util.AppStrings
import com.ham.tools.R

data class QslUiState(
    val loading: Boolean = true,
    val demo: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val profile: QslProfile = QslProfile(),
    val cards: List<QslCard> = emptyList(),
    val exchanges: List<QslExchange> = emptyList(),
    val directory: List<QslDirectoryUser> = emptyList(),
    val summary: QslSummary = QslSummary()
)

/** 把服务端错误码翻成能直接展示的中文，优先用服务端给的具体说明。 */
fun QslErrorCode.humanMessage(detail: String): String {
    if (detail.isNotBlank()) return detail
    return when (this) {
        QslErrorCode.NO_TOKEN, QslErrorCode.TOKEN_EXPIRED -> AppStrings.get(R.string.qslviewmodel_a272626a)
        QslErrorCode.NO_USER -> AppStrings.get(R.string.qslviewmodel_22df75b2)
        QslErrorCode.NETWORK -> AppStrings.get(R.string.qslviewmodel_77924772)
        QslErrorCode.BAD_RESPONSE -> AppStrings.get(R.string.qslviewmodel_b3800956)
        QslErrorCode.NOT_DEPLOYED -> AppStrings.get(R.string.qslviewmodel_ad3904ea)
        QslErrorCode.INVALID_FIELD -> AppStrings.get(R.string.qslviewmodel_6811d2e1)
        QslErrorCode.INVALID_ID -> AppStrings.get(R.string.qslviewmodel_43328e5a)
        QslErrorCode.INVALID_ACTION -> AppStrings.get(R.string.qslviewmodel_2dcf05a4)
        QslErrorCode.INVALID_EMAIL -> AppStrings.get(R.string.qslviewmodel_266c3708)
        QslErrorCode.INVALID_GRID -> AppStrings.get(R.string.qslviewmodel_36202aff)
        QslErrorCode.INVALID_CALLSIGN -> AppStrings.get(R.string.qslviewmodel_ef29d765)
        QslErrorCode.INVALID_MODE -> AppStrings.get(R.string.qslviewmodel_adebbf39)
        QslErrorCode.INVALID_IMAGE -> AppStrings.get(R.string.qslviewmodel_f35af1ba)
        QslErrorCode.IMAGE_TOO_LARGE -> AppStrings.get(R.string.qslviewmodel_b705ba50)
        QslErrorCode.SELF_EXCHANGE -> AppStrings.get(R.string.qslviewmodel_5329ae5e)
        QslErrorCode.DUPLICATE_EXCHANGE -> AppStrings.get(R.string.qslviewmodel_9b57facb)
        QslErrorCode.PEER_NOT_REGISTERED -> AppStrings.get(R.string.qslviewmodel_021275f2)
        QslErrorCode.PEER_NOT_AVAILABLE -> AppStrings.get(R.string.qslviewmodel_44e99ad0)
        QslErrorCode.UNREGISTERED_PEER -> AppStrings.get(R.string.qslviewmodel_7dfc1e5e)
        QslErrorCode.FORBIDDEN -> AppStrings.get(R.string.qslviewmodel_da55c55e)
        QslErrorCode.NOT_ACCEPTED -> AppStrings.get(R.string.qslviewmodel_eee27acf)
        QslErrorCode.INVALID_TRANSITION -> AppStrings.get(R.string.qslviewmodel_a81fee5b)
        QslErrorCode.NOT_FOUND, QslErrorCode.CARD_NOT_FOUND -> AppStrings.get(R.string.qslviewmodel_a98c6ab6)
        QslErrorCode.EXCHANGE_NOT_FOUND -> AppStrings.get(R.string.qslviewmodel_edd08c0d)
        QslErrorCode.SERVER_ERROR -> AppStrings.get(R.string.qslviewmodel_d187ea61)
    }
}

/**
 * QSL 板块的界面状态。用 ViewModel 而不是页面内 remember，
 * 是因为它在 HorizontalPager 里，切到别的顶层页时页面可能被回收，
 * 资料和交换列表不应该每次滑回来都重新加载一遍。
 */
class QslViewModel(application: Application) : AndroidViewModel(application) {

    var state by mutableStateOf(QslUiState())
        private set

    private var repository: QslRepository? = null
    private var boundToken: String = ""

    fun bind(session: UserSession) {
        if (repository != null && boundToken == session.token) return
        boundToken = session.token
        repository = QslRepository(session.token, session.profile.callsign)
        refresh()
    }

    fun refresh() {
        val repo = repository ?: return
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            val me = repo.getMe()
            if (me is QslResult.Failure) {
                state = state.copy(loading = false, error = me.code.humanMessage(me.message))
                return@launch
            }
            // sealed interface 在这里不会自动 smart cast 到 Success，显式取一次
            val mine = me as? QslResult.Success<Pair<QslProfile, List<QslCard>>>
                ?: return@launch
            val exchanges = repo.exchanges()
            val summary = repo.summary()
            val directory = repo.directory("")
            state = state.copy(
                loading = false,
                demo = mine.demo,
                profile = mine.value.first,
                cards = mine.value.second,
                exchanges = (exchanges as? QslResult.Success)?.value.orEmpty(),
                summary = (summary as? QslResult.Success)?.value ?: QslSummary(),
                directory = (directory as? QslResult.Success)?.value.orEmpty(),
                error = listOf(exchanges, summary)
                    .filterIsInstance<QslResult.Failure>()
                    .firstOrNull()
                    ?.let { it.code.humanMessage(it.message) }
            )
        }
    }

    private fun <T> onResult(
        result: QslResult<T>,
        message: String,
        onSuccess: (T) -> Unit = {}
    ) {
        when (result) {
            is QslResult.Success -> {
                onSuccess(result.value)
                state = state.copy(error = null, message = if (result.demo) AppStrings.get(R.string.qslviewmodel_08324e0a, message) else message)
                refresh()
            }
            is QslResult.Failure -> state = state.copy(error = result.code.humanMessage(result.message))
        }
    }

    fun saveProfile(profile: QslProfile) {
        val repo = repository ?: return
        viewModelScope.launch {
            state = state.copy(error = null)
            onResult(repo.saveProfile(profile), AppStrings.get(R.string.qslviewmodel_31ca1396)) {
                state = state.copy(profile = it)
            }
        }
    }

    fun deleteProfile() {
        val repo = repository ?: return
        viewModelScope.launch {
            onResult(repo.deleteMe(), AppStrings.get(R.string.qslviewmodel_cc31dccd))
        }
    }

    fun uploadCard(mode: com.ham.tools.data.qsl.QslMode, bytes: ByteArray, mime: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            onResult(repo.uploadCard(mode, bytes, mime), AppStrings.get(R.string.qslviewmodel_08d2694c))
        }
    }

    fun deleteCard(id: Long) {
        val repo = repository ?: return
        viewModelScope.launch {
            onResult(repo.deleteCard(id), AppStrings.get(R.string.qslviewmodel_315da0e6))
        }
    }

    fun createExchange(draft: QslExchangeDraft, onDone: (Boolean) -> Unit) {
        val repo = repository ?: return
        viewModelScope.launch {
            when (val result = repo.createExchange(draft)) {
                is QslResult.Success -> {
                    onDone(true)
                    state = state.copy(
                        error = null,
                        message = if (result.demo) AppStrings.get(R.string.qslviewmodel_bec32668) else AppStrings.get(R.string.qslviewmodel_fb2227cc)
                    )
                    // 真实创建成功才回写日志；演示模式的 id 是本地假数据，不写关联
                    if (!result.demo) linkLogbook(draft, result.value.id)
                    refresh()
                }
                is QslResult.Failure -> {
                    onDone(false)
                    state = state.copy(error = result.code.humanMessage(result.message))
                }
            }
        }
    }

    /**
     * 日志 → QSL 回写：优先按来源记录 id 定位；没有 id 时按「呼号 + UTC 日期」匹配最近一条。
     * 只改本机 logbook.json，不阻塞界面；下次打开日志页即可看到「QSL 已申请」与关联交换号。
     */
    private fun linkLogbook(draft: QslExchangeDraft, exchangeId: Long) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val repo = LogbookRepository(app)
                val data = repo.read()
                val target = draft.sourceRecordId
                    ?.let { id -> data.records.firstOrNull { it.id == id } }
                    ?: data.live
                        .filter {
                            it.call.equals(draft.peerCallsign, ignoreCase = true) &&
                                (draft.qsoDate.isBlank() || it.qsoDate == draft.qsoDate)
                        }
                        .maxByOrNull { it.qsoDate + it.timeOn }
                if (target != null) {
                    repo.save(
                        LogbookMerge.updateQsl(
                            data,
                            target.id,
                            qslSent = QslFlag.REQUESTED,
                            exchangeId = exchangeId
                        )
                    )
                }
            }
        }
    }

    fun actOnExchange(id: Long, action: String) {        val repo = repository ?: return
        viewModelScope.launch {
            onResult(repo.actOnExchange(id, action), AppStrings.get(R.string.qslviewmodel_ccd76124))
        }
    }

    suspend fun contact(id: Long): QslResult<QslContact> =
        repository?.contact(id) ?: QslResult.Failure(QslErrorCode.NO_TOKEN)

    suspend fun cardImage(id: Long): ByteArray? = repository?.cardImage(id)

    fun searchDirectory(query: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            when (val result = repo.directory(query)) {
                is QslResult.Success -> state = state.copy(directory = result.value)
                is QslResult.Failure -> state = state.copy(error = result.code.humanMessage(result.message))
            }
        }
    }

    fun clearMessage() {
        state = state.copy(message = null)
    }

    fun clearError() {
        state = state.copy(error = null)
    }
}
