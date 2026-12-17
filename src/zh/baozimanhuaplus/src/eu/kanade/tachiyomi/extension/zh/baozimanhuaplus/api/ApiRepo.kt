package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.ImageCDNDomainOption
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.PluginMetaData
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

internal object ApiRepo {
    private const val CATALOGUE_PATH = "/api/bzmhq/amp_comic_list"
    private const val SEARCH_PATH = "/search"
    private const val READER_PREFIX = "/baozimhapp"

    fun latestUpdateLink(baseUrl: String): String = "$baseUrl/list/new"

    fun pageListLink(baseUrl: String, chapter: SChapter): String = "$baseUrl${chapter.url}"

    fun isPageListLink(url: HttpUrl): Boolean =
        url.encodedPath.removePrefix(READER_PREFIX).startsWith("/comic/chapter/")

    fun detailLink(baseUrl: String, manga: SManga): String = "$baseUrl${manga.url}"

    fun mangaPath(url: HttpUrl): String? = url.encodedPath.removeSuffix("/")
        .takeIf { it.matches(Regex("/comic/[A-Za-z0-9_-]+")) }

    fun searchLink(baseUrl: String, query: String): HttpUrl = "$baseUrl$SEARCH_PATH".toHttpUrl().newBuilder()
        .addQueryParameter("q", query)
        .build()

    fun popularManga(baseUrl: String, page: Int): String = comicList(
        baseUrl = baseUrl,
        page = page,
        type = "all",
        region = "all",
        state = "all",
        filter = "*",
    )

    fun comicList(
        baseUrl: String,
        page: Int,
        type: String,
        region: String,
        state: String,
        filter: String,
    ): String = "$baseUrl$CATALOGUE_PATH".toHttpUrl()
        .newBuilder()
        .addQueryParameter("type", type)
        .addQueryParameter("region", region)
        .addQueryParameter("state", state)
        .addQueryParameter("filter", filter)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("limit", "36")
        .addQueryParameter("language", "tw")
        .addQueryParameter("__amp_source_origin", baseUrl)
        .build().toString()

    // The public directory links to /user/page_direct. The reader uses stable chapter paths.
    fun formatToQuickHttpPage(url: String): String {
        val http = "${PluginMetaData.SITE_URL}$url".toHttpUrl()
        val comicId = http.queryParameter("comic_id") ?: return url
        val section = http.queryParameter("section_slot") ?: return url
        val chapter = http.queryParameter("chapter_slot") ?: return url
        return "/comic/chapter/$comicId/${section}_$chapter.html"
    }

    fun reader(url: HttpUrl, host: String): HttpUrl {
        val path = url.encodedPath.removeSuffix(PluginMetaData.LAST_CHAPTER_MARK).removePrefix(READER_PREFIX)
        return url.newBuilder().host(host).encodedPath("$READER_PREFIX$path").build()
    }

    fun isSearch(url: HttpUrl): Boolean = url.encodedPath == SEARCH_PATH && url.queryParameter("q") != null

    fun isCatalogue(url: HttpUrl): Boolean = url.encodedPath == CATALOGUE_PATH

    fun comicPath(comicId: String): String = "/comic/$comicId"

    fun cover(path: String): String = "https://${ImageCDNDomainOption.STATIC_TW_BAOZIMH.entryKey}/cover/$path"
}
