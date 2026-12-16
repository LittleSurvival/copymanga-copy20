package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus

import android.content.SharedPreferences
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.Preferences.ccOption
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.Preferences.chapterQuality
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.Preferences.httpDomain
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.dto.ComicList
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.parseResult
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.AntiWatermarkInterceptor
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.AppBypassInterceptor
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.ExceptionInterceptor
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.interceptor.ImageCDNInterceptor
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
import keiyoushi.utils.firstInstance
import keiyoushi.utils.getPreferences
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.concurrent.TimeUnit

class BaoziManhuaPlus : HttpSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.NAME
    override val lang: String = PluginMetaData.LANG
    override val supportsLatest: Boolean = true

    private val preferences: SharedPreferences = getPreferences()
    override val baseUrl: String get() = preferences.httpDomain

    override val client: OkHttpClient = buildClient()
    private val httpCache: CacheControl = CacheControl.Builder()
        .maxAge(0, TimeUnit.SECONDS)
        .build()

    private fun buildClient(): OkHttpClient = network.client.newBuilder()
        // Keep Mihon's cookie jar and timeout so WebView clearance survives the retry.
        .apply {
            // Validate only after Mihon's Cloudflare interceptor has attempted recovery.
            interceptors().add(0, ExceptionInterceptor())
        }
        .addInterceptor(ImageCDNInterceptor(preferences))
        .addInterceptor(AppBypassInterceptor())
        .addInterceptor(AntiWatermarkInterceptor(preferences))
        .build()

    // The latest page is a single HTML list, while popular and filtered lists are paged JSON.
    private fun latestUpdatesRequest(): Request = GET(ApiRepo.latestUpdateLink(baseUrl))

    override suspend fun getLatestUpdates(page: Int): MangasPage =
        client.newCall(latestUpdatesRequest()).awaitSuccess().use { response ->
            val mangas = HtmlParser.latestUpdatesSelector(response.asJsoup()).map { element ->
                HtmlParser.latestUpdatesFromElement(element).apply { setUrlWithoutDomain(url) }
            }
            MangasPage(mangas, hasNextPage = false)
        }

    private fun popularMangaRequest(page: Int): Request = GET(ApiRepo.popularManga(baseUrl, page))

    private fun popularMangaParse(response: Response): MangasPage {
        val result = parseResult<ComicList>(response)
        val option = preferences.ccOption
        return MangasPage(
            mangas = result.items.map { it.toSManga(option) },
            hasNextPage = result.next.isNotBlank(),
        )
    }

    override suspend fun getPopularManga(page: Int): MangasPage =
        client.newCall(popularMangaRequest(page)).awaitSuccess().use { popularMangaParse(it) }

    private fun mangaDetailsRequest(manga: SManga): Request = GET(getMangaUrl(manga), cache = httpCache)

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
        val document = client.newCall(mangaDetailsRequest(manga)).awaitSuccess().use { it.asJsoup() }
        val details = if (fetchDetails) {
            HtmlParser.mangaDetailsParse(document, preferences.ccOption).apply { url = manga.url }
        } else {
            manga
        }
        return SMangaUpdate(details, if (fetchChapters) HtmlParser.chapterListParse(document) else chapters)
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val request = GET(getChapterUrl(chapter))
        return client.newCall(request).awaitSuccess().use { HtmlParser.pageListParse(it.asJsoup()) }
    }

    override fun imageRequest(page: Page): Request = super.imageRequest(page).newBuilder()
        .tag(ChapterQuality::class.java, preferences.chapterQuality)
        .build()

    private fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request {
        if (query.isNotEmpty()) return GET(ApiRepo.searchLink(baseUrl, query), cache = httpCache)

        val url = ApiRepo.comicList(
            baseUrl = baseUrl,
            page = page,
            type = filters.firstInstance<TypeFilter>().value,
            region = filters.firstInstance<RegionFilter>().value,
            state = filters.firstInstance<StateFilter>().value,
            filter = filters.firstInstance<InitialFilter>().value,
        )
        return GET(url, cache = httpCache)
    }

    private fun searchMangaParse(response: Response): MangasPage {
        val url = response.request.url
        return when {
            ApiRepo.isSearch(url) -> HtmlParser.searchMangaParse(response.asJsoup(), preferences.ccOption)
            ApiRepo.isCatalogue(url) -> popularMangaParse(response)
            else -> throw UnsupportedOperationException("無法識別搜尋頁面，請確認來源域名")
        }
    }

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        client.newCall(searchMangaRequest(page, query, filters.ifEmpty { getFilterList() })).awaitSuccess().use {
            searchMangaParse(it)
        }

    private fun Response.asJsoup(): Document = Jsoup.parse(body.string(), request.url.toString())

    override fun getMangaUrl(manga: SManga): String = ApiRepo.detailLink(baseUrl, manga)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.pageListLink(baseUrl, chapter)

    override fun getFilterList(): FilterList = baoziFilters()

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        Preferences.initPreferences(screen.context).forEach { screen.addPreference(it) }
    }
}
