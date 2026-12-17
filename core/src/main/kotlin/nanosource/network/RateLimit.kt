package nanosource.network

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

/**
 * Spaces [permits] calls evenly over [periodMillis] milliseconds, defaulting to one second.
 * All URLs selected by [matches] share the limit. Each rule has its own clock.
 */
fun OkHttpClient.Builder.rateLimit(
    permits: Int,
    periodMillis: Long = 1000L,
    matches: (HttpUrl) -> Boolean = { true },
): OkHttpClient.Builder {
    require(permits > 0 && periodMillis > 0) { "限流次數和時間必須大於零" }
    val period = TimeUnit.MILLISECONDS.toNanos(periodMillis)
    return addInterceptor(RateLimit((period - 1) / permits + 1, matches))
}

/** Coordinates the next available slot for all calls matching a single rule. */
private class RateLimit(
    private val interval: Long,
    private val matches: (HttpUrl) -> Boolean,
) : Interceptor {
    private var next = System.nanoTime()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (matches(request.url)) awaitSlot(chain)
        return chain.proceed(request)
    }

    /** Waits outside the lock and checks for cancellation before claiming a slot. */
    private fun awaitSlot(chain: Interceptor.Chain) {
        while (true) {
            if (chain.call().isCanceled()) throw IOException("Canceled")
            val remaining = synchronized(this) {
                val now = System.nanoTime()
                if (next - now <= 0L) {
                    next = now + interval
                    return
                }
                next - now
            }
            try {
                TimeUnit.NANOSECONDS.sleep(minOf(remaining, TimeUnit.MILLISECONDS.toNanos(100)))
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Interrupted while waiting for request slot").apply { initCause(e) }
            }
        }
    }
}
