package eu.kanade.tachiyomi.extension.zh.copymanga.interceptor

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
        return runCatching {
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
                else -> throw ex
            }
            throw PlainTextException(message)
        }
    }

    internal class PlainTextException(msg: String) : IOException(msg) {
        override fun toString(): String = message ?: ""
        override fun getLocalizedMessage(): String = message ?: ""
    }
}
