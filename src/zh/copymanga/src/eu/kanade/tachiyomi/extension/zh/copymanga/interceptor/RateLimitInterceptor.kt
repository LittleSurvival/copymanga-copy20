package eu.kanade.tachiyomi.extension.zh.copymanga.interceptor

import eu.kanade.tachiyomi.extension.zh.copymanga.ApiDomainOption
import okhttp3.Interceptor
import okhttp3.Response
import java.util.concurrent.atomic.AtomicLong

class RateLimitInterceptor : Interceptor {
    private val domains = ApiDomainOption.values().map { it.entry }.toSet()
    private val lock = Any()
    private val lastRequestTime = AtomicLong(0L)
    private val periodMillis = 100L

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host !in domains) return chain.proceed(request)

        synchronized(lock) {
            val now = System.currentTimeMillis()
            val elapsedMillis = now - lastRequestTime.get()
            val waitTime = periodMillis - elapsedMillis
            if (waitTime > 0) {
                try {
                    Thread.sleep(waitTime)
                } catch (_: InterruptedException) {}
            }
            lastRequestTime.set(System.currentTimeMillis())
        }
        return chain.proceed(request)
    }
}
