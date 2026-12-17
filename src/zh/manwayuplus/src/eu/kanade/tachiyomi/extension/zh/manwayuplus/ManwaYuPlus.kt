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
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nanosource.NanoSource
import nanosource.utils.firstInstance
import nanosource.utils.getPreferences
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

class ManwaYuPlus : NanoSource(), ConfigurableSource {
    override val id: Long = PluginMetaData.ID
    override val name: String = PluginMetaData.NAME
    override val baseUrl: String = PluginMetaData.BASE_URL
    override val lang: String = PluginMetaData.LANG

    private val preferences: SharedPreferences = getPreferences()
    private val actualHost: String get() = preferences.apiHost

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = this
        .followRedirects(false)
        .addInterceptor(ImageCDNInterceptor(preferences, actualHost))
        .addInterceptor(ApiRedirectInterceptor())
        .addNetworkInterceptor(ExtraCookieInterceptor())

    private val apiHeaders: Headers
        get() = headers.newBuilder()
            .set("Accept", "application/json")
            .set("Origin", actualHost)
            .set("Referer", ApiRepo.categoryReferrer(actualHost))
            .build()

    private fun categoryHeaders(typeId: Int): Headers =
        headers.newBuilder()
            .set("Accept", "*/*")
            .set("Authorization", "Bearer null")
            .set("X-Extra-Cookie", "route_idx=0; typeId=$typeId")
            .set("Content-Type", "application/json")
            .set("Origin", actualHost)
            .set("Referer", ApiRepo.categoryPage(actualHost))
            .set("X-Requested-With", "XMLHttpRequest")
            .build()

    override suspend fun popular(page: Int): MangasPage = category(page, SORT_POPULAR)

    override suspend fun latest(page: Int): MangasPage = category(page, SORT_NEW)

    override suspend fun search(page: Int, query: String, filters: FilterList): MangasPage {
        if (query.isNotBlank()) {
            return execute(GET(ApiRepo.search(actualHost, page, query), apiHeaders), ::searchParse)
        }
        return category(
            page = page,
            sort = filters.firstInstance<SortFilter>().selectedValue,
            themeSlug = filters.firstInstance<ThemeFilter>().selectedSlug,
            comic = ComicPayload(
                status = filters.firstInstance<StatusFilter>().selectedValue,
                level = filters.firstInstance<LevelFilter>().selectedValue,
                areaId = filters.firstInstance<AreaFilter>().selectedValue,
                typeId = filters.firstInstance<TypeFilter>().selectedValue,
            ),
        )
    }

    override suspend fun details(manga: SManga): SManga {
        val url = ApiRepo.detail(actualHost, manga.url.lastPathSegment())
        return execute(GET(url, apiHeaders)) { response ->
            response.parseData<DetailDto>().toSManga(preferences.ccOption).apply { this.url = manga.url }
        }
    }

    override suspend fun chapters(manga: SManga): List<SChapter> {
        val url = ApiRepo.chapters(actualHost, manga.url.lastPathSegment())
        val data = execute(GET(url, apiHeaders)) { it.parseData<ChaptersData>() }
        val option = preferences.ccOption
        return data.list.asReversed().map { it.toSChapter(option) }
    }

    override suspend fun pages(chapter: SChapter): List<Page> {
        val chapterId = chapter.url.lastPathSegment()
        val firstPage = fetchImages(chapterId)
        val images = firstPage.images.toMutableList()

        for (page in 2..(firstPage.pagination?.totalPages ?: 1)) {
            images += fetchImages(chapterId, page).images
        }

        return images.toPages()
    }

    override fun filters(): FilterList = manwaFilterList()

    override fun accepts(url: HttpUrl): Boolean = Preferences.siteMirrors.accepts(url)

    override fun mangaPath(url: HttpUrl): String? = ApiRepo.mangaPath(url)

    override fun getMangaUrl(manga: SManga): String = ApiRepo.website(actualHost, manga.url)

    override fun getChapterUrl(chapter: SChapter): String = ApiRepo.website(actualHost, chapter.url)

    private suspend fun category(
        page: Int,
        sort: Int,
        themeSlug: String = "",
        comic: ComicPayload = ComicPayload(),
    ): MangasPage {
        val payload = CategoryPayload(
            page = PagePayload(page),
            sort = sort,
            comic = comic,
        )
        val request = POST(
            url = ApiRepo.category(actualHost, themeSlug),
            headers = categoryHeaders(comic.typeId),
            body = CATEGORY_PAYLOAD_JSON.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE),
        )
        val data = execute(request) { it.parseData<CategoryData>() }
        val option = preferences.ccOption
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
        return execute(request) { it.parseData<ImagesData>() }
    }

    private fun String.lastPathSegment(): String = trimEnd('/').substringAfterLast('/')

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        Preferences.initPreferences(screen.context).forEach(screen::addPreference)
    }

    private companion object {
        val CATEGORY_PAYLOAD_JSON = Json { encodeDefaults = true }
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val SORT_NEW = 0
        const val SORT_POPULAR = 3
    }
}
