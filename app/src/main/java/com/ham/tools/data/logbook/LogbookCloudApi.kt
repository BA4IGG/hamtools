package com.ham.tools.data.logbook

import com.ham.tools.data.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import com.ham.tools.util.AppStrings
import com.ham.tools.R

/** 云同步失败原因；界面必须照实区分「没部署」「没登录」「网络不通」「数据太大」。 */
enum class LogbookSyncError {
    NOT_DEPLOYED,
    NETWORK,
    AUTH,
    SERVER,
    BAD_RESPONSE,
    TOO_LARGE
}

sealed interface LogbookCloudResult<out T> {
    data class Success<T>(val value: T) : LogbookCloudResult<T>
    data class Failure(val code: LogbookSyncError, val message: String = "") :
        LogbookCloudResult<Nothing>
}

/**
 * 通联日志的账号云同步 HTTP 层（可选增强）。
 *
 * 未登录时完全不会被调用；服务端仍是旧版（404）时明确返回 NOT_DEPLOYED，
 * App 继续用本机日志并如实标注，绝不把本机数据伪装成已同步。
 * 单次上传限制 2 MB：超过时直接提示改用 ADIF 导出备份，不静默截断。
 */
class LogbookCloudApi(
    private val token: String,
    private val client: OkHttpClient = defaultClient(),
    private val baseUrl: String = AppConfig.SERVER_BASE_URL
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun ping(): LogbookCloudResult<Boolean> = execute(
        Request.Builder().url(url(PATH_PING)).get().build()
    ) { true }

    suspend fun fetch(): LogbookCloudResult<LogbookData> = execute(
        authed(PATH_RECORDS).get().build()
    ) { body ->
        val data = JSONObject(body).optJSONObject("data")
            ?: return@execute LogbookData()
        LogbookCodec.decode(data)
    }

    suspend fun push(data: LogbookData): LogbookCloudResult<Unit> {
        val payload = JSONObject().put("data", LogbookCodec.encode(data)).toString()
        val bytes = payload.length
        if (bytes > MAX_PAYLOAD_CHARS) {
            return LogbookCloudResult.Failure(
                LogbookSyncError.TOO_LARGE,
                AppStrings.get(R.string.logbookcloudapi_fd8c5ce7)
            )
        }
        return execute(
            authed(PATH_RECORDS)
                .put(payload.toRequestBody(jsonType))
                .build()
        ) { Unit }
    }

    suspend fun clear(): LogbookCloudResult<Unit> = execute(
        authed(PATH_RECORDS).delete().build()
    ) { Unit }

    private suspend fun <T> execute(
        request: Request,
        parse: (String) -> T
    ): LogbookCloudResult<T> = withContext(Dispatchers.IO) {
        val response = try {
            client.newCall(request).execute()
        } catch (_: IOException) {
            return@withContext LogbookCloudResult.Failure(
                LogbookSyncError.NETWORK,
                AppStrings.get(R.string.logbookcloudapi_8f2ab492)
            )
        }
        val body = response.use { it.body?.string().orEmpty() }
        if (response.code == 404) {
            return@withContext LogbookCloudResult.Failure(
                LogbookSyncError.NOT_DEPLOYED,
                AppStrings.get(R.string.logbookcloudapi_b7fa31b3)
            )
        }
        if (response.code == 401) {
            return@withContext LogbookCloudResult.Failure(
                LogbookSyncError.AUTH,
                AppStrings.get(R.string.logbookcloudapi_a272626a)
            )
        }
        if (response.code == 413) {
            return@withContext LogbookCloudResult.Failure(
                LogbookSyncError.TOO_LARGE,
                AppStrings.get(R.string.logbookcloudapi_fd48e442)
            )
        }
        if (!response.isSuccessful) {
            val message = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            }.getOrDefault("")
            return@withContext LogbookCloudResult.Failure(
                LogbookSyncError.SERVER,
                message.ifBlank { AppStrings.get(R.string.logbookcloudapi_3c323cba, response.code) }
            )
        }
        val value = try {
            parse(body)
        } catch (error: Exception) {
            return@withContext LogbookCloudResult.Failure(
                LogbookSyncError.BAD_RESPONSE,
                error.message.orEmpty()
            )
        }
        LogbookCloudResult.Success(value)
    }

    private fun authed(path: String): Request.Builder = Request.Builder()
        .url(url(path))
        .header("Authorization", "Bearer $token")

    private fun url(path: String): String =
        baseUrl.trim().trimEnd('/').ifBlank { AppConfig.SERVER_BASE_URL } + path

    companion object {
        private const val PATH_PING = "/api/logbook/ping"
        private const val PATH_RECORDS = "/api/logbook/records"

        /** 服务端 express.json 限制 2 MB，这里留一点余量给 JSON 包装。 */
        private const val MAX_PAYLOAD_CHARS = 2 * 1024 * 1024 - 4096

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }
}
