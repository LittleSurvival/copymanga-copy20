package nanosource.network

import okhttp3.Cookie
import okhttp3.OkHttpClient

/** Returns the first value matching [name] in a Cookie header, or null if absent. */
fun String.cookieValue(name: String): String? =
    splitToSequence(';').map { it.trim() }
        .firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')

/**
 * Adds [cookie] to matching network requests while it is valid.
 * Keeps existing cookies with the same name and leaves the reader's cookie jar unchanged.
 */
fun OkHttpClient.Builder.addCookie(cookie: Cookie): OkHttpClient.Builder = addNetworkInterceptor { chain ->
    val request = chain.request()
    val current = request.headers("Cookie").joinToString("; ")
    if (!cookie.matches(request.url) || cookie.expiresAt <= System.currentTimeMillis() || current.cookieValue(cookie.name) != null) {
        chain.proceed(request)
    } else {
        val value = "${cookie.name}=${cookie.value}"
        val cookies = if (current.isBlank()) value else "$current; $value"
        chain.proceed(request.newBuilder().header("Cookie", cookies).build())
    }
}
