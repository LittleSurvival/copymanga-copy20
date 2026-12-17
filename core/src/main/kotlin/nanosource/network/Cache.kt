package nanosource.network

import okhttp3.CacheControl
import okhttp3.Response
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Allows a cached response to be used for up to [seconds] after it expires. */
fun allowStale(seconds: Int): CacheControl = CacheControl.Builder().maxStale(seconds, TimeUnit.SECONDS).build()

/**
 * Reads Retry-After as seconds or an HTTP date.
 * Returns the remaining delay in seconds, or zero if the header is missing or invalid.
 */
internal fun Response.retryDelaySeconds(): Long {
    val value = header("Retry-After")?.trim() ?: return 0L
    value.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
    val position = ParsePosition(0)
    val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply { isLenient = false }
    val date = format.parse(value, position) ?: return 0L
    if (position.index != value.length) return 0L
    return ((date.time - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0L)
}
