package nanosource

import nanosource.network.retryDelaySeconds
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.reflect.KType

/** Keeps up to 32 filter snapshots per source. Each [DataKey] refreshes independently. */
@PublishedApi
internal class FilterCache {
    private class Entry<T : Any> {
        var value: T? = null
        var call: Call? = null
        var refreshAt: Long = System.nanoTime()
    }

    private val readingSnapshot = ThreadLocal<Boolean>()
    private val entries = LinkedHashMap<DataKey, Entry<*>>(8, 0.75f, true)
    private var site: String? = null

    /** Builds default filters from cached values without starting requests during a global search. */
    fun <T> snapshot(build: () -> T): T {
        readingSnapshot.set(true)
        return try {
            build()
        } finally {
            readingSnapshot.remove()
        }
    }

    /**
     * Returns the last value or null and refreshes missing or stale data in the background.
     * Values last six hours. Failures keep the previous value for at least 30 seconds
     * before retrying on demand. Changing [baseUrl] clears all entries.
     */
    @Synchronized
    @Suppress("UNCHECKED_CAST")
    @PublishedApi
    internal fun <T : Any> read(
        baseUrl: String,
        client: OkHttpClient,
        request: Request,
        type: KType,
        key: String?,
        parse: (Response) -> T?,
    ): T? {
        if (site != baseUrl) {
            entries.values.forEach { it.call?.cancel() }
            entries.clear()
            site = baseUrl
        }

        val id = request.dataKey(type, key)
        val existing = entries[id] as Entry<T>?
        if (readingSnapshot.get() == true) return existing?.value
        val entry = existing ?: Entry<T>().also {
            // A changing API host or request header must not grow a cache for the app's lifetime.
            if (entries.size == 32) entries.remove(entries.keys.first())?.call?.cancel()
            entries[id] = it
        }
        if (entry.call != null || System.nanoTime() - entry.refreshAt < 0) return entry.value

        val task = client.newCall(request)
        entry.call = task
        val callback = object : Callback {
            override fun onFailure(call: Call, e: IOException) = finish(null)

            override fun onResponse(call: Call, response: Response) {
                val retryAfter = response.retryDelaySeconds()
                val value = try {
                    response.use { if (it.isSuccessful) parse(it) else null }
                } catch (_: Exception) {
                    // Malformed optional data must not discard a working menu or escape OkHttp's callback.
                    null
                }
                finish(value, retryAfter)
            }

            private fun finish(value: T?, retryAfter: Long = 0) = synchronized(this@FilterCache) {
                if (entries[id] !== entry || entry.call !== task) return@synchronized
                entry.call = null
                if (value != null) entry.value = value
                val delay = if (value != null) TimeUnit.HOURS.toSeconds(6) else maxOf(30, retryAfter)
                entry.refreshAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(delay)
            }
        }
        task.enqueue(callback)
        return entry.value
    }
}
