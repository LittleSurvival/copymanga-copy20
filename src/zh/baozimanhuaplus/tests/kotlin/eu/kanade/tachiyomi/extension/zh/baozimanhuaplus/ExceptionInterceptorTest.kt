package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.AppBypassInterceptor
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.ExceptionInterceptor
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ExceptionInterceptorTest {
    @Test
    fun successfulBodyRemainsReadable() {
        client { response(it, 200, """{"items":[]}""") }.newCall(request).execute().use {
            assertEquals("""{"items":[]}""", it.body.string())
        }
    }

    @Test
    fun gatekeeperGetsDomainAdviceWithoutLeakingBody() {
        val error = assertThrows(IOException::class.java) {
            client { response(it, 403, """{"error":"challenge_required","ticket":"private-test-value"}""") }
                .newCall(request).execute()
        }
        assertTrue(error.message!!.contains("瀏覽器驗證"))
        assertTrue(error.message!!.contains("tw.webmota.com"))
        assertFalse(error.message!!.contains("private-test-value"))
    }

    @Test
    fun unresolvedCloudflareGetsWebViewAdvice() {
        val error = assertThrows(IOException::class.java) {
            client {
                response(it, 403, "<html>challenge</html>").newBuilder()
                    .header("cf-mitigated", "challenge").build()
            }.newCall(request).execute()
        }
        assertTrue(error.message!!.contains("Cloudflare"))
        assertTrue(error.message!!.contains("WebView"))
    }

    @Test
    fun plainForbiddenIsNotMisidentifiedAsCloudflare() {
        val error = assertThrows(IOException::class.java) {
            client { response(it, 403, "Forbidden") }.newCall(request).execute()
        }
        assertTrue(error.message!!.contains("HTTP 403"))
        assertFalse(error.message!!.contains("Cloudflare"))
    }

    @Test
    fun otherHttpErrorsRemainAvailable() {
        client { response(it, 429, "slow down") }.newCall(request).execute().use {
            assertEquals(429, it.code)
            assertEquals("slow down", it.body.string())
        }
    }

    @Test
    fun chapterAndImage404SuggestSwitchingApiDomain() {
        for (url in listOf("https://cn.webmota.com/comic/chapter/example/0_1.html", "https://s1.bzcdn.net/missing.jpg")) {
            val error = assertThrows(IOException::class.java) {
                client { response(it, 404, "private-test-value") }
                    .newCall(Request.Builder().url(url).build()).execute()
            }
            assertTrue(error.message!!.contains("HTTP 404"))
            assertTrue(error.message!!.contains("API 域名切換為 tw.webmota.com"))
            assertFalse(error.message!!.contains("private-test-value"))
        }
    }

    @Test
    fun latestChapter404AdviceSurvivesAppRetries() {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(ExceptionInterceptor())
            .addInterceptor(AppBypassInterceptor())
            .addInterceptor { chain ->
                calls++
                response(chain.request(), 404, "Not found")
            }
            .build()
        val chapterRequest = Request.Builder()
            .url("https://cn.webmota.com/comic/chapter/example/0_1.html/last_chapter")
            .build()
        val error = assertThrows(IOException::class.java) { client.newCall(chapterRequest).execute() }
        assertEquals(3, calls)
        assertTrue(error.message!!.contains("HTTP 404"))
        assertTrue(error.message!!.contains("tw.webmota.com"))
    }

    @Test
    fun mihonCanRecoverBeforeValidation() {
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor(ExceptionInterceptor())
            .addInterceptor { chain ->
                val first = chain.proceed(chain.request())
                if (first.header("cf-mitigated") == "challenge") {
                    first.close()
                    chain.proceed(chain.request())
                } else {
                    first
                }
            }
            .addInterceptor {
                calls++
                response(it.request(), if (calls == 1) 403 else 200, "body").newBuilder()
                    .apply { if (calls == 1) header("cf-mitigated", "challenge") }
                    .build()
            }
            .build()
        client.newCall(request).execute().use { assertEquals(200, it.code) }
        assertEquals(2, calls)
    }

    @Test
    fun mihonFailureMessageIsPreserved() {
        val failure = IOException("Open WebView to complete verification")
        val error = assertThrows(IOException::class.java) {
            client { throw failure }.newCall(request).execute()
        }
        assertSame(failure, error)
    }

    private val request = Request.Builder().url("https://www.webmota.com/api/bzmhq/amp_comic_list").build()

    private fun client(respond: (Request) -> Response): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(ExceptionInterceptor())
        .addInterceptor(Interceptor { respond(it.request()) })
        .build()

    private fun response(request: Request, code: Int, body: String): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("Test response")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()
}
