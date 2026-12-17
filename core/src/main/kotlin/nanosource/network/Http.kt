package nanosource.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** Selects the default Accept header and origin policy for [fromPage]. */
enum class Fetch(internal val accept: String) {
    /** An HTML page opened from another page. */
    DOCUMENT("text/html,application/xhtml+xml,*/*;q=0.8"),

    /** An API request that expects JSON or plain text. */
    XHR("application/json, text/plain, */*"),

    /** A cover or reader image. */
    IMAGE("image/avif,image/webp,image/*,*/*;q=0.8"),

    /** A resource that accepts any media type. */
    MEDIA("*/*"),
}

/**
 * Fills in missing headers for a [kind] of request made from the page at [from].
 * Cross-origin requests use only the referring origin. HTTPS to HTTP requests
 * receive no additional Referer or Origin header.
 */
fun Request.fromPage(from: String, kind: Fetch): Request {
    val page = from.toHttpUrl()
    val sameSite = url.scheme == page.scheme && url.host == page.host && url.port == page.port
    val secure = !page.isHttps || url.isHttps
    val origin = page.origin()
    return newBuilder().apply {
        if (header("Accept") == null) header("Accept", kind.accept)
        if (secure && header("Referer") == null) {
            val referrer = page.newBuilder().username("").password("").fragment(null).build()
            header("Referer", if (sameSite) referrer.toString() else "$origin/")
        }
        if (secure && kind == Fetch.XHR && header("Origin") == null && (!sameSite || method != "GET")) {
            header("Origin", origin)
        }
    }.build()
}

private fun HttpUrl.origin(): String =
    newBuilder().username("").password("").encodedPath("/").query(null).fragment(null).build().toString().removeSuffix("/")
