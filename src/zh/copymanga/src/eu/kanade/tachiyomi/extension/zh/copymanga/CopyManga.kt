package eu.kanade.tachiyomi.extension.zh.copymanga

import android.content.SharedPreferences
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ChapterCommentResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ChapterInfo
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ChapterListResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.CollectResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ComicDetailResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ComicsListResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.CommentInfo
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.ContentResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.MangaCommentResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.NewestResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.RankResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.RecommendResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.SearchResult
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.appendMergedComments
import eu.kanade.tachiyomi.extension.zh.copymanga.api.dto.appendSeparateComments
import eu.kanade.tachiyomi.extension.zh.copymanga.api.parseResult
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.AuthorizationInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.ExceptionInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.HeadersInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.RateLimitInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.ResponseErrorInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.UserAgentInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.special.TokenProvider
import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptor
import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptorHelper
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

class CopyManga : HttpSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val lang: String = PluginMetaData.LANG
    override val baseUrl: String
        get() = preferences.getHttpWebViewDomain()
    override val name: String = PluginMetaData.APP_NAME
    override val supportsLatest: Boolean = PluginMetaData.SUPPORT_LATEST

    private val preferences: SharedPreferences = getPreferences()
    private val httpCache: CacheControl = CacheControl.Builder().maxStale(300, TimeUnit.SECONDS).build()

    private val api = ApiRepo(preferences)
    override val client: OkHttpClient = buildClient()
    private val tokenProvider = TokenProvider(client, preferences, api)
    private val filters = CopyFilters(client, api)

    private fun buildClient(): OkHttpClient = network.client
        .newBuilder()
        .callTimeout(30, TimeUnit.SECONDS)
        .cookieJar(CookieJar.NO_COOKIES)
        .retryOnConnectionFailure(true)
        .addInterceptor(ExceptionInterceptor())
        .addInterceptor(RateLimitInterceptor())
        .addInterceptor(ResponseErrorInterceptor())
        .addInterceptor(TextInterceptor())
        .addInterceptor(AuthorizationInterceptor(preferences))
        .addInterceptor(HeadersInterceptor(preferences))
        .addInterceptor(UserAgentInterceptor(preferences))
        .build()

    private suspend fun fetchChapters(manga: SManga, comic: ComicDetailResult): List<SChapter> {
        val comicPath = api.url2comicPath(manga.url)
        val hidden = preferences.hideDefaultContinuousChapter.lineSequence().toSet()
        val language = preferences.getCCOption()
        val chapters = comic.groups.values.flatMap { group ->
            val items = mutableListOf<ChapterInfo>()
            var offset = 0
            do {
                val request = GET(api.chapterListUrl(comicPath, group.pathWord, offset))
                val batch = client.newCall(request).awaitSuccess().use { parseResult<ChapterListResult>(it) }
                check(batch.list.isNotEmpty() || items.size >= batch.total) { "章節分頁資料不完整，請稍後重試" }
                items += batch.list
                offset += ApiRepo.CHAPTER_LIMIT
            } while (items.size < batch.total)

            items.sortedByDescending { it.index }
                .filterNot { it.name in hidden }
                .mapIndexed { index, chapter -> chapter.toSChapter(index, language, group.name) }
        }
        if (!preferences.showMangaComments) return chapters
        val comments = ChapterInfo(comicId = comic.comic.uuid)
        return chapters + comments.toSMangaCommentChapter(language, System.currentTimeMillis())
    }

    private fun latestUpdatesRequest(page: Int): Request = when (preferences.getLatestUpdateMode()) {
        LatestUpdateOption.NEW_BOOKS -> GET(api.newestPageUrl(page), cache = httpCache)
        LatestUpdateOption.LATEST_UPDATE -> GET(api.updatedPageUrl(page), cache = httpCache)
    }

    private fun latestUpdatesParse(response: Response): MangasPage {
        val path = response.request.url.encodedPath
        val language = preferences.getCCOption()
        return when {
            path.endsWith(ApiRepo.NEWEST) -> {
                val result = parseResult<NewestResult>(response)
                check(result.list.isNotEmpty()) { "没有找到最新上架的漫画" }
                val resolution = preferences.getImageResolution()
                MangasPage(result.list.map { it.comic.toSManga(resolution, language) }, result.hasNext())
            }
            path.endsWith(ApiRepo.COMICS) -> {
                val result = parseResult<ComicsListResult>(response)
                check(result.list.isNotEmpty()) { "没有找到最新更新的漫画" }
                MangasPage(result.list.map { it.toSManga(language) }, result.hasNext())
            }
            else -> error("未知的最新更新接口")
        }
    }

    override suspend fun getLatestUpdates(page: Int): MangasPage = coroutineScope {
        if (page == 1) launch { filters.resetThemeFilter() }
        client.newCall(latestUpdatesRequest(page)).awaitSuccess().use { latestUpdatesParse(it) }
    }

    private fun mangaDetailsRequest(manga: SManga): Request =
        GET(api.comicDetailUrl(api.url2comicPath(manga.url)))

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
        val result = client.newCall(mangaDetailsRequest(manga)).awaitSuccess().use {
            parseResult<ComicDetailResult>(it)
        }
        val details = if (fetchDetails) {
            result.comic.toSManga(preferences.getImageResolution(), preferences.getCCOption()).apply { url = manga.url }
        } else {
            manga
        }
        return SMangaUpdate(details, if (fetchChapters) fetchChapters(manga, result) else chapters)
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val commentFilter by lazy { CommentFilter(preferences.commentBlockRegex) }
        if (chapter.url.contains("commentList")) {
            val comicId = api.commentUrl2comicId(chapter.url)
            val request = GET(api.mangaCommentUrl(comicId))
            val comments = client.newCall(request).awaitSuccess().use { parseResult<MangaCommentResult>(it) }
            val visible = comments.list.filterNot { commentFilter.isBlocked(it.comment) }
            return appendSeparateComments(emptyList(), visible, "已无更多吐槽")
        }

        val request = GET(api.chapterContentDetailUrl(api.fixChapterId(chapter.url)))
        val result = client.newCall(request).awaitSuccess().use { parseResult<ContentResult>(it) }
        val pages = result.chapter.toPageList(preferences.getImageResolution())
            ?: error("章节内容获取失败，该章节可能已被拷贝隐藏或删除")
        if (!preferences.showChapterComments) return pages

        suspend fun fetchComments(offset: Int): ChapterCommentResult {
            val url = api.chapterCommentUrl(result.chapter.uuid, offset)
            return client.newCall(GET(url)).awaitSuccess().use { parseResult<ChapterCommentResult>(it) }
        }

        // A comment failure must not hide a successfully loaded chapter.
        return try {
            var batch = fetchComments(0)
            val target = minOf(preferences.chapterCommentLimit, batch.total)
            val collected = mutableListOf<CommentInfo>()
            while (collected.size < target) {
                check(batch.offset == collected.size && batch.list.isNotEmpty()) { "吐槽分页异常" }
                collected.addAll(batch.list.take(target - collected.size))
                if (collected.size >= minOf(target, batch.total)) break
                batch = fetchComments(collected.size)
            }
            val footer = if (collected.size < batch.total) {
                "已加载 ${collected.size} / ${batch.total} 条吐槽"
            } else {
                "已无更多吐槽"
            }
            val comments = collected.distinctBy { it.id }
                .filterNot { commentFilter.isBlocked(it.comment) }
                .distinctBy { "${it.userName} : ${it.comment}" }
                .let { if (preferences.reserveChapterComments) it.reversed() else it }

            when (preferences.getChapterCommentPerformMode()) {
                ChapterCommentPerformOption.SEPARATE -> appendSeparateComments(pages, comments, footer)
                ChapterCommentPerformOption.MERGE -> appendMergedComments(pages, comments, footer)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (pages.isEmpty()) throw e
            val message = TextInterceptorHelper.createUrl("漫畫吐槽", "吐槽加载失败，请清除缓存后重试")
            pages + Page(pages.size, "", message)
        }
    }

    private fun popularMangaRequest(page: Int): Request = GET(api.recommendPageUrl(page))

    private fun popularMangaParse(response: Response): MangasPage {
        val result = parseResult<RecommendResult>(response)
        val resolution = preferences.getImageResolution()
        val language = preferences.getCCOption()
        return MangasPage(result.list.map { it.comic.toSManga(resolution, language) }, hasNextPage = true)
    }

    override suspend fun getPopularManga(page: Int): MangasPage = coroutineScope {
        if (page == 1) launch { filters.resetThemeFilter() }
        client.newCall(popularMangaRequest(page)).awaitSuccess().use { popularMangaParse(it) }
    }

    private fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request {
        if (query.isNotBlank()) {
            val type = filters.firstInstance<TypeFilter>().value
            return GET(api.searchUrl(page, query, type))
        }
        if (filters.firstInstance<MigrateFilter>().enabled) return GET(api.memberCollectUrl(page))

        val rank = filters.firstInstance<RankFilter>()
        val audience = filters.firstInstance<AudienceFilter>()
        if (rank.state > 0 || audience.state > 0) {
            return GET(api.comicRankUrl(page, rank.value, audience.value))
        }

        return GET(
            api.comicListUrl(
                page = page,
                region = filters.firstInstance<RegionFilter>().value,
                theme = filters.firstInstanceOrNull<ThemeFilter>()?.value,
                freeType = filters.firstInstance<FreeTypeFilter>().value,
                ordering = filters.firstInstanceOrNull<SortFilter>()?.ordering ?: "-datetime_updated",
            ),
        )
    }

    private fun searchMangaParse(response: Response): MangasPage {
        val url = response.request.url
        val path = url.encodedPath
        val language = preferences.getCCOption()
        return when {
            path.endsWith(ApiRepo.COLLECTION) -> {
                val result = parseResult<CollectResult>(response)
                val mangas = buildList {
                    if ((url.queryParameter("offset")?.toIntOrNull() ?: 0) == 0) {
                        add(result.infoComic(preferences.apiDomain, language))
                    }
                    result.list.mapTo(this) { it.comic.toSManga(language) }
                }
                MangasPage(mangas, result.hasNext())
            }
            path.endsWith(ApiRepo.SEARCH) -> {
                val result = parseResult<SearchResult>(response)
                check(result.list.isNotEmpty()) { "没有找到相关漫画" }
                MangasPage(result.list.map { it.toSManga(language) }, result.hasNext())
            }
            path.endsWith(ApiRepo.RANKS) -> {
                val result = parseResult<RankResult>(response)
                check(result.list.isNotEmpty()) { "没有找到相关漫画" }
                MangasPage(result.list.map { it.comic.toSManga(language) }, result.hasNext())
            }
            else -> {
                val result = parseResult<ComicsListResult>(response)
                check(result.list.isNotEmpty()) { "没有找到相关漫画(若此为异常，可尝试切换平台参数/切换域名/开启vpn)" }
                MangasPage(result.list.map { it.toSManga(language) }, result.hasNext())
            }
        }
    }

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        client.newCall(searchMangaRequest(page, query, filters.ifEmpty { getFilterList() })).awaitSuccess().use {
            searchMangaParse(it)
        }

    override fun getMangaUrl(manga: SManga): String = api.toComicUrl(api.url2comicPath(manga.url))

    override fun getChapterUrl(chapter: SChapter): String = api.toChapterUrl(api.url2comicPath(chapter.url))

    override fun getFilterList(): FilterList = filters.getFilterList()

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        initPreferences(screen.context, preferences, tokenProvider).forEach(screen::addPreference)
    }
}
