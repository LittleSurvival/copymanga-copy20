package eu.kanade.tachiyomi.extension.zh.restexample

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.restexample.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.restexample.api.dto.Catalogue
import eu.kanade.tachiyomi.extension.zh.restexample.api.dto.ChapterContent
import eu.kanade.tachiyomi.extension.zh.restexample.api.dto.ComicDetail
import eu.kanade.tachiyomi.extension.zh.restexample.api.parseResult
import eu.kanade.tachiyomi.extension.zh.restexample.interceptor.DemoInterceptor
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
import keiyoushi.utils.getPreferences
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class RestExample : HttpSource(), ConfigurableSource {
    override val lang: String = "zh"
    override val name: String = "REST Demo"
    override val id: Long = 2701297617106775339L

    private val preferences = getPreferences()
    private val api = ApiRepo(lang)
    override val baseUrl: String = api.baseUrl

    // Only this demo supplies its own responses. A live source uses the site's server.
    override val client: OkHttpClient = network.client.newBuilder()
        .callTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(DemoInterceptor())
        .build()

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addReaderSettings(lang)

    override val supportsLatest: Boolean = true

    override suspend fun getPopularManga(page: Int): MangasPage =
        loadBooks(api.books(page, sort = "views"))

    override suspend fun getLatestUpdates(page: Int): MangasPage =
        loadBooks(api.books(page, sort = "updated"))

    private suspend fun loadBooks(url: String): MangasPage =
        client.newCall(GET(url, headers)).awaitSuccess().use { response ->
            response.parseResult<Catalogue>().toMangasPage()
        }

    override fun getFilterList(): FilterList = FilterList(
        GenreFilter(lang),
        SortFilter(lang),
    )

    override suspend fun getSearchManga(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
        val genre = filters.filterIsInstance<GenreFilter>().firstOrNull()?.value
        val sort = filters.filterIsInstance<SortFilter>().firstOrNull()?.value ?: "views"
        return loadBooks(api.books(page, sort, genre, query))
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        if (!fetchDetails && !fetchChapters) return SMangaUpdate(manga, chapters)
        return client.newCall(GET(api.details(manga.url), headers)).awaitSuccess().use { response ->
            val detail = response.parseResult<ComicDetail>()
            SMangaUpdate(
                if (fetchDetails) detail.toSManga() else manga,
                if (fetchChapters) detail.toChapters() else chapters,
            )
        }
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> =
        client.newCall(GET(api.reader(chapter.url, preferences.quality), headers)).awaitSuccess().use { response ->
            response.parseResult<ChapterContent>().toPages(baseUrl)
        }

    override fun getMangaUrl(manga: SManga): String = api.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = api.website(chapter.url)
}
