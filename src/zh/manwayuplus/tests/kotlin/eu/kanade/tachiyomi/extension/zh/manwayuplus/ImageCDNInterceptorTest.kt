package eu.kanade.tachiyomi.extension.zh.manwayuplus

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor.ImageCDNInterceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException

class ImageCDNInterceptorTest {
    @Test
    fun retriesOriginalImageAfterTransportFailure() {
        for (failure in listOf(IOException("connection closed"), SocketTimeoutException(), SSLException("TLS error"))) {
            val urls = mutableListOf<String>()
            client { request ->
                urls += request.url.toString()
                if (urls.size == 1) throw failure
                response(request)
            }.newCall(imageRequest).execute().use {
                assertArrayEquals(jpeg, it.body.bytes())
            }
            assertEquals(listOf(preferredUrl, originalUrl), urls)
        }
    }

    @Test
    fun coverUsesOriginalPortAndOnlyFallsBackToCdnOnTransportFailure() {
        val cover = "https://origin.example:5367/en_images/202611/cover/1.jpg?q=1"
        val cdn = "https://svip.mwtt.cc/en_images/202611/cover/1.jpg?q=1"
        for (fails in listOf(false, true)) {
            val urls = mutableListOf<String>()
            client { request ->
                urls += request.url.toString()
                if (fails && urls.size == 1) throw SocketTimeoutException()
                response(request)
            }.newCall(Request.Builder().url(cover).build()).execute().use {
                assertArrayEquals(jpeg, it.body.bytes())
            }
            assertEquals(if (fails) listOf(cover, cdn) else listOf(cover), urls)
        }
    }

    @Test
    fun leavesHttpErrorsOnTheSelectedCdn() {
        val urls = mutableListOf<String>()
        client { request ->
            urls += request.url.toString()
            response(request, 429)
        }.newCall(imageRequest).execute().use {
            assertEquals(429, it.code)
        }
        assertEquals(listOf(preferredUrl), urls)
    }

    @Test
    fun stopsAfterOriginalImageFails() {
        val urls = mutableListOf<String>()
        val client = client { request ->
            urls += request.url.toString()
            throw IOException("connection closed")
        }
        assertThrows(IOException::class.java) { client.newCall(imageRequest).execute().close() }
        assertEquals(listOf(preferredUrl, originalUrl), urls)
    }

    private fun client(respond: (Request) -> Response): OkHttpClient {
        val preferences = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            check(method.name == "getString")
            if (args[0] == "v1.key.image_host") "svip.mwtt.cc" else args[1]
        } as SharedPreferences
        return OkHttpClient.Builder()
            .addInterceptor(ImageCDNInterceptor(preferences, "https://manwari.cc"))
            .addInterceptor { respond(it.request()) }
            .build()
    }

    private fun response(request: Request, code: Int = 200): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("Test response")
        .body(jpeg.toResponseBody())
        .build()

    private companion object {
        const val originalUrl = "https://tu.mhttu.cc/en_images/chapter/0.jpg?test=1"
        const val preferredUrl = "https://svip.mwtt.cc/en_images/chapter/0.jpg?test=1"
        val imageRequest = Request.Builder().url(originalUrl).build()
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xd9.toByte())
    }
}
