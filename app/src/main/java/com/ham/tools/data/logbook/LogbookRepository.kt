package com.ham.tools.data.logbook

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * 通联日志的本地存储。
 *
 * 文件放在应用私有目录 `filesDir/logbook.json`，不申请存储权限、不上传原始文件。
 * 写入先落临时文件再替换，避免写一半被杀进程导致整本日志损坏；
 * 读取失败时返回空日志而不是崩溃，界面会提示「本机日志读取失败」。
 */
class LogbookRepository(private val context: Context) {

    private val file: File get() = File(context.filesDir, FILE_NAME)

    fun read(): LogbookData = synchronized(this) {
        if (!file.exists()) return LogbookData()
        runCatching {
            LogbookCodec.decode(JSONObject(file.readText(Charsets.UTF_8)))
        }.getOrDefault(LogbookData())
    }

    suspend fun readAsync(): LogbookData = withContext(Dispatchers.IO) { read() }

    fun save(data: LogbookData): Boolean = synchronized(this) {
        runCatching {
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(LogbookCodec.encode(data).toString(), Charsets.UTF_8)
            if (file.exists() && !file.delete()) {
                temp.delete()
                return@synchronized false
            }
            temp.renameTo(file)
        }.getOrDefault(false)
    }

    suspend fun saveAsync(data: LogbookData): Boolean = withContext(Dispatchers.IO) { save(data) }

    fun clear(): Boolean = synchronized(this) {
        runCatching { !file.exists() || file.delete() }.getOrDefault(false)
    }

    fun exists(): Boolean = file.exists()

    companion object {
        const val FILE_NAME = "logbook.json"
    }
}
