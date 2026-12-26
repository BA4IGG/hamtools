package com.ham.tools.data.dmrid

import org.json.JSONObject
import com.ham.tools.util.AppStrings
import com.ham.tools.R

/**
 * DMR ID 查询的纯 JVM 解析层。
 *
 * RadioID.net 官方接口形如：
 * `{"count":1,"page":1,"pages":1,"per_page":200,"results":[{"id":3101234,
 * "callsign":"W1AW","fname":"...","lname":"...","country":"...","state":"...",
 * "city":"...","remarks":"..."}]}`
 *
 * 这里只做「识别输入 + 解析响应」，不发起网络请求，因此可以用本地单测覆盖。
 * 字段缺失时用 null 交给上层显示「—」，绝不编造值；空 results 明确返回 NotFound。
 */
object DmrIdParser {

    private val DIGITS_ONLY = Regex("[\\s\\-]")
    private val ID_RE = Regex("^[1-9][0-9]{0,6}$")
    private val NON_CALL = Regex("[^A-Z0-9]")
    private val CALL_RE = Regex("^[A-Z0-9]{3,12}$")
    private val ALLOWED_INPUT = Regex("[A-Z0-9 /\\-]+")

    /**
     * 自动识别输入：纯数字按 ID，其余按呼号；去掉 SSID、斜杠后缀与常见分隔符。
     * 返回 null 表示输入不合法，由界面提示而不是发起一次注定失败的请求。
     */
    fun normalizeInput(raw: String): Pair<DmrQueryKind, String>? {
        val text = raw.trim().uppercase()
        // 只允许数字、字母、空格、斜杠与连字符；带 & = 引号等一律拒绝，避免解析歧义
        if (text.isEmpty() || !text.matches(ALLOWED_INPUT)) return null

        val digits = text.replace(DIGITS_ONLY, "")
        // 纯数字只按 ID 处理；位数不对就是非法输入，绝不能落到呼号分支
        if (digits.isEmpty() || digits.all { it.isDigit() }) {
            return if (digits.matches(ID_RE)) DmrQueryKind.ID to digits else null
        }

        val base = text.substringBefore("/").substringBefore("-").replace(NON_CALL, "")
        // 业余无线电呼号一定含字母，纯符号/纯数字不应被当成呼号
        if (base.matches(CALL_RE) && base.any { it.isLetter() }) {
            return DmrQueryKind.CALLSIGN to base
        }
        return null
    }

    /** 查询参数名，官方 API 与服务端备用接口共用。 */
    fun queryParam(kind: DmrQueryKind): String = when (kind) {
        DmrQueryKind.ID -> "id"
        DmrQueryKind.CALLSIGN -> "callsign"
    }

    /**
     * 解析 RadioID.net 响应。[source] 由调用方传入，如实区分「官方直连」与「服务端代理」。
     */
    fun parse(body: String?, query: String, source: String): DmrLookup {
        if (body.isNullOrBlank()) {
            return DmrLookup.Failed(DmrFailure.NETWORK, AppStrings.get(R.string.dmridparser_938fe959))
        }
        val root = runCatching { JSONObject(body) }.getOrElse {
            return DmrLookup.Failed(DmrFailure.PARSE, AppStrings.get(R.string.dmridparser_7661c257))
        }
        // 服务端代理可能用 200 + error 结构表达上游故障；不能误判成「未登记」
        val errorCode = root.optString("error", "").ifBlank { null }
        if (errorCode != null) {
            return DmrLookup.Failed(
                DmrFailure.UPSTREAM,
                root.optString("detail", "").ifBlank { errorCode }
            )
        }
        val results = root.optJSONArray("results")
        if (results == null || results.length() == 0) {
            return DmrLookup.NotFound(query, source)
        }
        val record = runCatching { results.getJSONObject(0) }.getOrElse {
            return DmrLookup.Failed(DmrFailure.PARSE, AppStrings.get(R.string.dmridparser_90b17566))
        }

        fun field(vararg keys: String): String? {
            for (key in keys) {
                val value = record.opt(key)?.toString()?.trim()
                if (!value.isNullOrEmpty() && value != "null" && value != "0") return value
            }
            return null
        }

        val callsign = field("callsign", "call")
            ?: return DmrLookup.Failed(DmrFailure.PARSE, AppStrings.get(R.string.dmridparser_259646ab))
        val user = DmrUser(
            id = field("id", "dmr_id", "radio_id") ?: query,
            callsign = callsign,
            firstName = field("fname", "first_name"),
            lastName = field("lname", "last_name"),
            country = field("country"),
            state = field("state"),
            city = field("city"),
            remarks = field("remarks"),
            source = source
        )
        return DmrLookup.Found(user, fromCache = false, source = source)
    }
}
