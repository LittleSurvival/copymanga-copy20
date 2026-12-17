package nanosource

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Request
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlin.reflect.KType

/** Identifies a request by method, URL, headers, result type and optional [key]. */
internal data class DataKey(
    val method: String,
    val url: HttpUrl,
    val headers: Headers,
    val type: KType,
    val key: String?,
)

/** Builds a key without reading the request body. Non-GET requests require a nonblank [key]. */
internal fun Request.dataKey(type: KType, key: String?): DataKey {
    require(method == "GET" || !key.isNullOrBlank()) { "非 GET 資料需指定可區分請求內容的 key" }
    return DataKey(method, url, headers, type, key)
}

/** Shares decoded responses between details and chapters for the duration of one manga update. */
internal class UpdateCache(private val scope: CoroutineScope) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<UpdateCache>

    private val entries = mutableMapOf<DataKey, Deferred<*>>()

    /** Returns the same lazy [Deferred] for each [key], so [fetch] runs only once. */
    @Synchronized
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(key: DataKey, fetch: suspend () -> T): Deferred<T> =
        entries.getOrPut(key) { scope.async(start = CoroutineStart.LAZY) { fetch() } } as Deferred<T>
}

/** Awaits the shared result or runs [fetch] directly outside a combined update. */
@PublishedApi
internal suspend fun <T : Any> shareUpdate(request: Request, type: KType, key: String?, fetch: suspend () -> T): T =
    coroutineContext[UpdateCache]?.get(request.dataKey(type, key), fetch)?.await() ?: fetch()
