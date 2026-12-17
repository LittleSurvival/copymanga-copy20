package eu.kanade.tachiyomi.extension.zh.manwayuplus.api

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

object ApiRepo {
    private const val SEARCH_PATH = "api/search"
    const val PAGE_SIZE = 36
    const val SEARCH_PAGE_SIZE = 20

    fun category(apiBaseUrl: String, themeSlug: String): String = apiBaseUrl.toHttpUrl()
        .newBuilder()
        .addPathSegments("api/cate")
        .apply {
            if (themeSlug.isNotBlank()) addPathSegment(themeSlug)
        }
        .build()
        .toString()

    fun detail(baseUrl: String, comicId: String): String = baseUrl.toHttpUrl()
        .newBuilder()
        .addPathSegments("api/comic")
        .addPathSegment(comicId)
        .addPathSegment("")
        .build()
        .toString()

    fun chapters(baseUrl: String, comicId: String): String = baseUrl.toHttpUrl()
        .newBuilder()
        .addPathSegments("api/comic")
        .addPathSegment(comicId)
        .addPathSegment("chapters")
        .build()
        .toString()

    fun images(baseUrl: String, chapterId: String, page: Int = 1): String = baseUrl.toHttpUrl()
        .newBuilder()
        .addPathSegments("api/comic/image")
        .addPathSegment(chapterId)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("page_size", IMAGE_PAGE_SIZE.toString())
        .build()
        .toString()

    fun search(baseUrl: String, page: Int, keyword: String): String = baseUrl.toHttpUrl()
        .newBuilder()
        .addPathSegments(SEARCH_PATH)
        .addQueryParameter("type", "mh")
        .addQueryParameter("page", page.toString())
        .addQueryParameter("pageSize", SEARCH_PAGE_SIZE.toString())
        .addQueryParameter("keyword", keyword)
        .build()
        .toString()

    fun website(baseUrl: String, path: String): String = "$baseUrl$path"

    fun comicPath(id: Int): String = "/comic/$id"

    fun mangaPath(url: HttpUrl): String? {
        val path = url.encodedPath.removeSuffix("/")
        val id = path.substringAfterLast('/').toIntOrNull() ?: return null
        return comicPath(id).takeIf { id > 0 && it == path }
    }

    fun chapterPath(comicId: Int, id: Int): String = "${comicPath(comicId)}/$id"

    fun categoryReferrer(baseUrl: String): String = "$baseUrl/cate/"

    fun categoryPage(baseUrl: String): String = "$baseUrl/cate?page=1"

    fun baseScript(baseUrl: String): String = "$baseUrl/static/assets/js/base.js"

    private const val IMAGE_PAGE_SIZE = 9999
}
