package eu.kanade.tachiyomi.extension.zh.manwayuplus

import android.content.SharedPreferences
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.apiHost
import eu.kanade.tachiyomi.extension.zh.manwayuplus.Preferences.ccOption
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.CategoryData
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.CategoryPayload
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.ChaptersData
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.ComicPayload
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.DetailDto
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.ImagesData
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.PagePayload
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.SearchData
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto.toPages
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.parseData
import eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor.ApiRedirectInterceptor
import eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor.ExtraCookieInterceptor
import eu.kanade.tachiyomi.extension.zh.manwayuplus.interceptor.ImageCDNInterceptor
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.POST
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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.concurrent.TimeUnit

class ManwaYuPlus : HttpSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.NAME
    override val baseUrl: String = PluginMetaData.BASE_URL
    override val lang: String = PluginMetaData.LANG
    override val supportsLatest: Boolean = true

    private val preferences: SharedPreferences = getPreferences()
    private val actualHost: String get() = preferences.apiHost

    override val client: OkHttpClient = network.client.newBuilder()
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .addInterceptor(ImageCDNInterceptor(preferences, actualHost))
        .addInterceptor(ApiRedirectInterceptor())
        .addNetworkInterceptor(ExtraCookieInterceptor())
        .build()

    private val apiHeaders: Headers
        get() = headers.newBuilder()
            .set("Accept", "application/json")
            .set("Origin", actualHost)
            .set("Referer", ApiRepo.categoryReferrer(actualHost))
            .build()

    private val categoryHeaders: (Int) -> Headers = { typeId ->
        headers.newBuilder()
            .set("Accept", "*/*")
            .set("Authorization", "Bearer null")
            .set("X-Extra-Cookie", "route_idx=0; typeId=$typeId")
            .set("Content-Type", "application/json")
            .set("Origin", actualHost)
            .set("Referer", ApiRepo.categoryPage(actualHost))
            .set("X-Requested-With", "XMLHttpRequest")
            .build()
    }

    private fun popularMangaRequest(page: Int): Request = categoryRequest(
        page = page,
        sort = SORT_POPULAR,
    )

    private fun popularMangaParse(response: Response): MangasPage = categoryParse(response)

    override suspend fun getPopularManga(page: Int): MangasPage =
        client.newCall(popularMangaRequest(page)).awaitSuccess().use { popularMangaParse(it) }

    private fun latestUpdatesRequest(page: Int): Request = categoryRequest(
        page = page,
        sort = SORT_NEW,
    )

    private fun latestUpdatesParse(response: Response): MangasPage = categoryParse(response)

    override suspend fun getLatestUpdates(page: Int): MangasPage =
        client.newCall(latestUpdatesRequest(page)).awaitSuccess().use { latestUpdatesParse(it) }

    private fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request {
        if (query.isNotBlank()) {
            return GET(ApiRepo.search(actualHost, page, query), apiHeaders)
        }

        val level = filters.firstInstance<LevelFilter>()
        val type = filters.firstInstance<TypeFilter>()
        val theme = filters.firstInstance<ThemeFilter>()
        val area = filters.firstInstance<AreaFilter>()
        val status = filters.firstInstance<StatusFilter>()
        val sort = filters.firstInstance<SortFilter>()

        return categoryRequest(
            page = page,
            sort = sort.selectedValue,
            themeSlug = theme.selectedSlug,
            comic = ComicPayload(
                status = status.selectedValue,
                level = level.selectedValue,
                areaId = area.selectedValue,
                typeId = type.selectedValue,
            ),
        )
    }

    private fun searchMangaParse(response: Response): MangasPage =
        if (ApiRepo.isSearch(response.request.url)) searchParse(response) else categoryParse(response)

    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        client.newCall(searchMangaRequest(page, query, filters.ifEmpty { getFilterList() })).awaitSuccess().use {
            searchMangaParse(it)
        }

    private fun mangaDetailsRequest(manga: SManga): Request = GET(
        ApiRepo.detail(actualHost, manga.url.lastPathSegment()),
        apiHeaders,
    )

    private fun mangaDetailsParse(response: Response): SManga =
        response.parseData<DetailDto>().toSManga(preferences.ccOption)

    private fun chapterListRequest(manga: SManga): Request = GET(
        ApiRepo.chapters(actualHost, manga.url.lastPathSegment()),
        apiHeaders,
    )

    private fun chapterListParse(response: Response): List<SChapter> {
        val option = preferences.ccOption
        return response.parseData<ChaptersData>().list.asReversed().map { it.toSChapter(option) }
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate = coroutineScope {
        val details = async {
            if (fetchDetails) {
                client.newCall(mangaDetailsRequest(manga)).awaitSuccess().use { response ->
                    mangaDetailsParse(response).apply { url = manga.url }
                }
            } else {
                manga
            }
        }
        val updatedChapters = async {
            if (fetchChapters) {
                client.newCall(chapterListRequest(manga)).awaitSuccess().use { chapterListParse(it) }
            } else {
                chapters
            }
        }
        SMangaUpdate(details.await(), updatedChapters.await())
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val chapterId = chapter.url.lastPathSegment()
        val firstPage = fetchImages(chapterId)
        val images = firstPage.images.toMutableList()

        for (page in 2..(firstPage.pagination?.totalPages ?: 1)) {
            images += fetchImages(chapterId, page).images
        }

        return images.toPages()
    }

    override fun getFilterList(): FilterList = manwaFilterList()

    override fun getMangaUrl(manga: SManga): String = ApiRepo.website(actualHost, manga.url)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.website(actualHost, chapter.url)

    private fun categoryRequest(
        page: Int,
        sort: Int,
        themeSlug: String = "",
        comic: ComicPayload = ComicPayload(),
    ): Request {
        val payload = CategoryPayload(
            page = PagePayload(page),
            sort = sort,
            comic = comic,
        )
        return POST(
            url = ApiRepo.category(actualHost, themeSlug),
            headers = categoryHeaders(comic.typeId),
            body = CATEGORY_PAYLOAD_JSON.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE),
        ).newBuilder()
            .tag(RequestContext::class.java, RequestContext(page))
            .build()
    }

    private fun categoryParse(response: Response): MangasPage {
        val data = response.parseData<CategoryData>()
        val option = preferences.ccOption
        val page = response.request.tag(RequestContext::class.java)?.page ?: 1
        return MangasPage(
            mangas = data.list.map { it.toSManga(option) },
            hasNextPage = page * ApiRepo.PAGE_SIZE < data.total,
        )
    }

    private fun searchParse(response: Response): MangasPage {
        val data = response.parseData<SearchData>()
        val option = preferences.ccOption
        val page = response.request.url.queryParameter("page")?.toIntOrNull() ?: 1
        return MangasPage(
            mangas = data.list.map { it.toSManga(option) },
            hasNextPage = page * ApiRepo.SEARCH_PAGE_SIZE < data.total,
        )
    }

    private suspend fun fetchImages(chapterId: String, page: Int = 1): ImagesData {
        val request = GET(ApiRepo.images(actualHost, chapterId, page), apiHeaders)
        return client.newCall(request).awaitSuccess().use { it.parseData<ImagesData>() }
    }

    private fun String.lastPathSegment(): String = trimEnd('/').substringAfterLast('/')

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        Preferences.initPreferences(screen.context).forEach(screen::addPreference)
    }

    private data class RequestContext(val page: Int)

    private companion object {
        val CATEGORY_PAYLOAD_JSON = Json { encodeDefaults = true }
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val SORT_NEW = 0
        const val SORT_POPULAR = 3
    }
}
