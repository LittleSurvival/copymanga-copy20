package eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.aesKey
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.imageHost
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.updateAesKey
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import nanosource.utils.aesCbcDecrypt
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class ImageCDNInterceptor(
    private val preferences: SharedPreferences,
    private val baseUrl: String,
) : Interceptor {
    @Volatile
    private var cachedAesKey = preferences.aesKey

    private val coverFailures = ConcurrentHashMap<String, Long>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET" || !request.url.isImage()) return chain.proceed(request)
        if (!request.url.isHttps) return fetchImage(chain, request)

        val isCover = "cover" in request.url.pathSegments
        val host = preferences.imageHost
        // Avoid queueing a whole grid of covers behind the same unreachable host.
        if (isCover) {
            val failedAt = coverFailures[host]
            if (failedAt != null && System.nanoTime() - failedAt < COVER_COOLDOWN_NANOS) {
                return fetchImage(chain, request)
            }
        }

        // Cover URLs may include an origin-only port. Keep it only on the fallback request.
        val cdnUrl = request.url.newBuilder()
            .host(host)
            .apply { if (isCover) port(HttpUrl.defaultPort(request.url.scheme)) }
            .build()
        if (cdnUrl == request.url) return fetchImage(chain, request)

        val cdnRequest = request.newBuilder()
            .url(cdnUrl)
            .removeHeader("Authorization")
            .removeHeader("Cookie")
            .build()
        val timeout = if (isCover) COVER_TIMEOUT_SECONDS else CDN_TIMEOUT_SECONDS
        val cdnChain = chain
            .withConnectTimeout(timeout, TimeUnit.SECONDS)
            .withReadTimeout(timeout, TimeUnit.SECONDS)
        val response = try {
            fetchImage(cdnChain, cdnRequest)
        } catch (e: IOException) {
            if (chain.call().isCanceled()) throw e
            if (isCover) coverFailures[host] = System.nanoTime()
            return fetchImage(chain, request)
        }

        if (!isCover || chain.call().isCanceled()) return response
        if (response.isSuccessful) {
            coverFailures.remove(host)
            return response
        }
        if (response.code in NO_RETRY || response.header("Retry-After") != null) return response
        response.close()
        return fetchImage(chain, request)
    }

    private fun fetchImage(chain: Interceptor.Chain, request: Request): Response {
        val response = chain.proceed(request)
        if (!response.isSuccessful) return response

        val body = response.body
        val sourceBytes = body.bytes()
        var imageBytes = if (sourceBytes.isImageBytes()) sourceBytes else sourceBytes.decryptImage(cachedAesKey)
        if (!imageBytes.isImageBytes()) {
            refreshAesKey(chain)?.let { imageBytes = sourceBytes.decryptImage(it) }
        }
        return response.newBuilder()
            .body(imageBytes.toResponseBody(imageBytes.imageMediaType() ?: body.contentType()))
            .build()
    }

    private fun HttpUrl.isImage(): Boolean {
        val extension = pathSegments.lastOrNull()?.substringAfterLast('.', "")?.lowercase()
        return extension in IMAGE_EXTENSIONS
    }

    private fun ByteArray.isImageBytes(): Boolean {
        if (size < 4) return false
        return (this[0] == 0xFF.toByte() && this[1] == 0xD8.toByte()) ||
            (this[0] == 0x89.toByte() && this[1] == 0x50.toByte()) ||
            (this[0] == 0x47.toByte() && this[1] == 0x49.toByte()) ||
            (this[0] == 0x52.toByte() && this[1] == 0x49.toByte())
    }

    private fun ByteArray.decryptImage(key: String): ByteArray {
        if (size <= IV_SIZE) return this
        return try {
            copyOfRange(IV_SIZE, size).aesCbcDecrypt(
                key = key.encodeToByteArray().copyOf(32),
                iv = copyOfRange(0, IV_SIZE),
            )
        } catch (_: Exception) {
            this
        }
    }

    private fun refreshAesKey(chain: Interceptor.Chain): String? {
        return try {
            synchronized(KEY_LOCK) {
                val request = Request.Builder()
                    .url(ApiRepo.baseScript(baseUrl))
                    .header("Accept", "*/*")
                    .header("Referer", "$baseUrl/")
                    .build()
                chain.proceed(request).use { response ->
                    AES_KEY_RE.find(response.body.string())
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.takeIf { it.isNotBlank() }
                        ?.also {
                            cachedAesKey = it
                            preferences.updateAesKey(it)
                        }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun ByteArray.imageMediaType(): MediaType? = when {
        size >= 2 && this[0] == 0xFF.toByte() && this[1] == 0xD8.toByte() -> "image/jpeg".toMediaType()
        size >= 2 && this[0] == 0x89.toByte() && this[1] == 0x50.toByte() -> "image/png".toMediaType()
        size >= 2 && this[0] == 0x47.toByte() && this[1] == 0x49.toByte() -> "image/gif".toMediaType()
        size >= 4 && this[0] == 0x52.toByte() && this[1] == 0x49.toByte() -> "image/webp".toMediaType()
        else -> null
    }

    private companion object {
        const val COVER_TIMEOUT_SECONDS = 3
        const val CDN_TIMEOUT_SECONDS = 8
        const val IV_SIZE = 16
        val COVER_COOLDOWN_NANOS = TimeUnit.SECONDS.toNanos(15)
        val NO_RETRY = setOf(401, 403, 429)
        val AES_KEY_RE = Regex("""AES_KEY\s*:\s*['"]([^'"]+)['"]""")
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp")
        val KEY_LOCK = Any()
    }
}
