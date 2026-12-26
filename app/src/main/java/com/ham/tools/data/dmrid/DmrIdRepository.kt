package com.ham.tools.data.dmrid

import android.content.Context
import java.io.File
import com.ham.tools.util.AppStrings
import com.ham.tools.R

/**
 * DMR ID 查询仓库：本地近期缓存 + 联网查询。
 *
 * 缓存只放在应用私有目录 `filesDir/dmrid_cache.json`，不申请存储权限、不上传、
 * 也不是可再分发的全量名录（RadioID.net 使用政策禁止镜像）。写入先落临时文件再替换。
 *
 * 查询顺序：未过期的本地缓存 → 官方直连 → 服务端代理；全部在线失败时若有旧缓存，
 * 退回缓存并明确标注「可能过期」，绝不把旧资料说成刚查到的在线结果。
 */
class DmrIdRepository(private val context: Context) {

    private val file: File get() = File(context.filesDir, FILE_NAME)
    private val client = DmrIdClient()

    @Volatile
    private var entries: List<DmrUser> = read()

    fun cached(): List<DmrUser> = synchronized(this) { entries.toList() }

    fun lookup(raw: String, force: Boolean = false): DmrLookup {
        val normalized = DmrIdParser.normalizeInput(raw)
            ?: return DmrLookup.Failed(
                DmrFailure.INVALID_INPUT,
                AppStrings.get(R.string.dmridrepository_5d614205)
            )
        val (kind, key) = normalized

        if (!force) {
            val hit = DmrIdCache.find(entries, kind, key)
            if (hit != null && !hit.isStale()) {
                return DmrLookup.Found(
                    user = hit,
                    fromCache = true,
                    source = AppStrings.get(R.string.dmridrepository_36bdc9d0, hit.source)
                )
            }
        }

        return when (val fetched = client.fetch(kind, key)) {
            is DmrFetch.Response -> {
                val parsed = DmrIdParser.parse(fetched.body, key, fetched.label)
                if (parsed is DmrLookup.Found) {
                    synchronized(this) {
                        entries = DmrIdCache.upsert(entries, parsed.user)
                        persistLocked()
                    }
                }
                parsed
            }
            is DmrFetch.Error -> {
                val hit = DmrIdCache.find(entries, kind, key)
                if (hit != null) {
                    DmrLookup.Found(
                        user = hit,
                        fromCache = true,
                        source = AppStrings.get(R.string.dmridrepository_dd517a7e, hit.source)
                    )
                } else {
                    DmrLookup.Failed(fetched.reason, fetched.detail)
                }
            }
        }
    }

    fun clear(): Boolean = synchronized(this) {
        entries = emptyList()
        runCatching { !file.exists() || file.delete() }.getOrDefault(false)
    }

    private fun read(): List<DmrUser> {
        if (!file.exists()) return emptyList()
        return runCatching { DmrIdCache.parse(file.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    /** 调用方必须持有 synchronized(this)。 */
    private fun persistLocked() {
        runCatching {
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(DmrIdCache.serialize(entries), Charsets.UTF_8)
            if (file.exists() && !file.delete()) {
                temp.delete()
                return
            }
            temp.renameTo(file)
        }
    }

    companion object {
        const val FILE_NAME = "dmrid_cache.json"
    }
}
