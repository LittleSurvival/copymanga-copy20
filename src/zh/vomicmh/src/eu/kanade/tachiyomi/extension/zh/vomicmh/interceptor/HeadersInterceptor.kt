package eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor

import eu.kanade.tachiyomi.extension.zh.vomicmh.PluginMetaData
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.Response

class HeadersInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val newBuilder = chain.request().newBuilder()
        val headers = when (chain.request().url.host) {
            PluginMetaData.API_HOST -> Headers.headersOf(
                "host", PluginMetaData.API_HOST,
                "name", "pics",
                "platform", "android",
                "showsuccess", "false",
                "showtoast", "false",
                "version", "1.0.10",
            )
            PluginMetaData.IMAGE_HOST -> Headers.headersOf(
                "host",
                PluginMetaData.IMAGE_HOST,
                "user-agent",
                "Dart/3.7 (dart:io)",
            )
            else -> Headers.headersOf()
        }
        headers.forEach { (name, value) -> newBuilder.addHeader(name, value) }
        return chain.proceed(newBuilder.build())
    }
}
