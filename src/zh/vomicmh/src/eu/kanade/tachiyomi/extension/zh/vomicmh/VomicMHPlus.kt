package eu.kanade.tachiyomi.extension.zh.vomicmh

import android.content.SharedPreferences
import android.util.Log
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ChapterCommentResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ComicDetailResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ComicSummary
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.ContentResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto.toMangasPage
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.parseResult
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.toId
import eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor.AuthorizationInterceptor
import eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor.CacheInterceptor
import eu.kanade.tachiyomi.extension.zh.vomicmh.interceptor.HeadersInterceptor
import eu.kanade.tachiyomi.extension.zh.vomicmh.language.Translate
import eu.kanade.tachiyomi.extension.zh.vomicmh.special.TokenProvider
import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptor
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.CancellationException
import nanosource.NanoSource
import nanosource.network.allowStale
import nanosource.utils.firstInstance
import nanosource.utils.firstInstanceOrNull
import nanosource.utils.getPreferences
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

class VomicMHPlus : NanoSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.APP_NAME
    override val baseUrl: String = PluginMetaData.BASE_URL
    override val lang: String = PluginMetaData.LANG
    override val supportsLatest: Boolean = PluginMetaData.SUPPORT_LATEST

    private val preferences: SharedPreferences = getPreferences()
    private val httpCache = allowStale(10)

    private val tokenProvider by lazy { TokenProvider(preferences, client) }

    override fun filters(): FilterList {
        val themes = filterData(GET(ApiRepo.THEME_URL), parse = ::parseThemes)
        return vomicFilters(themes)
    }

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this
        .cookieJar(CookieJar.NO_COOKIES)
        .addInterceptor(AuthorizationInterceptor(preferences))
        .addInterceptor(HeadersInterceptor())
        .addInterceptor(CacheInterceptor())
        .addInterceptor(TextInterceptor())

    private suspend fun books(url: String, limit: Int = ApiRepo.LIST_LIMIT): MangasPage =
        execute(GET(url)) { parseResult<List<ComicSummary>>(it).toMangasPage(preferences.ccOption, limit) }

    override suspend fun latest(page: Int): MangasPage = books(ApiRepo.latestUpdateUrl(page))

    private suspend fun comicInfo(manga: SManga): ComicDetailResult =
        shared(GET(ApiRepo.comicDetailUrl(manga.toId()), cache = httpCache)) { parseResult<ComicDetailResult>(it) }

    override suspend fun details(manga: SManga): SManga =
        comicInfo(manga).toSManga(preferences.ccOption).apply { url = manga.url }

    override suspend fun chapters(manga: SManga): List<SChapter> =
        comicInfo(manga).toSChapterList(preferences.ccOption).also { check(it.isNotEmpty()) { "沒有找到章節" } }

    override suspend fun pages(chapter: SChapter): List<Page> {
        val content = execute(GET(ApiRepo.contentUrl(chapter.toId()))) { parseResult<ContentResult>(it) }
        val pages = content.toPageList(preferences.resolution)
        if (!preferences.showChapterComment) return pages

        val request = GET(ApiRepo.chapterCommentUrl(content.carId.toString(), content.id.toString()))
        return try {
            val comments = execute(request) { parseResult<ChapterCommentResult>(it) }
            pages + comments.toPage(pages.size)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Log.w("VomicMHPlus", "Chapter comments unavailable")
            pages
        }
    }

    override suspend fun popular(page: Int): MangasPage = books(ApiRepo.popularMangaUrl(page))

    override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage {
        if (query.isNotBlank()) {
            val keyword = Translate.fixQueryToSimplified(query)
            return books(ApiRepo.searchComicUrl(keyword, page), ApiRepo.SEARCH_LIMIT)
        }

        val rank = filters.firstInstance<RankFilter>().value
        if (rank != "-1") return books(ApiRepo.ranksUrl(rank, page), ApiRepo.RANK_LIMIT)

        return books(
            ApiRepo.comicsListUrl(
                catId = filters.firstInstanceOrNull<ThemeFilter>()?.value ?: "0",
                sort = filters.firstInstance<SortFilter>().value,
                process = filters.firstInstance<ProcessFilter>().value,
                creativity = filters.firstInstance<CreativityFilter>().value,
                page = page,
            ),
        )
    }

    override fun accepts(url: HttpUrl): Boolean = ApiRepo.accepts(url)

    override fun mangaPath(url: HttpUrl): String? = ApiRepo.mangaPath(url.encodedPath)

    override fun getMangaUrl(manga: SManga): String = ApiRepo.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.website(chapter.url)

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        initPreferences(screen.context, tokenProvider).forEach(screen::addPreference)
    }
}
