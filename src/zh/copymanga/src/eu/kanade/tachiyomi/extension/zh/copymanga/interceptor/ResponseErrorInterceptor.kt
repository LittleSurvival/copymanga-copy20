package eu.kanade.tachiyomi.extension.zh.copymanga.interceptor

import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiResponse
import eu.kanade.tachiyomi.extension.zh.copymanga.api.json
import eu.kanade.tachiyomi.extension.zh.copymanga.api.peek
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonElement
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class ResponseErrorInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val message = response.peek()
        fun fail(reason: String): Nothing {
            response.close()
            throw PlainTextException(reason)
        }

        if (message.startsWith("error")) fail("参数错误，请尝试在插件设定页面切换平台参数")
        if (message.startsWith("<!DOCTYPE html>")) fail("错误跳转至拷贝404页面，请尝试重新整理，若长时间无法解决则请在Github上提交Issue")
        if (response.code == 210) {
            val decodeMessage = try {
                with(json.decodeFromString<ApiResponse<JsonElement>>(message).message) {
                    when {
                        contains("APP") -> "触发拷贝漫画防盗版机制，请尝试开启VPN/切换节点/更换域名 (现已支持热辣漫画)"
                        contains("合法的整数值") || contains("有效的整數值") -> "$this 请尝试在插件设定页面切换平台参数 (可先尝试切换1)"
                        else -> this
                    }
                }
            } catch (_: Exception) {
                "响应格式异常，请检查平台参数或切换 API 域名"
            }
            fail("HTTP 210：$decodeMessage")
        }
        if (response.code == 404) fail("HTTP 404 : 请尝试在插件设定页面切换 API 域名")
        if (response.code == 503) fail("HTTP 503 : 网站暂时不可用，请稍后重试或在 WebView 检查网站")
        return response
    }

    internal class PlainTextException(msg: String) : IOException(msg) {
        override fun toString(): String = message ?: ""
        override fun getLocalizedMessage(): String = message ?: ""
    }
}
