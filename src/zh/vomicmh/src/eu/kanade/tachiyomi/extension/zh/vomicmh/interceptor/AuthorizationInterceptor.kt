package eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.vomicmh.PluginMetaData
import eu.kanade.tachiyomi.extension.zh.vomicmh.special.TokenProvider
import eu.kanade.tachiyomi.extension.zh.vomicmh.tokenInfo
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class AuthorizationInterceptor(private val preferences: SharedPreferences) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != PluginMetaData.API_HOST) return chain.proceed(request)

        val token = TokenProvider.TokenInfo.parseFromJson(preferences.tokenInfo)
        val authorized = if (token.status == TokenProvider.LoginStatus.LOGIN_SUCCESS) {
            request.newBuilder().addHeader("Authorization", "Bearer ${token.accessToken.trim()}").build()
        } else {
            request
        }
        val response = chain.proceed(authorized)
        if (response.code != 401) return response
        response.close()
        throw PlainTextException("請在插件設定中登入。")
    }

    internal class PlainTextException(msg: String) : IOException(msg) {
        override fun toString(): String = message ?: ""
        override fun getLocalizedMessage(): String = message ?: ""
    }
}
