package eu.kanade.tachiyomi.extension.zh.copymanga.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.copymanga.ApiDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.PlatFormOption
import eu.kanade.tachiyomi.extension.zh.copymanga.platFormOptionKey
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.Response

class HeadersInterceptor(private val preferences: SharedPreferences) : Interceptor {
    val insertHeader = Headers.headersOf(
        "sec-fetch-dest", "document",
        "sec-fetch-mode", "navigate",
        "sec-fetch-site", "same-origin",
        "sec-fetch-user", "?1",
        "upgrade-insecure-requests", "1",
    )
    val removeHeader = listOf("Cache-Control")

    override fun intercept(chain: Interceptor.Chain): Response {
        val newBuilder = chain.request().newBuilder()
        ApiDomainOption.getOptionByHttp(chain.request().url.toString()).headers.forEach { (name, value) ->
            newBuilder.addHeader(name, value)
        }
        val platform = PlatFormOption.key2value(preferences.platFormOptionKey)
        if (platform.isNotEmpty()) {
            newBuilder.addHeader("platform", platform)
        }
        insertHeader.forEach { (name, value) ->
            newBuilder.addHeader(name, value)
        }
        removeHeader.forEach { name ->
            newBuilder.removeHeader(name)
        }
        return chain.proceed(newBuilder.build())
    }
}
