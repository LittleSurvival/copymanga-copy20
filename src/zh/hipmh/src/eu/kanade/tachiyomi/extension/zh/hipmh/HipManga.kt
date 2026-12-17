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
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import nanosource.NanoSource
import nanosource.utils.firstInstanceOrNull
import nanosource.utils.getPreferences
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class HipManga : NanoSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.NAME
    override val lang: String = PluginMetaData.LANG
    override val baseUrl: String = PluginMetaData.BASE_URL

    private val preferences = getPreferences()

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(HttpErrorInterceptor())

    override fun Headers.Builder.configureHeaders(): Headers.Builder = this
        .set("User-Agent", PluginMetaData.USER_AGENT)
        .set("Referer", "$baseUrl/")

    override suspend fun popular(page: Int): MangasPage =
        localize(HtmlParser.listing(getHtml(ApiRepo.popular(page))))

    // The catalogue includes all updates. The homepage carousel only contains ten entries.
    override suspend fun latest(page: Int): MangasPage = catalogue(ApiRepo.latest(page))

    private suspend fun catalogue(url: String): MangasPage =
        execute(get(url)) { localize(it.parseResult<CataloguePage>().toMangasPage()) }

    override fun filters(): FilterList = hipFilters()

    override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage {
        if (query.isNotBlank()) {
            return execute(get(ApiRepo.search(query, page))) { localize(it.parseResult<SearchPage>().toMangasPage()) }
        }

        val path = filters.firstInstanceOrNull<BrowseFilter>()?.path ?: ApiRepo.POPULAR
        return browse(path, page, filters.sortOrder())
    }

    override fun mangaPath(url: HttpUrl): String? = ApiRepo.mangaPath(url)

    override suspend fun mangasByUrl(url: HttpUrl, page: Int, filters: FilterList): MangasPage {
        val path = ApiRepo.sitePath(url)
        if (isBrowsePath(path)) {
            val sort = url.queryParameter("sort")?.takeIf { it in SortFilter.sortOptions }
            return browse(path, page, sort ?: filters.sortOrder())
        }
        require(mangaPath(url) != null) { "不支援的嬉皮漫畫網址" }
        return super.mangasByUrl(url, page, filters)
    }

    private fun FilterList.sortOrder(): String = firstInstanceOrNull<SortFilter>()?.value ?: SortFilter.sortOptions.first()

    private suspend fun browse(path: String, page: Int, sort: String): MangasPage {
        val recent = path == ApiRepo.RECENT
        val document = getHtml(ApiRepo.website(if (recent) "/" else path, page))
        if (path == ApiRepo.RANDOM) {
            val index = Random.nextInt(HtmlParser.randomCount(document)) + 1
            val manga = HtmlParser.randomDetails(getHtml(ApiRepo.random(index)))
            return localize(MangasPage(listOf(manga), false))
        }
        val params = HtmlParser.catalogueFilters(document)
        if (params != null) return catalogue(ApiRepo.catalogue(params, sort, page))
        return localize(HtmlParser.listing(document, recent = recent, home = path == "/"))
    }

    override suspend fun details(manga: SManga): SManga =
        localize(HtmlParser.details(sharedHtml(getMangaUrl(manga)))).apply { url = manga.url }

    override suspend fun chapters(manga: SManga): List<SChapter> {
        val mid = HtmlParser.mangaId(sharedHtml(getMangaUrl(manga)))
        val variant = preferences.chineseVariant
        return collectChapters { page ->
            execute(get(ApiRepo.chapters(mid, page))) { it.parseResult<ChapterPage>() }
        }.onEach { it.name = it.name.translate(variant) }
    }

    override suspend fun pages(chapter: SChapter): List<Page> {
        val reader = getHtml(getChapterUrl(chapter))
        val config = HtmlParser.readerConfig(reader, preferences.readingLine)
        val content = execute(get(config.apiUrl)) { it.parseResult<ChapterContent>() }
        return config.pages(content, reader.location())
    }

    override fun imageRequest(page: Page): Request = GET(
        page.imageUrl ?: error("圖片連結遺失，請重新載入章節"),
        headers.newBuilder().set("Referer", "${PluginMetaData.READER_URL}/").build(),
    )

    override fun getMangaUrl(manga: SManga): String = ApiRepo.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.reader(chapter.url)

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addHipPreferences()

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
