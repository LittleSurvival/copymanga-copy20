package eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor

import okhttp3.Interceptor
import okhttp3.Response

class ExtraCookieInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val extraCookie = request.header("X-Extra-Cookie")
        if (extraCookie != null) {
            val existingCookie = request.header("Cookie")
            val finalCookie = if (existingCookie.isNullOrBlank()) {
                extraCookie
            } else {
                "$existingCookie; $extraCookie"
            }
            return chain.proceed(
                request.newBuilder()
                    .header("Cookie", finalCookie)
                    .removeHeader("X-Extra-Cookie")
                    .build(),
            )
        }
        return chain.proceed(request)
    }
}
