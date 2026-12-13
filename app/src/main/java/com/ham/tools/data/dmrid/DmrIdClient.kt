package com.ham.tools.data.dmrid

import com.ham.tools.data.AppConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** 一次 HTTP 取回的结果，[label] 会原样显示在界面「数据来源」里。 */
sealed interface DmrFetch {
    data class Response(val body: String, val label: String) : DmrFetch
    data class Error(val reason: DmrFailure, val detail: String) : DmrFetch
}

/**
 * DMR ID 联网客户端：官方直连优先，失败再试自部署服务端代理。
 *
 * 保持纯 JVM（OkHttp + java.net，不引用 android.*），解析函数可单测。
 * 任何失败都返回结构化的 [DmrFetch.Error]，由上层如实展示，
 * 不会把缓存或空结果伪装成实时在线数据。
 */
class DmrIdClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun fetch(kind: DmrQueryKind, key: String): DmrFetch {
        val param = DmrIdParser.queryParam(kind)
        val encoded = URLEncoder.encode(key, "UTF-8")
        val official = get(
            AppConfig.DMRID_OFFICIAL_URL + "?$param=$encoded",
            "RadioID.net 官方 API（直连）"
        )
        if (official is DmrFetch.Response) return official

        val proxy = get(
            AppConfig.DMRID_LOOKUP_URL + "?$param=$encoded",
            "服务端代理 · RadioID.net"
        )
        if (proxy is DmrFetch.Response) return proxy

        val first = official as DmrFetch.Error
        val second = proxy as DmrFetch.Error
        // 上游明确回错（404/5xx）比单纯「网络不通」信息量更大，优先展示它
        return if (first.reason == DmrFailure.UPSTREAM) {
            first.copy(detail = "${first.detail}；服务端备用：${second.detail}")
        } else {
            second.copy(detail = "${second.detail}；官方直连：${first.detail}")
        }
    }

    private fun get(url: String, label: String): DmrFetch = try {
        val request = Request.Builder()
            .url(url)
            // RadioID.net 的使用政策要求自动化客户端提供明确的应用标识与联系方式
            .header(
                "User-Agent",
                "HAM-Tools/2.0 (+https://github.com/BA4IGG/hamtools; BA4IGG@users.noreply.github.com)"
            )
            .header("Accept", "application/json, */*;q=0.8")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            when {
                response.isSuccessful && body.isNotBlank() -> DmrFetch.Response(body, label)
                response.code == 404 -> DmrFetch.Error(
                    DmrFailure.UPSTREAM,
                    "$label 返回 404（接口未部署或上游无此记录）"
                )
                !response.isSuccessful -> DmrFetch.Error(
                    DmrFailure.UPSTREAM,
                    "$label 返回 HTTP ${response.code}"
                )
                else -> DmrFetch.Error(DmrFailure.PARSE, "$label 返回空响应")
            }
        }
    } catch (e: IOException) {
        DmrFetch.Error(DmrFailure.NETWORK, "$label 网络不可达或超时")
    } catch (e: Exception) {
        DmrFetch.Error(DmrFailure.PARSE, "$label 请求异常（${e.javaClass.simpleName}）")
    }
}
