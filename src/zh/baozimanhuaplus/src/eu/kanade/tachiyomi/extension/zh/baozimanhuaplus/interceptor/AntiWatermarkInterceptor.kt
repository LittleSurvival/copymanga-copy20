package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.Preferences.antiWatermark
import eu.kanade.tachiyomi.lib.baoziantiwatermarktool.AntiBaoziWatermarkUtil
import eu.kanade.tachiyomi.lib.baoziantiwatermarktool.RemovalMode
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayOutputStream

class AntiWatermarkInterceptor(private val preferences: SharedPreferences) : Interceptor {
    private val tool by lazy { AntiBaoziWatermarkUtil() }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        if (!preferences.antiWatermark) return response
        val contentType = response.header("Content-Type") ?: return response
        if (!contentType.startsWith("image/", ignoreCase = true)) return response

        val originalResponseBody = response.body
        val originalMediaType = originalResponseBody.contentType()

        val sourceBytes = originalResponseBody.bytes()
        fun originalResponse(): Response = response.newBuilder()
            .body(sourceBytes.toResponseBody(originalMediaType))
            .build()

        val startTime = System.currentTimeMillis()
        val processedResponse = try {
            val originalBitmap = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size)
                ?: return originalResponse().also {
                    Log.d("AntiWatermark", "Failed to decode image")
                }

            val cleanedBitmap = tool.process(originalBitmap, RemovalMode.BANNER_ONLY)

            val outputStream = ByteArrayOutputStream()
            val format = if (originalBitmap.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            if (!cleanedBitmap.compress(format, 100, outputStream)) return originalResponse()
            val newBytes = outputStream.toByteArray()

            response.newBuilder().body(newBytes.toResponseBody(contentType.toMediaTypeOrNull())).build()
        } catch (e: Exception) {
            Log.i("AntiWatermark", "Error processing image: ${e.message}", e)
            originalResponse()
        }

        val elapsed = System.currentTimeMillis() - startTime
        return if (elapsed > 1500) {
            Log.d("AntiWatermark", "Processing image took $elapsed ms")
            originalResponse()
        } else {
            processedResponse
        }
    }
}
