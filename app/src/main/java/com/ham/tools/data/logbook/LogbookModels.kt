package com.ham.tools.data.logbook

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * QSL 处理状态，映射 ADIF 的 QSL_SENT / QSL_RCVD。
 *
 * 只保留业余无线电日志里真正会用到的五档，避免把 ADIF 的全部枚举值
 * 原样搬到界面上造成选择困难；导入时其余值统一落到 [NONE]。
 */
enum class QslFlag(val key: String, val label: String) {
    NONE("none", "未处理"),
    REQUESTED("requested", "已申请"),
    SENT("sent", "已寄出"),
    CONFIRMED("confirmed", "已确认"),
    NOT_NEEDED("not_needed", "不需要");

    companion object {
        fun from(key: String?): QslFlag =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

/**
 * 一条通联记录（QSO）。
 *
 * 时间一律以 **UTC** 存储与展示：业余无线电日志的通行做法，
 * 也避免跨时区、跨夏令时把同一次通联记成两个日期。
 *
 * @param qsoDate UTC 日期，格式 `yyyy-MM-dd`
 * @param timeOn  UTC 开始时间，格式 `HHmm`
 * @param timeOff UTC 结束时间，格式 `HHmm`，可空
 * @param freqMhz 频率（MHz）以字符串保存，保留用户输入的精度，不做 Double 往返
 * @param deleted 软删除标记：云同步需要墓碑，否则另一台设备会把删掉的记录推回来
 */
data class QsoRecord(
    val id: String,
    val call: String,
    val qsoDate: String,
    val timeOn: String,
    val timeOff: String = "",
    val band: String = "",
    val freqMhz: String = "",
    val mode: String = "SSB",
    val rstSent: String = "59",
    val rstRcvd: String = "59",
    val myCall: String = "",
    val myGrid: String = "",
    val theirGrid: String = "",
    val qth: String = "",
    val name: String = "",
    val txPower: String = "",
    val rig: String = "",
    val antenna: String = "",
    val comment: String = "",
    val qslSent: QslFlag = QslFlag.NONE,
    val qslRcvd: QslFlag = QslFlag.NONE,
    val qslExchangeId: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deleted: Boolean = false
) {
    /** 列表副标题用：优先显示波段，没有波段时回退到频率。 */
    val bandLabel: String
        get() = when {
            band.isNotBlank() -> band
            freqMhz.isNotBlank() -> "$freqMhz MHz"
            else -> "未填波段"
        }

    /** 检索：呼号、QTH、姓名、网格、备注、波段、模式、日期都参与。 */
    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val needle = q.lowercase(Locale.US)
        return listOf(call, qth, name, theirGrid, myGrid, comment, band, mode, qsoDate, freqMhz)
            .any { it.lowercase(Locale.US).contains(needle) }
    }
}

/** 整本日志。records 含墓碑，展示与导出时必须过滤 deleted。 */
data class LogbookData(
    val version: Int = LogbookCodec.VERSION,
    val records: List<QsoRecord> = emptyList()
) {
    val live: List<QsoRecord> get() = records.filterNot { it.deleted }
    val liveCount: Int get() = live.size
}

/** 统计图表的一项。 */
data class CountItem(val key: String, val count: Int)

/**
 * 日志概览统计，纯计算，便于单测。
 *
 * @param dxccPrefixes 去重后的呼号前缀数量，只作粗略参考，**不是官方 DXCC 计数**
 */
data class LogbookStats(
    val total: Int = 0,
    val qslConfirmed: Int = 0,
    val qslPending: Int = 0,
    val dxccPrefixes: Int = 0,
    val byBand: List<CountItem> = emptyList(),
    val byMode: List<CountItem> = emptyList(),
    val byYear: List<CountItem> = emptyList(),
    val topPrefixes: List<CountItem> = emptyList(),
    val firstDate: String = "",
    val lastDate: String = ""
) {
    val confirmedRatio: Float
        get() = if (total == 0) 0f else qslConfirmed.toFloat() / total
}

/** UTC 时间的格式化与校验。用 SimpleDateFormat 而非 java.time，兼容 minSdk 24。 */
object LogbookTime {

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private const val TIME_PATTERN = "HHmm"

    fun utcDate(now: Long = System.currentTimeMillis()): String =
        formatter(DATE_PATTERN).format(Date(now))

    fun utcTime(now: Long = System.currentTimeMillis()): String =
        formatter(TIME_PATTERN).format(Date(now))

    fun utcStamp(now: Long = System.currentTimeMillis()): String =
        formatter("yyyy-MM-dd HH:mm 'UTC'").format(Date(now))

    fun utcClock(now: Long = System.currentTimeMillis()): String =
        formatter("HH:mm:ss").format(Date(now))

    fun utcOffsetLabel(now: Long = System.currentTimeMillis()): String {
        val minutes = TimeZone.getDefault().getOffset(now) / 60_000
        val sign = if (minutes >= 0) "+" else "-"
        val abs = kotlin.math.abs(minutes)
        return "UTC$sign${abs / 60}:${(abs % 60).toString().padStart(2, '0')}"
    }

