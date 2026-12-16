package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.ImageCDNInterceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class ImageCDNInterceptorTest {
    private val image = "https://s1.bzcdn.net/scomic/example/0/1/1.jpg?quality=100"

    @Test
    fun fixedHostPreservesImagePathAndQuery() {
        assertEquals(
            "https://s1.baozicdn.com/scomic/example/0/1/1.jpg?quality=100",
            resolve(image) { "s1.baozicdn.com" },
        )
    }

    @Test
    fun originalHostSurvivesDefaultAndRemovedSelections() {
        for (selection in listOf("default", "as1-rsal-usla.baozicdn.com", "as2-rsal-usla.baozicdn.com")) {
            assertEquals(image, resolve(image) { selection })
        }
    }

    @Test
    fun randomModeReadsPreferencesOnlyOncePerImage() {
        var reads = 0
        val result = resolve(image) {
            reads++
            "random"
        }
        assertEquals(1, reads)
        assertTrue(result.endsWith("/scomic/example/0/1/1.jpg?quality=100"))
    }

    @Test
    fun randomPoolExcludesModesAndUnavailableHosts() {
        val candidates = ImageCDNDomainOption.values().filter { it.availableForRandom }
        assertFalse(candidates.isEmpty())
        assertTrue(candidates.all { it.entryKey.contains('.') && !it.entryKey.contains("nlams") })
        repeat(100) {
            assertTrue(ImageCDNDomainOption.RANDOM in candidates.map { it.entryKey })
        }
    }

    @Test
    fun nonImageRequestsDoNotReadOrApplyCdnPreference() {
        val url = "https://www.webmota.com/comic/example"
        assertEquals(url, resolve(url) { error("Not an image request") })
    }

    @Test
    fun chapterQualityOverridesCdnOnlyForReaderRequests() {
        val path = "/scomic/a%20b/1.jpg?q=1"
        val url = "https://s1.bzcdn.net/w640$path"
        assertEquals("https://static-tw.baozimh.com$path", resolve(url, ChapterQuality.ORIGINAL) { error("CDN") })
        assertEquals("https://as.baozimh.com/w640$path", resolve(url, ChapterQuality.WIDTH_640) { error("CDN") })
        assertEquals("https://as.baozimh.com/w640$path", resolve("https://s1.bzcdn.net$path", ChapterQuality.WIDTH_640) { error("CDN") })
        assertEquals(url, resolve(url, ChapterQuality.SITE) { "default" })
        val appImage = "https://s1.baozicdn.com$path"
        assertEquals("https://static-tw.baozimh.com$path", resolve(appImage, ChapterQuality.SITE) { "default" })
        assertEquals(appImage, resolve(appImage, ChapterQuality.SITE) { "s1.baozicdn.com" })
        val cover = "https://s1.bzcdn.net/cover/test.jpg"
        assertEquals(cover, resolve(cover) { "default" })
    }

    private fun resolve(url: String, quality: ChapterQuality? = null, selection: () -> String): String {
        val preferences = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, _ ->
            check(method.name == "getString")
            selection()
        } as SharedPreferences
        val client = OkHttpClient.Builder()
            .addInterceptor(ImageCDNInterceptor(preferences))
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("Test response")
                    .body("".toResponseBody())
                    .build()
            }
            .build()
        val request = Request.Builder().url(url).tag(ChapterQuality::class.java, quality).build()
        return client.newCall(request).execute().use { it.request.url.toString() }
    }
}
