package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.ChapterQuality
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.ImageCDNDomainOption
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.Preferences.imageCDNHost
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

class ImageCDNInterceptor(private val preferences: SharedPreferences) : Interceptor {
    private val appImageHosts = setOf("s1.baozicdn.com", "s2.baozicdn.com")
    private val imageExtensions = listOf("jpg", "jpeg", "png", "gif", "webp")

    private fun isImage(url: HttpUrl): Boolean {
        val ext = url.pathSegments.lastOrNull()?.substringAfterLast('.', "")
        return ext != null && ext.lowercase() in imageExtensions
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (!isImage(request.url)) {
            return chain.proceed(request)
        }

        val builder = request.url.newBuilder()
        val path = request.url.encodedPath.removePrefix("/").removePrefix("w640/")
        when (request.tag(ChapterQuality::class.java)) {
            ChapterQuality.ORIGINAL -> builder.host(ImageCDNDomainOption.STATIC_TW_BAOZIMH.entryKey)
                .encodedPath("/$path")
            ChapterQuality.WIDTH_640 -> builder.host(ImageCDNDomainOption.AS_BAOZIMH.entryKey)
                .encodedPath("/w640/$path")
            else -> {
                val host = preferences.imageCDNHost ?: if (
                    request.tag(ChapterQuality::class.java) == ChapterQuality.SITE &&
                    request.url.host in appImageHosts
                ) {
                    // The app gallery CDN redirects some readers to an unreachable regional node.
                    ImageCDNDomainOption.STATIC_TW_BAOZIMH.entryKey
                } else {
                    return chain.proceed(request)
                }
                builder.host(host)
            }
        }
        val newUrl = builder.build()
        val newRequest = request.newBuilder().url(newUrl).build()
        return chain.proceed(newRequest)
    }
}
