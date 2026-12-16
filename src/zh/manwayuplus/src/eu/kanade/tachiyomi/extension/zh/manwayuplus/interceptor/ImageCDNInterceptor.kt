package eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.aesKey
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.imageHost
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.updateAesKey
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class ImageCDNInterceptor(
    private val preferences: SharedPreferences,
    private val baseUrl: String,
) : Interceptor {
    @Volatile
    private var cachedAesKey = preferences.aesKey

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.isImage()) return chain.proceed(request)

        // Website covers use the API's image URL, which can include an origin-only port.
        val isCover = "cover" in request.url.pathSegments
        val newUrl = request.url.newBuilder()
            .host(preferences.imageHost)
            .apply { if (isCover) port(HttpUrl.defaultPort(request.url.scheme)) }
            .build()
        val cdnRequest = request.newBuilder().url(newUrl).build()
        val preferredRequest = if (isCover) request else cdnRequest
        if (newUrl == request.url || !request.url.isHttps || request.method != "GET") {
            return fetchImage(chain, preferredRequest)
        }

        // Leave time for the fallback within the source client's call timeout.
        val preferredChain = chain
            .withConnectTimeout(CDN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .withReadTimeout(CDN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        return try {
            fetchImage(preferredChain, preferredRequest)
        } catch (e: IOException) {
            if (chain.call().isCanceled()) throw e
            fetchImage(chain, if (isCover) cdnRequest else request)
        }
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
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key.encodeToByteArray().copyOf(32), "AES"),
                IvParameterSpec(copyOfRange(0, IV_SIZE)),
            )
            cipher.doFinal(copyOfRange(IV_SIZE, size))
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
        const val CDN_TIMEOUT_SECONDS = 8
        const val IV_SIZE = 16
        val AES_KEY_RE = Regex("""AES_KEY\s*:\s*['"]([^'"]+)['"]""")
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp")
        val KEY_LOCK = Any()
    }
}
