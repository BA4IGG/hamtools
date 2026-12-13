package com.ham.tools.data.logbook

/**
 * 日志合并与增删改的纯函数实现。
 *
 * 云同步冲突规则：同一条记录按 `updatedAt` 大者胜；时间相同保留本地，
 * 避免一次网络抖动把用户刚改的内容覆盖掉。删除用墓碑（deleted=true）同步，
 * 否则另一台设备会把已删记录重新推回来。
 */
object LogbookMerge {

    const val MAX_RECORDS = 20_000

    fun merge(
        local: LogbookData,
        remote: LogbookData,
        limit: Int = MAX_RECORDS
    ): LogbookData {
        val map = LinkedHashMap<String, QsoRecord>(local.records.size + remote.records.size)
        local.records.forEach { map[it.id] = it }
        remote.records.forEach { incoming ->
            val existing = map[incoming.id]
            if (existing == null || incoming.updatedAt > existing.updatedAt) {
                map[incoming.id] = incoming
            }
        }
        return LogbookData(records = sort(map.values).take(limit))
    }

    fun upsert(data: LogbookData, record: QsoRecord, limit: Int = MAX_RECORDS): LogbookData {
        val list = data.records.toMutableList()
        val index = list.indexOfFirst { it.id == record.id }
        if (index >= 0) list[index] = record else list.add(record)
        return LogbookData(records = sort(list).take(limit))
    }

    /** 批量导入：一次合并、一次排序，避免逐条 upsert 在几千条时退化成 O(n²)。 */
    fun upsertAll(
        data: LogbookData,
        incoming: List<QsoRecord>,
        limit: Int = MAX_RECORDS
    ): LogbookData {
        if (incoming.isEmpty()) return data
        val map = LinkedHashMap<String, QsoRecord>(data.records.size + incoming.size)
        data.records.forEach { map[it.id] = it }
        incoming.forEach { map[it.id] = it }
        return LogbookData(records = sort(map.values).take(limit))
    }

    fun softDelete(
        data: LogbookData,
        id: String,
        now: Long = System.currentTimeMillis()
    ): LogbookData = LogbookData(
        records = data.records.map {
            if (it.id == id) it.copy(deleted = true, updatedAt = now) else it
        }
    )

    fun restore(
        data: LogbookData,
        id: String,
        now: Long = System.currentTimeMillis()
    ): LogbookData = LogbookData(
        records = data.records.map {
            if (it.id == id) it.copy(deleted = false, updatedAt = now) else it
        }
    )

    /** 更新 QSL 状态；只改指定字段，保留其余内容。 */
    fun updateQsl(
        data: LogbookData,
        id: String,
        qslSent: QslFlag? = null,
        qslRcvd: QslFlag? = null,
        exchangeId: Long? = null,
        now: Long = System.currentTimeMillis()
    ): LogbookData = LogbookData(
        records = data.records.map { record ->
            if (record.id != id) record else record.copy(
                qslSent = qslSent ?: record.qslSent,
                qslRcvd = qslRcvd ?: record.qslRcvd,
                qslExchangeId = exchangeId ?: record.qslExchangeId,
                updatedAt = now
            )
        }
    )

    /** 按 UTC 日期与时间倒序，最近的 QSO 在最上面。 */
    fun sort(records: Collection<QsoRecord>): List<QsoRecord> =
        records.sortedWith(
            compareByDescending<QsoRecord> { it.qsoDate }.thenByDescending { it.timeOn }
        )
}

/** 概览统计。只统计未删除记录；所有分组结果按数量降序。 */
object LogbookStatsBuilder {

    fun build(data: LogbookData): LogbookStats {
        val live = data.live
        if (live.isEmpty()) return LogbookStats()

        val bands = live.groupingBy { it.band.ifBlank { "未填波段" } }.eachCount()
        val modes = live.groupingBy { it.mode.ifBlank { "未知" } }.eachCount()
        val years = live.groupingBy { LogbookTime.yearOf(it.qsoDate) }.eachCount()
        val prefixes = live.groupingBy { CallsignPrefix.of(it.call) }.eachCount()

        val confirmed = live.count {
            it.qslRcvd == QslFlag.CONFIRMED || it.qslSent == QslFlag.CONFIRMED
        }
        val pending = live.count {
            it.qslRcvd == QslFlag.REQUESTED ||
                it.qslSent == QslFlag.REQUESTED ||
                it.qslSent == QslFlag.SENT
        }
        val first = live.minOf { it.qsoDate }
        val last = live.maxOf { it.qsoDate }

        return LogbookStats(
            total = live.size,
            qslConfirmed = confirmed,
            qslPending = pending,
            dxccPrefixes = prefixes.size,
            byBand = countItems(bands),
            byMode = countItems(modes),
            byYear = countItems(years),
            topPrefixes = countItems(prefixes).take(8),
            firstDate = first,
            lastDate = last
        )
    }

    private fun countItems(map: Map<String, Int>): List<CountItem> =
        map.entries
            .map { CountItem(it.key, it.value) }
            .sortedWith(compareByDescending<CountItem> { it.count }.thenBy { it.key })
}
