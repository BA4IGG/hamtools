package com.ham.tools.data.logbook

import java.util.Locale

/**
 * CSV 导入导出（UTF-8 BOM，Excel 双击不乱码）。
 *
 * 表头用中文，同时接受英文别名；解析时按表头名找列，不依赖列顺序。
 * 引号、逗号、换行按 RFC 4180 处理，备注里写逗号或换行不会破坏文件。
 */
object CsvCodec {

    private val headers = listOf(
        "ID", "呼号", "日期(UTC)", "开始(UTC)", "结束(UTC)", "波段", "频率(MHz)",
        "模式", "RST发送", "RST接收", "我的呼号", "我的网格", "对方网格",
        "QTH", "姓名", "功率", "设备", "天线", "备注", "QSL发送", "QSL接收"
    )

    private val aliases: Map<String, List<String>> = mapOf(
        "id" to listOf("id", "uuid"),
        "call" to listOf("呼号", "call", "callsign"),
        "qsoDate" to listOf("日期(utc)", "日期", "date", "qsodate", "qso_date"),
        "timeOn" to listOf("开始(utc)", "开始", "timeon", "time_on", "time"),
        "timeOff" to listOf("结束(utc)", "结束", "timeoff", "time_off"),
        "band" to listOf("波段", "band"),
        "freqMhz" to listOf("频率(mhz)", "频率", "freq", "frequency"),
        "mode" to listOf("模式", "mode"),
        "rstSent" to listOf("rst发送", "rst_sent", "rstsent"),
        "rstRcvd" to listOf("rst接收", "rst_rcvd", "rstrcvd"),
        "myCall" to listOf("我的呼号", "my_call", "mycall"),
        "myGrid" to listOf("我的网格", "my_grid", "mygrid", "my_gridsquare"),
        "theirGrid" to listOf("对方网格", "grid", "gridsquare", "their_grid"),
        "qth" to listOf("qth"),
        "name" to listOf("姓名", "name"),
        "txPower" to listOf("功率", "power", "tx_pwr"),
        "rig" to listOf("设备", "rig", "radio"),
        "antenna" to listOf("天线", "antenna", "ant"),
        "comment" to listOf("备注", "comment", "notes"),
        "qslSent" to listOf("qsl发送", "qsl_sent", "qslsent"),
        "qslRcvd" to listOf("qsl接收", "qsl_rcvd", "qslrcvd", "qsl_received")
    )

    fun export(records: List<QsoRecord>): String {
        val builder = StringBuilder(records.size * 160 + 128)
        builder.append('\uFEFF')
        builder.append(headers.joinToString(",")).append("\r\n")
        records.filterNot { it.deleted }.forEach { record ->
            builder.append(
                listOf(
                    record.id, record.call, record.qsoDate, record.timeOn, record.timeOff,
                    record.band, record.freqMhz, record.mode, record.rstSent, record.rstRcvd,
                    record.myCall, record.myGrid, record.theirGrid, record.qth, record.name,
                    record.txPower, record.rig, record.antenna, record.comment,
                    record.qslSent.label, record.qslRcvd.label
                ).joinToString(",") { escape(it) }
            ).append("\r\n")
        }
        return builder.toString()
    }

    /** 解析 CSV；表头缺「呼号/日期/开始」时返回空列表，由界面提示格式不符。 */
    fun parse(text: String, now: Long = System.currentTimeMillis()): List<QsoRecord> {
        val rows = splitRows(text.removePrefix("\uFEFF"))
        if (rows.isEmpty()) return emptyList()

        val header = rows.first().map(::normalizeHeader)
        val index = HashMap<String, Int>()
        aliases.forEach { (field, names) ->
            val position = header.indexOfFirst { it in names.map(::normalizeHeader) }
            if (position >= 0) index[field] = position
        }
        if (!index.containsKey("call") || !index.containsKey("qsoDate") || !index.containsKey("timeOn")) {
            return emptyList()
        }

        val records = ArrayList<QsoRecord>()
        rows.drop(1).forEach { row ->
            fun cell(field: String): String =
                index[field]?.let { row.getOrNull(it)?.trim().orEmpty() }.orEmpty()

            val rawCall = cell("call")
            if (rawCall.isBlank()) return@forEach
            val call = LogbookValidation.normalizeCallsign(rawCall)
            val date = LogbookTime.adifToDate(cell("qsoDate"))
            val time = cell("timeOn").filter { it.isDigit() }.padEnd(4, '0').take(4)
            if (!LogbookTime.isValidDate(date) || !LogbookTime.isValidTime(time)) return@forEach

            val band = cell("band")
            val freq = cell("freqMhz").replace(',', '.')
            val mode = cell("mode").ifBlank { "SSB" }.uppercase(Locale.US)
            val id = cell("id").ifBlank {
                LogbookIds.stableId(call, date, time, band, mode)
            }

            records += QsoRecord(
                id = id,
                call = call,
                qsoDate = date,
                timeOn = time,
                timeOff = cell("timeOff").filter { it.isDigit() }.padEnd(4, '0').take(4)
                    .takeIf { cell("timeOff").isNotBlank() }.orEmpty(),
                band = band.ifBlank { Bands.fromFrequency(freq).orEmpty() },
                freqMhz = freq,
                mode = mode,
                rstSent = cell("rstSent").ifBlank { Modes.defaultRst(mode) },
                rstRcvd = cell("rstRcvd").ifBlank { Modes.defaultRst(mode) },
                myCall = LogbookValidation.normalizeCallsign(cell("myCall")),
                myGrid = cell("myGrid").uppercase(Locale.US),
                theirGrid = cell("theirGrid").uppercase(Locale.US),
                qth = cell("qth"),
                name = cell("name"),
                txPower = cell("txPower"),
                rig = cell("rig"),
                antenna = cell("antenna"),
                comment = cell("comment"),
                qslSent = QslFlag.entries.firstOrNull { it.label == cell("qslSent") } ?: QslFlag.NONE,
                qslRcvd = QslFlag.entries.firstOrNull { it.label == cell("qslRcvd") } ?: QslFlag.NONE,
                createdAt = now,
                updatedAt = now
            )
        }
        return records
    }

    /** 表头规范化：忽略大小写、空格、下划线与连字符，`Time On` / `time_on` 都能识别。 */
    private fun normalizeHeader(value: String): String =
        value.trim().lowercase(Locale.US).replace(Regex("[\\s_\\-]"), "")

    private fun escape(value: String): String {
        val needQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needQuote) return value
        return '"' + value.replace("\"", "\"\"") + '"'
    }

    /** RFC 4180 风格切分：支持引号包裹、双引号转义与字段内换行。 */
    private fun splitRows(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            when {
                quoted && ch == '"' -> {
                    if (index + 1 < text.length && text[index + 1] == '"') {
                        cell.append('"'); index++
                    } else {
                        quoted = false
                    }
                }
                quoted -> cell.append(ch)
                ch == '"' -> quoted = true
                ch == ',' -> { row.add(cell.toString()); cell.setLength(0) }
                ch == '\r' || ch == '\n' -> {
                    if (ch == '\r' && index + 1 < text.length && text[index + 1] == '\n') index++
                    row.add(cell.toString()); cell.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(ArrayList(row))
                    row.clear()
                }
                else -> cell.append(ch)
            }
            index++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            if (row.any { it.isNotBlank() }) rows.add(ArrayList(row))
        }
        return rows
    }
}
