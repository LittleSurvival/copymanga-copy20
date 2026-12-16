package eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor

import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import okhttp3.Interceptor
import okhttp3.Response

class CacheInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        return if (ApiRepo.isDetail(response.request.url)) {
            response.newBuilder()
                .removeHeader("Pragma")
                .removeHeader("Cache-Control")
                .header("Cache-Control", "max-age=10")
                .build()
        } else {
            response
        }
    }
}
