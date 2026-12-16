package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.PluginMetaData
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.ApiRepo
import okhttp3.Interceptor
import okhttp3.Response

class AppBypassInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!ApiRepo.isPageListLink(request.url)) {
            val siteRequest = request.newBuilder().header("referer", "${PluginMetaData.SITE_URL}/").build()
            return chain.proceed(siteRequest)
        }

        val hosts = PluginMetaData.readerHosts
        for ((index, host) in hosts.withIndex()) {
            val url = ApiRepo.reader(request.url, host)
            val response = chain.proceed(request.newBuilder().url(url).build())
            if (index == hosts.lastIndex || (response.code != 404 && response.code !in 500..599)) return response
            response.close()
        }
        error("未設定閱讀器域名")
    }
}
