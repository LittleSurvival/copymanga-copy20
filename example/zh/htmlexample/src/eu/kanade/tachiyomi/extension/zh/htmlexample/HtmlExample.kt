package eu.kanade.tachiyomi.extension.zh.htmlexample

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.htmlexample.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.htmlexample.interceptor.DemoInterceptor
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
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

class HtmlExample : HttpSource(), ConfigurableSource {
    override val lang: String = "zh"
    override val name: String = "HTML Demo"
    override val id: Long = 4835590953904973601L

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
            HtmlParser.listing(response.body.string(), baseUrl)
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
        return client.newCall(GET(getMangaUrl(manga), headers)).awaitSuccess().use { response ->
            val detail = Jsoup.parse(response.body.string(), baseUrl)
            SMangaUpdate(
                if (fetchDetails) HtmlParser.details(detail, baseUrl) else manga,
                if (fetchChapters) HtmlParser.chapters(detail, baseUrl) else chapters,
            )
        }
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> =
        client.newCall(GET(api.reader(chapter.url, preferences.quality), headers)).awaitSuccess().use { response ->
            HtmlParser.pages(Jsoup.parse(response.body.string(), baseUrl), baseUrl)
        }

    override fun getMangaUrl(manga: SManga): String = api.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = api.website(chapter.url)
}
