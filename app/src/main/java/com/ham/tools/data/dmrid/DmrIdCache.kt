package com.ham.tools.data.dmrid

import org.json.JSONArray
import org.json.JSONObject

/**
 * 近期查询结果的本地缓存逻辑（纯 JVM，不含文件 IO）。
 *
 * RadioID.net 的数据使用政策允许「按需查询 + 缓存呼号/ID 映射」，
 * 但禁止批量镜像或再发布为公共数据库。这里只保留最近 [MAX_ENTRIES] 条用户主动查过的记录，
 * 既让离线时仍能看到自己查过的资料，也不会变成一份可再分发的全量名录。
 */
object DmrIdCache {

    const val MAX_ENTRIES = 50

    fun parse(json: String?): List<DmrUser> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(json)
            val array = root.optJSONArray("entries") ?: return emptyList()
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                DmrUser(
                    id = item.optString("id", ""),
                    callsign = item.optString("callsign", ""),
                    firstName = item.optString("firstName", "").ifBlank { null },
                    lastName = item.optString("lastName", "").ifBlank { null },
                    country = item.optString("country", "").ifBlank { null },
                    state = item.optString("state", "").ifBlank { null },
                    city = item.optString("city", "").ifBlank { null },
                    remarks = item.optString("remarks", "").ifBlank { null },
                    source = item.optString("source", "RadioID.net").ifBlank { "RadioID.net" },
                    cachedAt = item.optLong("cachedAt", 0L)
                ).takeIf { it.id.isNotBlank() || it.callsign.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    fun serialize(entries: List<DmrUser>): String {
        val array = JSONArray()
        entries.take(MAX_ENTRIES).forEach { user ->
            val item = JSONObject()
            item.put("id", user.id)
            item.put("callsign", user.callsign)
            item.put("firstName", user.firstName.orEmpty())
            item.put("lastName", user.lastName.orEmpty())
            item.put("country", user.country.orEmpty())
            item.put("state", user.state.orEmpty())
            item.put("city", user.city.orEmpty())
            item.put("remarks", user.remarks.orEmpty())
            item.put("source", user.source)
            item.put("cachedAt", user.cachedAt)
            array.put(item)
        }
        return JSONObject().put("entries", array).toString()
    }

    /** 新结果置顶，按 ID 或呼号去重，超出上限丢弃最旧的。 */
    fun upsert(entries: List<DmrUser>, user: DmrUser, now: Long = System.currentTimeMillis()): List<DmrUser> {
        val stamped = user.copy(cachedAt = now)
        val rest = entries.filterNot { old ->
            old.id == stamped.id || old.callsign.equals(stamped.callsign, ignoreCase = true)
        }
        return (listOf(stamped) + rest).take(MAX_ENTRIES)
    }

    fun find(entries: List<DmrUser>, kind: DmrQueryKind, key: String): DmrUser? = when (kind) {
        DmrQueryKind.ID -> entries.firstOrNull { it.id == key }
        DmrQueryKind.CALLSIGN -> entries.firstOrNull { it.callsign.equals(key, ignoreCase = true) }
    }
}
