package com.ham.tools.data.dmrid

import com.ham.tools.data.AppConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import com.ham.tools.util.AppStrings
import com.ham.tools.R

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
            AppStrings.get(R.string.dmridclient_fb12c6a1)
        )
        if (official is DmrFetch.Response) return official

        val proxy = get(
            AppConfig.DMRID_LOOKUP_URL + "?$param=$encoded",
            AppStrings.get(R.string.dmridclient_1433bd51)
        )
        if (proxy is DmrFetch.Response) return proxy

        val first = official as DmrFetch.Error
        val second = proxy as DmrFetch.Error
        // 上游明确回错（404/5xx）比单纯「网络不通」信息量更大，优先展示它
        return if (first.reason == DmrFailure.UPSTREAM) {
            first.copy(detail = AppStrings.get(R.string.dmridclient_e9e58b65, first.detail, second.detail))
        } else {
            second.copy(detail = AppStrings.get(R.string.dmridclient_1dbfd967, second.detail, first.detail))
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
                    AppStrings.get(R.string.dmridclient_406a193d, label)
                )
                !response.isSuccessful -> DmrFetch.Error(
                    DmrFailure.UPSTREAM,
                    AppStrings.get(R.string.dmridclient_9411c48e, label, response.code)
                )
                else -> DmrFetch.Error(DmrFailure.PARSE, AppStrings.get(R.string.dmridclient_1ffe3e81, label))
            }
        }
    } catch (e: IOException) {
        DmrFetch.Error(DmrFailure.NETWORK, AppStrings.get(R.string.dmridclient_ed2a3600, label))
    } catch (e: Exception) {
        DmrFetch.Error(DmrFailure.PARSE, AppStrings.get(R.string.dmridclient_40a8d9ba, label, e.javaClass.simpleName))
    }
}
