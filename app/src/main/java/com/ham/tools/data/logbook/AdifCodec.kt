package com.ham.tools.data.logbook

import java.util.Locale

/**
 * ADIF 3.1.4 编解码（业余无线电日志通用交换格式）。
 *
 * 设计取舍：
 * - 只导出/识别常用字段，未知字段原样忽略，不因为多了 `APP_XXX` 就导入失败；
 * - 字段长度按 **字符数** 计算（ADIF 3.x 规范），纯 ASCII 时与字节数一致，
 *   因此和 N1MM、Log4OM 等主流软件互通；中文备注按字符计，主流实现也能读；
 * - 没有 `APP_HAMTOOLS_ID` 的记录用「呼号+日期+时间+波段+模式」推导确定性 id，
 *   同一份 ADIF 重复导入不会产生重复条目。
 */
object AdifCodec {

    private const val PROGRAM_ID = "HAM-Tools"

    /** 导出为完整的 ADIF 文本（含文件头）。 */
    fun export(records: List<QsoRecord>, programVersion: String = "2.0"): String {
        val builder = StringBuilder(records.size * 180 + 256)
        builder.append("HAM-Tools Logbook ADIF export\n")
        builder.field("ADIF_VER", "3.1.4")
        builder.field("PROGRAMID", PROGRAM_ID)
        builder.field("PROGRAMVERSION", programVersion)
        builder.field("CREATED_TIMESTAMP", LogbookTime.utcDate().replace("-", "") + " " +
            LogbookTime.utcTime() + "00")
        builder.append("<EOH>\n")

        records.filterNot { it.deleted }.forEach { record ->
            builder.field("CALL", record.call)
            builder.field("QSO_DATE", LogbookTime.dateToAdif(record.qsoDate))
            builder.field("TIME_ON", record.timeOn.padEnd(6, '0').take(6))
            if (record.timeOff.isNotBlank()) {
                builder.field("TIME_OFF", record.timeOff.padEnd(6, '0').take(6))
            }
            builder.field("BAND", record.band)
            builder.field("FREQ", record.freqMhz)
            builder.field("MODE", record.mode.uppercase(Locale.US))
            builder.field("RST_SENT", record.rstSent)
            builder.field("RST_RCVD", record.rstRcvd)
            builder.field("MY_CALL", record.myCall)
            builder.field("MY_GRIDSQUARE", record.myGrid)
            builder.field("GRIDSQUARE", record.theirGrid)
            builder.field("QTH", record.qth)
            builder.field("NAME", record.name)
            builder.field("TX_PWR", record.txPower)
            builder.field("RIG", record.rig)
            builder.field("ANT", record.antenna)
            builder.field("COMMENT", record.comment)
            builder.field("QSL_SENT", sentToAdif(record.qslSent))
            builder.field("QSL_RCVD", rcvdToAdif(record.qslRcvd))
            builder.field("APP_HAMTOOLS_ID", record.id)
            builder.append("<EOR>\n")
        }
        return builder.toString()
    }

    /** 解析 ADIF 文本；无法识别的记录跳过，不抛异常。 */
    fun parse(text: String, now: Long = System.currentTimeMillis()): List<QsoRecord> {
        val source = text.removePrefix("\uFEFF")
        val records = ArrayList<QsoRecord>()
        var fields = LinkedHashMap<String, String>()
        var index = 0

        while (index < source.length) {
            val open = source.indexOf('<', index)
            if (open < 0) break
            val close = source.indexOf('>', open)
            if (close < 0) break
            val header = source.substring(open + 1, close).trim()
            index = close + 1

            when {
                header.equals("EOR", ignoreCase = true) -> {
                    fields.toRecord(now)?.let(records::add)
                    fields = LinkedHashMap()
                }
                header.equals("EOH", ignoreCase = true) -> fields = LinkedHashMap()
                else -> {
                    val parts = header.split(':')
                    if (parts.size < 2) continue
                    val length = parts[1].toIntOrNull() ?: continue
                    val end = (index + length).coerceAtMost(source.length)
                    val value = source.substring(index, end)
                    index = end
                    fields[parts[0].uppercase(Locale.US)] = value
                }
            }
        }
        // 兼容缺少最后一个 <EOR> 的文件
        fields.toRecord(now)?.let(records::add)
        return records
    }

