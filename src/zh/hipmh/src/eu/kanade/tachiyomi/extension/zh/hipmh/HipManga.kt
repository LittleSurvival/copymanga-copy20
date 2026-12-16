package eu.kanade.tachiyomi.extension.zh.hipmh

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.CataloguePage
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.ChapterContent
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.ChapterPage
import eu.kanade.tachiyomi.extension.zh.hipmh.api.dto.SearchPage
import eu.kanade.tachiyomi.extension.zh.hipmh.api.parseResult
import eu.kanade.tachiyomi.extension.zh.hipmh.interceptor.HttpErrorInterceptor
import eu.kanade.tachiyomi.extension.zh.hipmh.language.translate
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import eu.kanade.tachiyomi.source.online.HttpSource
import keiyoushi.utils.firstInstanceOrNull
import keiyoushi.utils.getPreferences
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class HipManga : HttpSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.NAME
    override val lang: String = PluginMetaData.LANG
    override val baseUrl: String = PluginMetaData.BASE_URL
    override val supportsLatest: Boolean = true

    private val preferences = getPreferences()
    override val client: OkHttpClient = network.client.newBuilder()
        .callTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(HttpErrorInterceptor())
        .build()

    override fun headersBuilder(): Headers.Builder = super.headersBuilder()
        .set("User-Agent", PluginMetaData.USER_AGENT)
        .set("Referer", "$baseUrl/")

    private fun popularMangaRequest(page: Int): Request = GET(ApiRepo.popular(page), headers)

    private fun popularMangaParse(response: Response): MangasPage = localize(HtmlParser.listing(response.asJsoup()))

    override suspend fun getPopularManga(page: Int): MangasPage =
        client.newCall(popularMangaRequest(page)).awaitSuccess().use { popularMangaParse(it) }

    // Omitting category/genre/status returns the site's full updated catalogue.
    // The homepage carousel is a separate, cached ten-item selection.
    private fun latestUpdatesRequest(page: Int): Request = GET(ApiRepo.latest(page), headers)

    private fun latestUpdatesParse(response: Response): MangasPage =
        localize(response.parseResult<CataloguePage>().toMangasPage())

    override suspend fun getLatestUpdates(page: Int): MangasPage =
        client.newCall(latestUpdatesRequest(page)).awaitSuccess().use { latestUpdatesParse(it) }

    override fun getFilterList(): FilterList = hipFilters()

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage {
        val sort = filters.firstInstanceOrNull<SortFilter>()?.value ?: SortFilter.sortOptions.first()
        val direct = query.trim().toHttpUrlOrNull()?.takeIf { it.host == ApiRepo.siteHost }
        if (direct != null) {
            val path = direct.encodedPath.removePrefix("/zh")
            if (path.startsWith("/works/")) {
                val manga = HtmlParser.details(document(ApiRepo.website(path))).apply { url = path }
                return localize(MangasPage(listOf(manga), false))
            }
            require(isBrowsePath(path)) { "不支援的嬉皮漫畫網址" }
            val directSort = direct.queryParameter("sort")?.takeIf { it in SortFilter.sortOptions }
            return browse(path, page, directSort ?: sort)
        }
        return if (query.isNotBlank()) {
            client.newCall(searchMangaRequest(page, query)).awaitSuccess().use { searchMangaParse(it) }
        } else {
            browse(filters.firstInstanceOrNull<BrowseFilter>()?.path ?: ApiRepo.POPULAR, page, sort)
        }
    }

    private fun searchMangaRequest(page: Int, query: String): Request = GET(ApiRepo.search(query, page), headers)

    private fun searchMangaParse(response: Response): MangasPage =
        localize(response.parseResult<SearchPage>().toMangasPage())

    private suspend fun browse(path: String, page: Int, sort: String): MangasPage {
        val recent = path == ApiRepo.RECENT
        val document = document(ApiRepo.website(if (recent) "/" else path, page))
        if (path == ApiRepo.RANDOM) {
            val index = Random.nextInt(HtmlParser.randomCount(document)) + 1
            val manga = HtmlParser.randomDetails(document(ApiRepo.random(index)))
            return localize(MangasPage(listOf(manga), false))
        }
        val params = HtmlParser.catalogueFilters(document)
        if (params != null) {
            val request = GET(ApiRepo.catalogue(params, sort, page), headers)
            val result = client.newCall(request).awaitSuccess().use { it.parseResult<CataloguePage>() }
            return localize(result.toMangasPage())
        }
        return localize(HtmlParser.listing(document, recent = recent, home = path == "/"))
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
        val document = document(ApiRepo.website(manga.url))
        val details = if (fetchDetails) {
            localize(HtmlParser.details(document)).apply { url = manga.url }
        } else {
            manga
        }
        return SMangaUpdate(details, if (fetchChapters) fetchChapters(document) else chapters)
    }

    private suspend fun fetchChapters(document: Document): List<SChapter> {
        val mid = HtmlParser.mangaId(document)
        val variant = preferences.chineseVariant
        return collectChapters { page ->
            val request = GET(ApiRepo.chapters(mid, page), headers)
            client.newCall(request).awaitSuccess().use { it.parseResult<ChapterPage>() }
        }.onEach { it.name = it.name.translate(variant) }
    }

    private fun pageListRequest(chapter: SChapter): Request = GET(ApiRepo.reader(chapter.url), headers)

    private suspend fun pageListParse(response: Response): List<Page> {
        val readerUrl = response.request.url.toString()
        val config = HtmlParser.readerConfig(response.asJsoup(), preferences.readingLine)
        val request = GET(config.apiUrl, headers)
        val content = client.newCall(request).awaitSuccess().use { it.parseResult<ChapterContent>() }
        return config.pages(content, readerUrl)
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> =
        client.newCall(pageListRequest(chapter)).awaitSuccess().use { pageListParse(it) }

    override fun imageRequest(page: Page): Request = GET(
        page.imageUrl ?: error("圖片連結遺失，請重新載入章節"),
        headers.newBuilder().set("Referer", "${PluginMetaData.READER_URL}/").build(),
    )

    override fun getMangaUrl(manga: SManga): String = ApiRepo.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.reader(chapter.url)

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addHipPreferences()

    private suspend fun document(url: String): Document =
        client.newCall(GET(url, headers)).awaitSuccess().use { it.asJsoup() }

    private fun Response.asJsoup(): Document = Jsoup.parse(body.string(), request.url.toString())

    private fun localize(page: MangasPage): MangasPage = MangasPage(page.mangas.map(::localize), page.hasNextPage)

    private fun localize(manga: SManga): SManga = manga.apply {
        val variant = preferences.chineseVariant
        title = title.translate(variant)
        author = author?.translate(variant)
        artist = artist?.translate(variant)
        description = description?.translate(variant)
        genre = genre?.translate(variant)
    }
}

internal inline fun collectChapters(load: (Int) -> ChapterPage): List<SChapter> {
    val chapters = linkedMapOf<String, SChapter>()
    var page = 1
    do {
        val result = load(page)
        require(result.page == page && result.totalPages in 1..2000 && result.total >= 0) { "章節分頁資料異常" }
        val previousSize = chapters.size
        result.items.forEach { chapter -> chapters.putIfAbsent(chapter.hid, chapter.toSChapter()) }
        if (page >= result.totalPages) {
            require(chapters.size == result.total) { "章節目錄正在變更或不完整，請重新整理" }
            return chapters.values.toList()
        }
        require(chapters.size > previousSize) { "章節分頁重複或遺漏，請重新整理" }
        page++
    } while (page <= 2000)
    error("章節頁數異常，請回報此作品")
}
