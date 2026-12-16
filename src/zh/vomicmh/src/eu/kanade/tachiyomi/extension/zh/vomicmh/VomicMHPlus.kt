package eu.kanade.tachiyomi.extension.zh.vomicmh

import android.content.SharedPreferences
import android.util.Log
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ChapterCommentResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ComicDetailResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ComicsListResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ContentResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.LatestResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.PopularResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.RanksResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.hasNextComicList
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.hasNextLatestResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.hasNextPopularResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.hasNextRankResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.hasNextSearchResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.parseResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.toId
import eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor.AuthorizationInterceptor
import eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor.CacheInterceptor
import eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor.HeadersInterceptor
import eu.kanade.tachiyomi.extension.zh.vomicmh.language.Translate
import eu.kanade.tachiyomi.extension.zh.vomicmh.special.TokenProvider
import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptor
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
import keiyoushi.utils.firstInstanceOrNull
import keiyoushi.utils.getPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import okhttp3.CacheControl
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.util.concurrent.TimeUnit

class VomicMHPlus : HttpSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.APP_NAME
    override val baseUrl: String = PluginMetaData.BASE_URL
    override val lang: String = PluginMetaData.LANG
    override val supportsLatest: Boolean = PluginMetaData.SUPPORT_LATEST

    private val preferences: SharedPreferences = getPreferences()
    private val httpCache: CacheControl = CacheControl.Builder().maxStale(10, TimeUnit.SECONDS).build()

    override val client: OkHttpClient = buildClient()
    private val tokenProvider = TokenProvider(preferences, client)
    private val filters = VomicFilters(client)

    private fun buildClient(): OkHttpClient =
        network.client.newBuilder()
            .callTimeout(30, TimeUnit.SECONDS)
            .cookieJar(CookieJar.NO_COOKIES)
            .addInterceptor(AuthorizationInterceptor(preferences))
            .addInterceptor(HeadersInterceptor())
            .addInterceptor(CacheInterceptor())
            .addInterceptor(TextInterceptor())
            .build()

    private fun latestUpdatesParse(response: Response): MangasPage {
        val result = parseResult<LatestResult>(response)
        check(result.isNotEmpty()) { "沒有找到相關漫畫" }
        val option = preferences.ccOption
        return MangasPage(result.map { it.toSManga(option) }, result.hasNextLatestResult())
    }

    private fun latestUpdatesRequest(page: Int): Request =
        GET(ApiRepo.latestUpdateUrl(page))

    override suspend fun getLatestUpdates(page: Int): MangasPage = coroutineScope {
        if (page == 1) launch { filters.resetThemeFilter() }
        client.newCall(latestUpdatesRequest(page)).awaitSuccess().use { latestUpdatesParse(it) }
    }

    private fun mangaDetailsRequest(manga: SManga): Request =
        GET(ApiRepo.comicDetailUrl(manga.toId()), cache = httpCache)

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
        return client.newCall(mangaDetailsRequest(manga)).awaitSuccess().use { response ->
            val result = parseResult<ComicDetailResult>(response)
            val option = preferences.ccOption
            val details = if (fetchDetails) result.toSManga(option).apply { url = manga.url } else manga
            val updatedChapters = if (fetchChapters) {
                result.toSChapterList(option).also { check(it.isNotEmpty()) { "沒有找到章節" } }
            } else {
                chapters
            }
            SMangaUpdate(details, updatedChapters)
        }
    }

    private fun pageListRequest(chapter: SChapter): Request =
        GET(ApiRepo.contentUrl(chapter.toId()))

    private suspend fun pageListParse(response: Response): List<Page> {
        val content = parseResult<ContentResult>(response)
        val pages = content.toPageList(preferences.resolution)
        if (!preferences.showChapterComment) return pages

        val request = GET(ApiRepo.chapterCommentUrl(content.carId.toString(), content.id.toString()))
        return try {
            val comments = client.newCall(request).awaitSuccess().use { parseResult<ChapterCommentResult>(it) }
            pages + comments.toPage(pages.size)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Log.w("VomicMHPlus", "Chapter comments unavailable")
            pages
        }
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> =
        client.newCall(pageListRequest(chapter)).awaitSuccess().use { pageListParse(it) }

    private fun popularMangaRequest(page: Int): Request =
        GET(ApiRepo.popularMangaUrl(page))

    private fun popularMangaParse(response: Response): MangasPage {
        val result = parseResult<PopularResult>(response)
        check(result.isNotEmpty()) { "沒有找到相關漫畫" }
        val option = preferences.ccOption
        return MangasPage(result.map { it.toSManga(option) }, result.hasNextPopularResult())
    }

    override suspend fun getPopularManga(page: Int): MangasPage = coroutineScope {
        if (page == 1) launch { filters.resetThemeFilter() }
        client.newCall(popularMangaRequest(page)).awaitSuccess().use { popularMangaParse(it) }
    }

    private fun searchMangaParse(response: Response): MangasPage {
        val url = response.request.url
        val option = preferences.ccOption
        if (ApiRepo.isRank(url)) {
            val result = parseResult<RanksResult>(response)
            check(result.isNotEmpty()) { "沒有找到相關漫畫" }
            return MangasPage(result.map { it.toSManga(option) }, result.hasNextRankResult())
        }

        val result = parseResult<ComicsListResult>(response)
        check(result.isNotEmpty()) { "沒有找到相關漫畫" }
        val hasNext = if (url.queryParameter("keyword") != null) {
            result.hasNextSearchResult()
        } else {
            result.hasNextComicList()
        }
        return MangasPage(result.map { it.toSManga(option) }, hasNext)
    }

    private fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request {
        if (query.isNotBlank()) return GET(ApiRepo.searchComicUrl(Translate.fixQueryToSimplified(query), page))

        val rank = filters.firstInstance<RankFilter>().value
        if (rank != "-1") return GET(ApiRepo.ranksUrl(rank, page))

        return GET(
            ApiRepo.comicsListUrl(
                catId = filters.firstInstanceOrNull<ThemeFilter>()?.value ?: "0",
                sort = filters.firstInstance<SortFilter>().value,
                process = filters.firstInstance<ProcessFilter>().value,
                creativity = filters.firstInstance<CreativityFilter>().value,
                page = page,
            ),
        )
    }

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        client.newCall(searchMangaRequest(page, query, filters.ifEmpty { getFilterList() })).awaitSuccess().use {
            searchMangaParse(it)
        }

    override fun getMangaUrl(manga: SManga): String = ApiRepo.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.website(chapter.url)

    override fun getFilterList(): FilterList = filters.getFilterList()

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        initPreferences(screen.context, tokenProvider).forEach(screen::addPreference)
    }
}
