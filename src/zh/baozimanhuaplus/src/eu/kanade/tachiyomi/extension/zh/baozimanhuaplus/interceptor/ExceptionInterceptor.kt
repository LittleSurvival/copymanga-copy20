package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

class ExceptionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = runCatching {
            chain.proceed(chain.request())
        }.getOrElse { ex ->
            val message = when (ex) {
                is SSLHandshakeException, is SSLPeerUnverifiedException ->
                    "SSL 封鎖，切換 API 域名或 VPN (${ex.message})"
                is UnknownHostException -> "DNS 污染，請切換 DNS (${ex.message})"
                is ConnectException -> "代理/節點故障，請切換 VPN (${ex.message})"
                is SocketException ->
                    if (ex.message?.contains("reset", true) == true) {
                        "Reset，連線被阻擋 (${ex.message})"
                    } else {
                        "網路錯誤 (${ex.message})"
                    }
                is SocketTimeoutException -> "連線逾時，請切換節點 (${ex.message})"
                // Preserve Mihon's actionable Cloudflare/WebView failure messages.
                else -> throw ex
            }
            throw PlainTextException(message)
        }

        if (response.code == 404) {
            response.close()
            throw PlainTextException("HTTP 404：章節或圖片不存在，請在來源設定將 API 域名切換為 tw.webmota.com 後重試。")
        }
        if (response.code != 403) return response

        // The main site's gatekeeper returns JSON instead of a Cloudflare HTML challenge.
        // Peek a bounded body so unrelated responses remain available to the caller.
        val gatekeeper = runCatching {
            response.peekBody(4096).use { body ->
                val error = Json.parseToJsonElement(body.string()).jsonObject["error"]
                error?.jsonPrimitive?.content == "challenge_required"
            }
        }.getOrDefault(false)
        val message = when {
            response.header("cf-mitigated") == "challenge" ->
                "Cloudflare 驗證未通過，請在 WebView 完成驗證後重試，或在來源設定切換 API 域名（可嘗試 tw.webmota.com）。"
            gatekeeper ->
                "來源站要求瀏覽器驗證，目前無法直接取得內容。請在來源設定切換 API 域名（可嘗試 tw.webmota.com）。"
            else -> "HTTP 403：來源站拒絕存取，請在 WebView 確認網站狀態，或在來源設定切換 API 域名。"
        }
        response.close()
        throw PlainTextException(message)
    }

    internal class PlainTextException(msg: String) : IOException(msg) {
        override fun toString(): String = message ?: ""
        override fun getLocalizedMessage(): String = message ?: ""
    }
}
