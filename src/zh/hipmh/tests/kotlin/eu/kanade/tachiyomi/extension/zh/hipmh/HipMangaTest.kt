package eu.kanade.tachiyomi.extension.zh.hipmh

import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiResponse
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.CataloguePage
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.Chapter
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.ChapterContent
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.ChapterPage
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.SearchPage
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.decodeImages
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.parseDate
import eu.kanade.tachiyomi.extension.zh.hipmh.api.json
import eu.kanade.tachiyomi.extension.zh.hipmh.api.parseResult
import eu.kanade.tachiyomi.extension.zh.hipmh.language.translate
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HipMangaTest {
    private fun fixture(name: String): String = javaClass.getResourceAsStream("/hipmh/$name")!!.bufferedReader().use { it.readText() }
    private fun document(name: String) = Jsoup.parse(fixture("$name.html"), PluginMetaData.BASE_URL)
    private inline fun <reified T> data(name: String): T = json.decodeFromString<ApiResponse<T>>(fixture("$name.json")).data!!

    @Test fun popularityUsesRankingAndPagination() {
        val page = HtmlParser.listing(document("popular"))
        assertEquals(18, page.mangas.size)
        assertEquals("一人之下", page.mangas.first().title)
        assertTrue(page.hasNextPage)
        assertTrue(page.mangas.first().url.startsWith("/works/"))
        assertFalse(page.mangas.first().initialized)
        val terminal = document("popular-last")
        assertEquals(18, HtmlParser.listing(terminal).mangas.size)
        assertFalse(HtmlParser.listing(terminal).hasNextPage)
    }

    @Test fun homepageRecentFilterKeepsItsPublishedSelection() {
        val page = HtmlParser.listing(document("home"), recent = true)
        assertEquals(10, page.mangas.size)
        assertEquals("成了流氓大王子", page.mangas.first().title)
        assertFalse(page.hasNextPage)
        assertFalse(page.mangas.any { it.title == "转生者直播爬塔" })
    }

    @Test fun latestUsesAllUpdatedCataloguePages() {
        val url = ApiRepo.latest(2).toHttpUrl()
        assertEquals("/v1/mangas", url.encodedPath)
        assertEquals(setOf("sort", "page", "per_page"), url.queryParameterNames)
        assertEquals("updated", url.queryParameter("sort"))
        assertEquals("2", url.queryParameter("page"))
        val first = data<CataloguePage>("updates-1").toMangasPage()
        val second = data<CataloguePage>("updates-2").toMangasPage()
        assertEquals(18, first.mangas.size)
        assertEquals("这一世我来当家主", first.mangas.first().title)
        assertEquals("练级20年，出门就是满级反派", second.mangas.first().title)
        assertTrue(first.hasNextPage)
        assertTrue(second.hasNextPage)
        val last = data<CataloguePage>("updates-78").toMangasPage()
        assertEquals(8, last.mangas.size)
        assertFalse(last.hasNextPage)
        val empty = data<CataloguePage>("updates-79").toMangasPage()
        assertTrue(empty.mangas.isEmpty())
        assertFalse(empty.hasNextPage)
    }

    @Test fun homeRecommendationsDeduplicateBannerClones() {
        val page = HtmlParser.listing(document("home"), home = true)
        assertTrue(page.mangas.size > 6)
        assertEquals(page.mangas.size, page.mangas.map { it.url }.toSet().size)
        assertFalse(page.hasNextPage)
    }

    @Test fun listingRejectsErrorPageAndMissingIdentity() {
        assertThrows(IllegalArgumentException::class.java) { HtmlParser.listing(Jsoup.parse("<h1>Cloudflare</h1>")) }
        val broken = document("popular").apply { selectFirst(".manga-card-link")!!.attr("href", "") }
        assertThrows(IllegalArgumentException::class.java) { HtmlParser.listing(broken) }
    }

    @Test fun detailsKeepMetadataAndAliases() {
        val manga = HtmlParser.details(document("detail"))
        assertEquals("現實遊戲", manga.title)
        assertEquals("Joowoon Lee, 太成", manga.author)
        assertEquals(SManga.ONGOING, manga.status)
        assertTrue(manga.description!!.contains("Reality Quest"))
        assertTrue(manga.description!!.contains("遊戲代打玩家"))
        assertTrue(manga.genre!!.contains("奇幻冒險"))
        assertTrue(manga.initialized)
        assertEquals("bToyOTM4Ng", HtmlParser.mangaId(document("detail")))
        val unknown = document("detail").apply {
            select("a[href=/ongoing]").remove()
            body().append("""<nav><a href="/completed">完結推薦</a></nav>""")
        }
        assertEquals(SManga.UNKNOWN, HtmlParser.details(unknown).status)
        val completed = document("detail").apply {
            select("a[href=/ongoing]").forEach { it.attr("href", "/completed").attr("title", "完結").text("完結") }
        }
        assertEquals(SManga.COMPLETED, HtmlParser.details(completed).status)
    }

    @Test fun everyExploreCategoryHasAFilterAndThreeSorts() {
        val routes = browseOptions.map { it.second }
        document("explore").select("a[href]").forEach { assertTrue(it.attr("href"), it.attr("href") in routes) }
        assertEquals(mapOf("category" to "1"), HtmlParser.catalogueFilters(document("category")))
        for (sort in listOf("updated", "popular", "latest")) {
            val url = ApiRepo.catalogue(mapOf("category" to "1"), sort, 2).toHttpUrl()
            assertEquals(sort, url.queryParameter("sort"))
            assertEquals("2", url.queryParameter("page"))
        }
    }

    @Test fun searchAndCategoryUseDifferentWireIdentities() {
        val search = data<SearchPage>("search")
        val list = data<CataloguePage>("list")
        assertEquals("任務至上主義", search.data.first().toSManga().title)
        assertEquals("魔王大人，大豐收！", list.items.first().toSManga().title)
        assertTrue(search.data.first().toSManga().url.contains(search.data.first().id))
        val empty = data<SearchPage>("search-empty")
        assertTrue(empty.data.isEmpty())
        assertThrows(SerializationException::class.java) {
            json.decodeFromString<SearchPage>("""{"data":[{"title":"missing id"}],"page":1,"total_pages":1}""")
        }
    }

    @Test fun apiBusinessErrorsAreNotEmptyResults() {
        val response = Response.Builder().request(Request.Builder().url(PluginMetaData.API_URL).build())
            .protocol(Protocol.HTTP_1_1).code(200).message("OK").body("""{"code":500,"data":null}""".toResponseBody()).build()
        response.use { assertThrows(IOException::class.java) { it.parseResult<SearchPage>() } }
    }

    @Test fun searchEscapesChineseAndReservedCharacters() {
        val query = "現實 & q=another / +"
        val url = ApiRepo.search(query, 3).toHttpUrl()
        assertEquals(query, url.queryParameter("q"))
        assertEquals(1, url.queryParameterValues("q").size)
        assertEquals("3", url.queryParameter("page"))
    }

    @Test fun fullChapterListUsesApiPagesAndKeepsDisplayTitles() {
        val sample = data<ChapterPage>("chapters")
        assertEquals(5, sample.totalPages)
        val chapter = sample.items.first().toSChapter()
        assertEquals("第223話", chapter.name)
        assertEquals(-1f, chapter.chapter_number)
        val requested = mutableListOf<Int>()
        val all = collectChapters { page ->
            requested += page
            ChapterPage(listOf(Chapter("id$page", "第${3 - page}話")), page, 2, 2)
        }
        assertEquals(listOf(1, 2), requested)
        assertEquals(listOf("/chapter/id1", "/chapter/id2"), all.map { it.url })
        assertThrows(IllegalArgumentException::class.java) {
            collectChapters { page -> ChapterPage(listOf(Chapter("same", "同章")), page, 3, 3) }
        }
        assertThrows(IOException::class.java) {
            collectChapters { page -> if (page == 2) throw IOException("offline") else ChapterPage(listOf(Chapter("one", "一")), 1, 2, 2) }
        }
    }

    @Test fun datesHaveSafeFallbackAndUtcPrecision() {
        assertEquals(1791447810000L, parseDate("2026-10-08T08:23:30.78633Z"))
        assertEquals(0L, parseDate("2026-99-99T00:00:00Z"))
        assertEquals(0L, parseDate("not a date"))
        assertEquals(0L, parseDate(null))
    }

    @Test fun decoderMatchesEntireWebsitePageOrder() {
        val content = data<ChapterContent>("chapter")
        val expected = json.decodeFromString<List<String>>(fixture("reading-images.json"))
        assertEquals(93, content.images.size)
        assertEquals(92, expected.size)
        assertEquals(expected, content.readingImages())
        assertThrows(IllegalArgumentException::class.java) { decodeImages("not-encoded") }
        assertThrows(IllegalArgumentException::class.java) { content.copy(orderId = 999999).readingImages() }
    }

    @Test fun bothLinesAndSpecialLineProduceContiguousPages() {
        val content = data<ChapterContent>("chapter")
        for ((line, normal, special) in listOf(
            Triple(ReadingLine.FIRST, "hip-tx-1.s3imgs.top", "hip-tx-s1.s3imgs.top"),
            Triple(ReadingLine.SECOND, "hip-cf-1.s3imgs.top", "hip-cf-s1.s3imgs.top"),
        )) {
            val config = HtmlParser.readerConfig(document("reader"), line)
            assertEquals("YzozOTI5OQ-MjkzODY6MS4wMA", config.apiUrl.toHttpUrl().queryParameter("hid"))
            val pages = config.pages(content, "reader")
            assertEquals((0..91).toList(), pages.map { it.index })
            assertTrue(pages.all { it.imageUrl!!.toHttpUrl().host == normal })
            assertTrue(config.pages(content.copy(line = 9), "reader").all { it.imageUrl!!.toHttpUrl().host == special })
        }
    }

    @Test fun readerRejectsUnknownHostsAndInvalidImages() {
        val config = HtmlParser.readerConfig(document("reader"), ReadingLine.FIRST)
        assertThrows(IllegalArgumentException::class.java) { config.pages(ChapterContent(listOf("")), "reader") }
        assertThrows(IllegalArgumentException::class.java) { config.pages(ChapterContent(listOf("https://evil.example/image")), "reader") }
        assertThrows(IllegalArgumentException::class.java) { ApiRepo.content("https://evil.example", "id") }
        val array = json.decodeFromString<ChapterContent>("""{"images":["/a.webp","/a.webp","/b.webp"]}""")
        assertEquals(2, config.pages(array, "reader").size)
    }

    @Test fun settingsUseStableValuesAndSafeDefaults() {
        assertEquals(ReadingLine.FIRST, ReadingLine.from("invalid"))
        assertEquals(ReadingLine.SECOND, ReadingLine.from("line2"))
        assertEquals(ChineseVariant.SIMPLIFIED, ChineseVariant.from(null))
        assertEquals(ChineseVariant.TRADITIONAL, ChineseVariant.from("traditional"))
        assertNotEquals(ReadingLine.FIRST.value, ReadingLine.SECOND.value)
        assertEquals("現實遊戲", "现实游戏".translate(ChineseVariant.TRADITIONAL))
        assertEquals("第223话", "第223話".translate(ChineseVariant.SIMPLIFIED))
    }
}