    fun isValidDate(value: String): Boolean =
        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value) && runCatching {
            formatter(DATE_PATTERN).parse(value)
        }.getOrNull() != null

    fun isValidTime(value: String): Boolean {
        if (!Regex("^\\d{4}$").matches(value)) return false
        val hh = value.substring(0, 2).toIntOrNull() ?: return false
        val mm = value.substring(2, 4).toIntOrNull() ?: return false
        return hh in 0..23 && mm in 0..59
    }

    /** `2026-11-26` → `20261126`；无法识别时原样返回。 */
    fun dateToAdif(value: String): String = value.replace("-", "")

    /** `20261126` → `2026-11-26`；兼容带连字符的输入。 */
    fun adifToDate(value: String): String {
        val digits = value.filter { it.isDigit() }
        return if (digits.length >= 8) {
            "${digits.substring(0, 4)}-${digits.substring(4, 6)}-${digits.substring(6, 8)}"
        } else {
            value
        }
    }

    fun yearOf(date: String): String =
        date.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) } ?: "未知"

    private fun formatter(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
}

/** 常用波段与中国可用频率范围（MHz）。仅用于录入时的自动推导与快捷选择。 */
object Bands {

    val common: List<String> = listOf(
        "160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m", "12m", "10m",
        "6m", "2m", "70cm", "23cm", "13cm"
    )

    private val ranges: List<Pair<ClosedFloatingPointRange<Double>, String>> = listOf(
        1.8..2.0 to "160m",
        3.5..4.0 to "80m",
        5.3..5.4 to "60m",
        7.0..7.3 to "40m",
        10.1..10.15 to "30m",
        14.0..14.35 to "20m",
        18.068..18.168 to "17m",
        21.0..21.45 to "15m",
        24.89..24.99 to "12m",
        28.0..29.7 to "10m",
        50.0..54.0 to "6m",
        144.0..148.0 to "2m",
        430.0..440.0 to "70cm",
        1240.0..1300.0 to "23cm",
        2400.0..2450.0 to "13cm"
    )

    /** 由频率推导波段；落在业余频段之外返回 null，界面提示用户手填。 */
    fun fromFrequency(freqMhz: Double?): String? {
        if (freqMhz == null || freqMhz <= 0.0) return null
        return ranges.firstOrNull { freqMhz in it.first }?.second
    }

    fun fromFrequency(text: String): String? =
        text.trim().replace(',', '.').toDoubleOrNull()?.let(::fromFrequency)
}

/** 常用模式。列表只用于快捷 chips，输入框允许任意合法字符串。 */
object Modes {
    val common: List<String> = listOf(
        "SSB", "CW", "FM", "AM", "FT8", "FT4", "RTTY", "PSK31",
        "SSTV", "JS8", "WSPR", "DMR", "C4FM", "Packet"
    )

    fun defaultRst(mode: String): String =
        if (mode.uppercase(Locale.US) == "CW") "599" else "59"
}

/** 呼号与记录的轻量校验。规则刻意宽松，避免误伤特殊活动呼号。 */
object LogbookValidation {

    private val callsign = Regex("^[A-Z0-9]{1,3}[0-9][A-Z]{1,4}(/[A-Z0-9]{1,5})?$")

    fun normalizeCallsign(raw: String): String =
        raw.trim().uppercase(Locale.US).replace(" ", "")

    fun isValidCallsign(raw: String): Boolean {
        val value = normalizeCallsign(raw)
        if (value.length < 3 || value.length > 16) return false
        return callsign.matches(value)
    }

    /** 返回空串表示通过，否则是给用户看的中文错误。 */
    fun validate(record: QsoRecord): String = when {
        !isValidCallsign(record.call) -> "对方呼号格式不正确"
        !LogbookTime.isValidDate(record.qsoDate) -> "通联日期需为 UTC 日期"
        !LogbookTime.isValidTime(record.timeOn) -> "开始时间需为 HHmm（UTC）"
        record.timeOff.isNotBlank() && !LogbookTime.isValidTime(record.timeOff) -> "结束时间需为 HHmm（UTC）"
        record.band.isBlank() && record.freqMhz.isBlank() -> "波段与频率至少填一项"
        record.freqMhz.isNotBlank() && record.freqMhz.toDoubleOrNull() == null -> "频率需为数字（MHz）"
        else -> ""
    }
}

/** 呼号前缀（粗略）：去掉 SSID 与 / 后缀，取前 2-3 位，仅用于统计分布。 */
object CallsignPrefix {

    fun of(raw: String): String {
        val call = LogbookValidation.normalizeCallsign(raw)
        if (call.isBlank()) return "未知"
        val base = call.substringBefore('/')
        val digitIndex = base.indexOfFirst { it.isDigit() }
        return when {
            digitIndex < 0 -> base.take(3).ifBlank { "未知" }
            digitIndex <= 1 -> base.take(2)
            else -> base.take(digitIndex)
        }
    }
}
