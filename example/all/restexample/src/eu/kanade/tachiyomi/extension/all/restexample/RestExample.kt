package eu.kanade.tachiyomi.extension.all.restexample

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.all.restexample.api.ApiRepo
import eu.kanade.tachiyomi.extension.all.restexample.api.ApiResponse
import eu.kanade.tachiyomi.extension.all.restexample.api.dto.Catalogue
import eu.kanade.tachiyomi.extension.all.restexample.api.dto.ChapterContent
import eu.kanade.tachiyomi.extension.all.restexample.api.dto.ComicDetail
import eu.kanade.tachiyomi.extension.all.restexample.interceptor.DemoInterceptor
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import nanosource.NanoSource
import nanosource.utils.firstInstanceOrNull
import nanosource.utils.getPreferences
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

class RestExample(
    override val lang: String,
    override val name: String,
    override val id: Long,
) : NanoSource(), ConfigurableSource {
    private val preferences = getPreferences()
    private val api = ApiRepo(lang)
    override val baseUrl: String = api.baseUrl

    // The demo serves responses locally. Remove this interceptor for a real website.
    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder =
        addInterceptor(DemoInterceptor())

    override fun setupPreferenceScreen(screen: PreferenceScreen) = screen.addReaderSettings(lang)

    override suspend fun popular(page: Int): MangasPage = loadBooks(api.books(page, sort = "views"))

    override suspend fun latest(page: Int): MangasPage = loadBooks(api.books(page, sort = "updated"))

    private suspend fun loadBooks(url: String): MangasPage =
        getJson<ApiResponse<Catalogue>>(url).result().toMangasPage()

    override fun filters(): FilterList = FilterList(
        GenreFilter(lang),
        SortFilter(lang),
    )

    override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage {
        val genre = filters.firstInstanceOrNull<GenreFilter>()?.value
        val sort = filters.firstInstanceOrNull<SortFilter>()?.value ?: "views"
        return loadBooks(api.books(page, sort, genre, query))
    }

    override fun mangaPath(url: HttpUrl): String? = api.mangaPath(url)

    private suspend fun comic(manga: SManga): ComicDetail =
        sharedJson<ApiResponse<ComicDetail>>(api.details(manga.url)).result()

    override suspend fun details(manga: SManga): SManga = comic(manga).toSManga()

    override suspend fun chapters(manga: SManga): List<SChapter> = comic(manga).toChapters()

    override suspend fun pages(chapter: SChapter): List<Page> =
        getJson<ApiResponse<ChapterContent>>(api.reader(chapter.url, preferences.quality)).result().toPages(baseUrl)

    override fun getMangaUrl(manga: SManga): String = api.website(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = api.website(chapter.url)
}