    private fun Map<String, String>.toRecord(now: Long): QsoRecord? {
        val rawCall = this["CALL"]?.trim().orEmpty()
        if (rawCall.isBlank()) return null
        val rawDate = this["QSO_DATE"]?.trim().orEmpty()
        val rawTime = this["TIME_ON"]?.trim().orEmpty()
        if (rawDate.isBlank() || rawTime.isBlank()) return null

        val call = LogbookValidation.normalizeCallsign(rawCall)
        val date = LogbookTime.adifToDate(rawDate)
        val time = rawTime.padEnd(4, '0').take(4)
        val band = this["BAND"]?.trim().orEmpty()
        val freq = this["FREQ"]?.trim().orEmpty()
        val mode = this["MODE"]?.trim().orEmpty().ifBlank { "SSB" }.uppercase(Locale.US)
        val id = this["APP_HAMTOOLS_ID"]?.trim().takeUnless { it.isNullOrBlank() }
            ?: LogbookIds.stableId(call, date, time, band, mode)
        val rawOff = this["TIME_OFF"]?.trim().orEmpty()
        val timeOff = if (rawOff.isBlank()) "" else rawOff.padEnd(4, '0').take(4)

        return QsoRecord(
            id = id,
            call = call,
            qsoDate = date,
            timeOn = time,
            timeOff = timeOff,
            band = band.ifBlank { Bands.fromFrequency(freq).orEmpty() },
            freqMhz = freq,
            mode = mode,
            rstSent = this["RST_SENT"]?.trim().orEmpty().ifBlank { Modes.defaultRst(mode) },
            rstRcvd = this["RST_RCVD"]?.trim().orEmpty().ifBlank { Modes.defaultRst(mode) },
            myCall = LogbookValidation.normalizeCallsign(this["MY_CALL"].orEmpty()),
            myGrid = this["MY_GRIDSQUARE"]?.trim().orEmpty().uppercase(Locale.US),
            theirGrid = this["GRIDSQUARE"]?.trim().orEmpty().uppercase(Locale.US),
            qth = this["QTH"]?.trim().orEmpty(),
            name = this["NAME"]?.trim().orEmpty(),
            txPower = this["TX_PWR"]?.trim().orEmpty(),
            rig = this["RIG"]?.trim().orEmpty(),
            antenna = this["ANT"]?.trim().orEmpty(),
            comment = this["COMMENT"]?.trim().orEmpty()
                .ifBlank { this["NOTES"]?.trim().orEmpty() },
            qslSent = sentFromAdif(this["QSL_SENT"]),
            qslRcvd = rcvdFromAdif(this["QSL_RCVD"]),
            createdAt = now,
            updatedAt = now
        )
    }

    private fun sentToAdif(flag: QslFlag): String = when (flag) {
        QslFlag.NONE -> "N"
        QslFlag.REQUESTED -> "R"
        QslFlag.SENT -> "Y"
        QslFlag.CONFIRMED -> "Y"
        QslFlag.NOT_NEEDED -> "I"
    }

    private fun rcvdToAdif(flag: QslFlag): String = when (flag) {
        QslFlag.NONE -> "N"
        QslFlag.REQUESTED -> "R"
        QslFlag.SENT -> "R"
        QslFlag.CONFIRMED -> "Y"
        QslFlag.NOT_NEEDED -> "I"
    }

    private fun sentFromAdif(value: String?): QslFlag = when (value?.trim()?.uppercase(Locale.US)) {
        "Y" -> QslFlag.SENT
        "R", "Q" -> QslFlag.REQUESTED
        "I" -> QslFlag.NOT_NEEDED
        else -> QslFlag.NONE
    }

    private fun rcvdFromAdif(value: String?): QslFlag = when (value?.trim()?.uppercase(Locale.US)) {
        "Y", "V" -> QslFlag.CONFIRMED
        "R", "Q" -> QslFlag.REQUESTED
        "I" -> QslFlag.NOT_NEEDED
        else -> QslFlag.NONE
    }

    private fun StringBuilder.field(name: String, value: String) {
        if (value.isBlank()) return
        append('<').append(name).append(':').append(value.length).append('>').append(value)
    }
}
