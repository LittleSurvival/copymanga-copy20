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
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.ResponseErrorInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.interceptor.UserAgentInterceptor
import eu.kanade.tachiyomi.extension.zh.copymanga.special.TokenProvider
import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptor
import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptorHelper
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
import nanosource.network.rateLimit
import nanosource.utils.firstInstance
import nanosource.utils.firstInstanceOrNull
import nanosource.utils.getPreferences
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class CopyManga : NanoSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val lang: String = PluginMetaData.LANG
    override val baseUrl: String
        get() = preferences.getHttpWebViewDomain()
    override val name: String = PluginMetaData.APP_NAME
    override val supportsLatest: Boolean = PluginMetaData.SUPPORT_LATEST

    private val preferences: SharedPreferences = getPreferences()
    private val httpCache = allowStale(300)

    private val api = ApiRepo(preferences)
    private val tokenProvider by lazy { TokenProvider(client, preferences, api) }

    override fun filters(): FilterList {
        val url = api.tagList() ?: return copyFilters(null)
        val themes = filterData(GET(url), parse = ::parseThemes)
        return copyFilters(themes)
    }

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this
        .cookieJar(CookieJar.NO_COOKIES)
        .retryOnConnectionFailure(true)
        .addInterceptor(ExceptionInterceptor())
        .rateLimit(10) { it.host in ApiDomainOption.ENTRY_KEYS }
        .addInterceptor(ResponseErrorInterceptor())
        .addInterceptor(TextInterceptor())
        .addInterceptor(AuthorizationInterceptor(preferences))
        .addInterceptor(HeadersInterceptor(preferences))
        .addInterceptor(UserAgentInterceptor(preferences))

    private suspend inline fun <reified T> load(request: Request): T = execute(request) { parseResult<T>(it) }

    override suspend fun chapters(manga: SManga): List<SChapter> {
        val comic = comicInfo(manga)
        val comicPath = api.url2comicPath(manga.url)
        val hidden = preferences.hideDefaultContinuousChapter.lineSequence().toSet()
        val language = preferences.getCCOption()
        val chapters = comic.groups.values.flatMap { group ->
            val items = mutableListOf<ChapterInfo>()
            var offset = 0
            do {
                val url = api.chapterListUrl(comicPath, group.pathWord, offset)
                val batch = load<ChapterListResult>(GET(url))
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

    override suspend fun latest(page: Int): MangasPage {
        val language = preferences.getCCOption()
        return when (preferences.getLatestUpdateMode()) {
            LatestUpdateOption.NEW_BOOKS -> {
                val result = load<NewestResult>(GET(api.newestPageUrl(page), cache = httpCache))
                check(result.list.isNotEmpty()) { "没有找到最新上架的漫画" }
                val resolution = preferences.getImageResolution()
                MangasPage(result.list.map { it.comic.toSManga(resolution, language) }, result.hasNext())
            }
            LatestUpdateOption.LATEST_UPDATE -> {
                val result = load<ComicsListResult>(GET(api.updatedPageUrl(page), cache = httpCache))
                check(result.list.isNotEmpty()) { "没有找到最新更新的漫画" }
                MangasPage(result.list.map { it.toSManga(language) }, result.hasNext())
            }
        }
    }

    private suspend fun comicInfo(manga: SManga): ComicDetailResult {
        val path = api.url2comicPath(manga.url)
        return shared(GET(api.comicDetailUrl(path))) { parseResult<ComicDetailResult>(it) }
    }

    override suspend fun details(manga: SManga): SManga =
        comicInfo(manga).comic.toSManga(preferences.getImageResolution(), preferences.getCCOption())
            .apply { url = manga.url }

    override suspend fun pages(chapter: SChapter): List<Page> {
        val commentFilter by lazy { CommentFilter(preferences.commentBlockRegex) }
        if (chapter.url.contains("commentList")) {
            val comicId = api.commentUrl2comicId(chapter.url)
            val comments = load<MangaCommentResult>(GET(api.mangaCommentUrl(comicId)))
            val visible = comments.list.filterNot { commentFilter.isBlocked(it.comment) }
            return appendSeparateComments(emptyList(), visible, "已无更多吐槽")
        }

        val chapterId = api.fixChapterId(chapter.url)
        val result = load<ContentResult>(GET(api.chapterContentDetailUrl(chapterId)))
        val pages = result.chapter.toPageList(preferences.getImageResolution())
            ?: error("章节内容获取失败，该章节可能已被拷贝隐藏或删除")
        if (!preferences.showChapterComments) return pages

        suspend fun fetchComments(offset: Int): ChapterCommentResult =
            load(GET(api.chapterCommentUrl(result.chapter.uuid, offset)))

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

    override suspend fun popular(page: Int): MangasPage {
        val result = load<RecommendResult>(GET(api.recommendPageUrl(page)))
        val resolution = preferences.getImageResolution()
        val language = preferences.getCCOption()
        return MangasPage(result.list.map { it.comic.toSManga(resolution, language) }, result.hasNext())
    }

    override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage {
        val language = preferences.getCCOption()
        if (query.isNotBlank()) {
            val type = filters.firstInstance<TypeFilter>().value
            val result = load<SearchResult>(GET(api.searchUrl(page, query, type)))
            check(result.list.isNotEmpty()) { "没有找到相关漫画" }
            return MangasPage(result.list.map { it.toSManga(language) }, result.hasNext())
        }

        if (filters.firstInstance<MigrateFilter>().enabled) {
            val result = load<CollectResult>(GET(api.memberCollectUrl(page)))
            val mangas = buildList {
                if (page == 1) add(result.infoComic(preferences.apiDomain, language))
                result.list.mapTo(this) { it.comic.toSManga(language) }
            }
            return MangasPage(mangas, result.hasNext())
        }

        val rank = filters.firstInstance<RankFilter>()
        val audience = filters.firstInstance<AudienceFilter>()
        if (rank.state > 0 || audience.state > 0) {
            val result = load<RankResult>(GET(api.comicRankUrl(page, rank.value, audience.value)))
            check(result.list.isNotEmpty()) { "没有找到相关漫画" }
            return MangasPage(result.list.map { it.comic.toSManga(language) }, result.hasNext())
        }

        val url = api.comicListUrl(
            page = page,
            region = filters.firstInstance<RegionFilter>().value,
            theme = filters.firstInstanceOrNull<ThemeFilter>()?.value,
            freeType = filters.firstInstance<FreeTypeFilter>().value,
            ordering = filters.firstInstanceOrNull<SortFilter>()?.ordering ?: "-datetime_updated",
        )
        val result = load<ComicsListResult>(GET(url))
        check(result.list.isNotEmpty()) { "没有找到相关漫画(若此为异常，可尝试切换平台参数/切换域名/开启vpn)" }
        return MangasPage(result.list.map { it.toSManga(language) }, result.hasNext())
    }

    override fun accepts(url: HttpUrl): Boolean = api.accepts(url)

    override fun mangaPath(url: HttpUrl): String? = api.mangaPath(url.encodedPath)

    override fun getMangaUrl(manga: SManga): String = api.toComicUrl(api.url2comicPath(manga.url))

    override fun getChapterUrl(chapter: SChapter): String = api.toChapterUrl(api.url2comicPath(chapter.url))

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        initPreferences(screen.context, preferences, tokenProvider).forEach(screen::addPreference)
    }
}
