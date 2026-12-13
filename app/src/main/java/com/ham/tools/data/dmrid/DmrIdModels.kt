package com.ham.tools.data.dmrid

/**
 * RadioID.net 的 DMR 用户登记资料。
 *
 * 注意这是**登记资料**，不是电台的实时位置；字段可能缺失，界面统一用「—」展示。
 * [cachedAt] 为本地缓存写入时间（0 表示本次在线结果），用于标注缓存是否可能过期。
 */
data class DmrUser(
    val id: String,
    val callsign: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val country: String? = null,
    val state: String? = null,
    val city: String? = null,
    val remarks: String? = null,
    val source: String = "RadioID.net",
    val cachedAt: Long = 0L
) {
    val fullName: String
        get() = listOfNotNull(firstName, lastName)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { "—" }

    val region: String
        get() = listOfNotNull(city, state, country)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(" · ")
            .ifBlank { "—" }

    /** 缓存超过 7 天视为可能过期。传 [now] 便于单元测试。 */
    fun isStale(now: Long = System.currentTimeMillis()): Boolean =
        cachedAt > 0L && now - cachedAt > CACHE_TTL_MS

    companion object {
        const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}

/** 输入被识别为哪种查询。 */
enum class DmrQueryKind { ID, CALLSIGN }

/** 失败原因，界面据此给出不同提示，不把网络故障说成「查无此人」。 */
enum class DmrFailure {
    INVALID_INPUT,
    NETWORK,
    UPSTREAM,
    PARSE
}

/** 一次查询的结果：区分在线命中、本地缓存、明确未登记与失败。 */
sealed interface DmrLookup {
    data class Found(
        val user: DmrUser,
        val fromCache: Boolean,
        val source: String
    ) : DmrLookup

    data class NotFound(val query: String, val source: String) : DmrLookup

    data class Failed(val reason: DmrFailure, val detail: String) : DmrLookup
}
