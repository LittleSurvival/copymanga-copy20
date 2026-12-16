package eu.kanade.tachiyomi.extension.zh.manwayuplus

import eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor.ApiRedirectInterceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ApiRedirectInterceptorTest {
    @Test
    fun permanentRedirectPreservesCategoryPostAndPagination() {
        val original = categoryRequest()
        val requests = mutableListOf<Request>()
        client { request ->
            requests += request
            if (requests.size == 1) response(request, 301, "https://manwaxu.cc/api/cate") else response(request, 200)
        }.newCall(original).execute().use { result ->
            assertEquals(200, result.code)
            val redirected = requests.last()
            assertEquals("https://manwaxu.cc/api/cate", redirected.url.toString())
            assertEquals("POST", redirected.method)
            assertSame(original.body, redirected.body)
            assertEquals(2, redirected.tag(Int::class.javaObjectType))
            assertEquals("https://manwaxu.cc", redirected.header("Origin"))
            assertEquals("https://manwaxu.cc/cate?page=2", redirected.header("Referer"))
            assertEquals(original.header("X-Extra-Cookie"), redirected.header("X-Extra-Cookie"))
        }
        assertEquals(2, requests.size)
    }

    @Test
    fun anyHostnameContainingManwaIsAccepted() {
        for (host in listOf("manwa-new.example", "cdn.manwa.example", "prefixmanwasuffix.example")) {
            var calls = 0
            val original = categoryRequest()
            client { request ->
                calls++
                if (calls == 1) response(request, 301, "https://$host/api/cate") else response(request, 200)
            }.newCall(original).execute().use {
                assertEquals(200, it.code)
                assertEquals(host, it.request.url.host)
                assertEquals("POST", it.request.method)
                assertSame(original.body, it.request.body)
            }
            assertEquals(2, calls)
        }
    }

    @Test
    fun untrustedHostOrHttpDoesNotReceivePost() {
        for (location in listOf("https://untrusted.example/api/cate?site=manwa", "http://manwaxu.cc/api/cate")) {
            var calls = 0
            client { request ->
                calls++
                response(request, 301, location)
            }.newCall(categoryRequest()).execute().use { assertEquals(301, it.code) }
            assertEquals(1, calls)
        }
    }

    @Test
    fun relativeRedirectAndMissingLocationAreHandled() {
        var calls = 0
        client { request ->
            calls++
            if (calls == 1) response(request, 301, "/api/cate/next") else response(request, 301)
        }.newCall(categoryRequest()).execute().use {
            assertEquals(301, it.code)
            assertEquals("/api/cate/next", it.request.url.encodedPath)
        }
        assertEquals(2, calls)
    }

    @Test
    fun redirectLoopStopsAfterFiveFollowUps() {
        var calls = 0
        val client = client { request ->
            calls++
            response(request, 301, "https://manwaxu.cc/api/cate")
        }
        assertThrows(IOException::class.java) { client.newCall(categoryRequest()).execute().close() }
        assertEquals(6, calls)
    }

    private fun categoryRequest(): Request = Request.Builder()
        .url("https://manwari.cc/api/cate")
        .post("""{"page":{"page":2,"pageSize":36}}""".toRequestBody("application/json".toMediaType()))
        .header("Origin", "https://manwari.cc")
        .header("Referer", "https://manwari.cc/cate?page=2")
        .header("X-Extra-Cookie", "route_idx=0; typeId=1")
        .tag(Int::class.javaObjectType, 2)
        .build()

    private fun client(respond: (Request) -> Response): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .addInterceptor(ApiRedirectInterceptor())
        .addInterceptor { respond(it.request()) }
        .build()

    private fun response(request: Request, code: Int, location: String? = null): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("Test response")
        .body("{}".toResponseBody("application/json".toMediaType()))
        .apply { location?.let { header("Location", it) } }
        .build()
}
