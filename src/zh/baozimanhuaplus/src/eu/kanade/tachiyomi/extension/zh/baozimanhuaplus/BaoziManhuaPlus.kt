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
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import nanosource.NanoSource
import nanosource.utils.asJsoup
import nanosource.utils.firstInstance
import nanosource.utils.getPreferences
import okhttp3.CacheControl
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.TimeUnit

class BaoziManhuaPlus : NanoSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.NAME
    override val lang: String = PluginMetaData.LANG

    private val preferences: SharedPreferences = getPreferences()
    override val baseUrl: String get() = preferences.httpDomain

    private val httpCache: CacheControl = CacheControl.Builder()
        .maxAge(0, TimeUnit.SECONDS)
        .build()

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this
        // WebView verification relies on Mihon's cookie jar and its full call timeout.
        .callTimeout(network.client.callTimeoutMillis.toLong(), TimeUnit.MILLISECONDS)
        .apply {
            // Inspect failures only after Mihon's Cloudflare interceptor has attempted recovery.
            interceptors().add(0, ExceptionInterceptor())
        }
        .addInterceptor(ImageCDNInterceptor(preferences))
        .addInterceptor(AppBypassInterceptor())
        .addInterceptor(AntiWatermarkInterceptor(preferences))

    // The latest page is a single HTML list, while popular and filtered lists are paged JSON.
    override suspend fun latest(page: Int): MangasPage =
        execute(GET(ApiRepo.latestUpdateLink(baseUrl))) { response ->
            val option = preferences.ccOption
            val mangas = HtmlParser.latestUpdatesSelector(response.asJsoup()).map { element ->
                HtmlParser.latestUpdatesFromElement(element, option).apply { setUrlWithoutDomain(url) }
            }
            MangasPage(mangas, hasNextPage = false)
        }

    private fun popularMangaParse(response: Response): MangasPage {
        val result = parseResult<ComicList>(response)
        val option = preferences.ccOption
        return MangasPage(
            mangas = result.items.map { it.toSManga(option) },
            hasNextPage = result.next.isNotBlank(),
        )
    }

    override suspend fun popular(page: Int): MangasPage =
        execute(GET(ApiRepo.popularManga(baseUrl, page)), ::popularMangaParse)

    private fun mangaDetailsRequest(manga: SManga): Request = GET(getMangaUrl(manga), cache = httpCache)

    override suspend fun details(manga: SManga): SManga =
        HtmlParser.mangaDetailsParse(sharedHtml(mangaDetailsRequest(manga)), preferences.ccOption)
            .apply { url = manga.url }

    override suspend fun chapters(manga: SManga): List<SChapter> =
        HtmlParser.chapterListParse(sharedHtml(mangaDetailsRequest(manga)))

    override suspend fun pages(chapter: SChapter): List<Page> =
        execute(GET(getChapterUrl(chapter))) { HtmlParser.pageListParse(it.asJsoup()) }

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

    override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage =
        execute(searchMangaRequest(page, query, filters), ::searchMangaParse)

    override fun accepts(url: HttpUrl): Boolean = Preferences.siteMirrors.accepts(url)

    override fun mangaPath(url: HttpUrl): String? = ApiRepo.mangaPath(url)

    override fun getMangaUrl(manga: SManga): String = ApiRepo.detailLink(baseUrl, manga)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.pageListLink(baseUrl, chapter)

    override fun filters(): FilterList = baoziFilters()

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        Preferences.initPreferences(screen.context).forEach(screen::addPreference)
    }
}
