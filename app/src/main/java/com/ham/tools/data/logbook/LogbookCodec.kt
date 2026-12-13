package com.ham.tools.data.logbook

import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlin.random.Random

/** 记录 id 的生成与确定性推导。 */
object LogbookIds {

    /** 新记录：时间戳 + 随机数，单机足够唯一，也便于按时间排序。 */
    fun newId(now: Long = System.currentTimeMillis()): String =
        "$now-${Random.nextInt(0, 0x10000).toString(16).padStart(4, '0')}"

    /**
     * 导入没有 id 的 ADIF / CSV 时使用确定性 id：
     * 同一份文件重复导入会得到同一个 id，配合 [LogbookMerge.upsert] 不会产生重复条目。
     */
    fun stableId(call: String, date: String, time: String, band: String, mode: String): String {
        val key = listOf(call, date, time, band, mode).joinToString("|")
            .uppercase()
        return UUID.nameUUIDFromBytes(key.toByteArray(StandardCharsets.UTF_8)).toString()
    }
}

/**
 * 本地日志文件的 JSON 编解码。
 *
 * 字段用完整英文名而不是短键：日志文件可能被用户备份、排查或手工修复，
 * 可读性比省几十 KB 更重要。解码对缺字段、类型错误一律宽容，
 * 单条记录损坏时跳过该条而不是让整本日志读不出来。
 */
object LogbookCodec {

    const val VERSION = 1

    fun encode(data: LogbookData): JSONObject {
        val array = JSONArray()
        data.records.forEach { array.put(encodeRecord(it)) }
        return JSONObject()
            .put("version", VERSION)
            .put("records", array)
    }

    fun decode(json: JSONObject): LogbookData {
        val array = json.optJSONArray("records") ?: JSONArray()
        val records = ArrayList<QsoRecord>(array.length())
        for (index in 0 until array.length()) {
            decodeRecord(array.optJSONObject(index))?.let(records::add)
        }
        return LogbookData(records = records)
    }

    fun encodeRecord(record: QsoRecord): JSONObject = JSONObject()
        .put("id", record.id)
        .put("call", record.call)
        .put("qsoDate", record.qsoDate)
        .put("timeOn", record.timeOn)
        .put("timeOff", record.timeOff)
        .put("band", record.band)
        .put("freqMhz", record.freqMhz)
        .put("mode", record.mode)
        .put("rstSent", record.rstSent)
        .put("rstRcvd", record.rstRcvd)
        .put("myCall", record.myCall)
        .put("myGrid", record.myGrid)
        .put("theirGrid", record.theirGrid)
        .put("qth", record.qth)
        .put("name", record.name)
        .put("txPower", record.txPower)
        .put("rig", record.rig)
        .put("antenna", record.antenna)
        .put("comment", record.comment)
        .put("qslSent", record.qslSent.key)
        .put("qslRcvd", record.qslRcvd.key)
        .put("qslExchangeId", record.qslExchangeId ?: JSONObject.NULL)
        .put("createdAt", record.createdAt)
        .put("updatedAt", record.updatedAt)
        .put("deleted", record.deleted)

    fun decodeRecord(json: JSONObject?): QsoRecord? {
        if (json == null) return null
        val call = json.optString("call").trim()
        val date = json.optString("qsoDate").trim()
        val time = json.optString("timeOn").trim()
        if (call.isBlank() || date.isBlank() || time.isBlank()) return null
        return QsoRecord(
            id = json.optString("id").ifBlank {
                LogbookIds.stableId(call, date, time, json.optString("band"), json.optString("mode"))
            },
            call = call,
            qsoDate = date,
            timeOn = time,
            timeOff = json.optString("timeOff"),
            band = json.optString("band"),
            freqMhz = json.optString("freqMhz"),
            mode = json.optString("mode", "SSB").ifBlank { "SSB" },
            rstSent = json.optString("rstSent", "59").ifBlank { "59" },
            rstRcvd = json.optString("rstRcvd", "59").ifBlank { "59" },
            myCall = json.optString("myCall"),
            myGrid = json.optString("myGrid"),
            theirGrid = json.optString("theirGrid"),
            qth = json.optString("qth"),
            name = json.optString("name"),
            txPower = json.optString("txPower"),
            rig = json.optString("rig"),
            antenna = json.optString("antenna"),
            comment = json.optString("comment"),
            qslSent = QslFlag.from(json.optString("qslSent")),
            qslRcvd = QslFlag.from(json.optString("qslRcvd")),
            qslExchangeId = if (json.isNull("qslExchangeId")) null else json.optLong("qslExchangeId"),
            createdAt = json.optLong("createdAt"),
            updatedAt = json.optLong("updatedAt"),
            deleted = json.optBoolean("deleted")
        )
    }
}
