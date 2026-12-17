package eu.kanade.tachiyomi.extension.zh.vomicmh.api

import eu.kanade.tachiyomi.extension.zh.vomicmh.PluginMetaData
import eu.kanade.tachiyomi.extension.zh.vomicmh.ResolutionOption
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.net.URLEncoder

object ApiRepo {
    private const val API_DOMAIN = "http://${PluginMetaData.API_HOST}/pics"
    private const val LIST = "getCartoonList"
    private const val RANKS = "getCartoonByRank"
    private const val DETAILS = "getCartoonInfoV1"
    const val LOGIN_URL = "$API_DOMAIN/login"
    const val THEME_URL = "$API_DOMAIN/c/getCatList"
    const val LIST_LIMIT = 12
    const val RANK_LIMIT = 20
    const val SEARCH_LIMIT = 10

    fun popularMangaUrl(page: Int, limit: Int = LIST_LIMIT): String =
        comicsListUrl("0", page, limit, "hot_value", "", "全部")

    fun chapterCommentUrl(objId: String, chapterId: String, page: Int = 1, limit: Int = 30): String =
        endpoint("getCommentList_v1")
            .addQueryParameter("obj_id", objId)
            .addQueryParameter("page", page.toString())
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("top_id", "0")
            .addQueryParameter("score", "0")
            .addQueryParameter("obj_type", "cartoon")
            .addQueryParameter("sort", "hot")
            .addQueryParameter("chapter_id", chapterId)
            .build().toString()

    fun comicsListUrl(
        catId: String,
        page: Int,
        limit: Int = LIST_LIMIT,
        sort: String,
        process: String,
        creativity: String,
    ): String = endpoint(LIST)
        .addQueryParameter("cat_id", catId)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("limit", limit.toString())
        .addQueryParameter("sort", sort)
        .addQueryParameter("sex", "")
        .addQueryParameter("process", process)
        .addQueryParameter("creativity", creativity)
        .build().toString()

    fun contentUrl(cId: String): String = endpoint("getChapterInfo")
        .addQueryParameter("c_id", cId)
        .addQueryParameter("clarity", "gq")
        .build().toString()

    fun comicDetailUrl(cardId: String): String = endpoint(DETAILS)
        .addQueryParameter("car_id", cardId)
        .addQueryParameter("comment_id", null)
        .build().toString()

    fun latestUpdateUrl(page: Int, limit: Int = LIST_LIMIT): String =
        comicsListUrl("0", page, limit, "process_at", "", "全部")

    fun ranksUrl(rankId: String, page: Int, limit: Int = RANK_LIMIT): String = endpoint(RANKS)
        .addQueryParameter("rank_id", rankId)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("limit", limit.toString())
        .build().toString()

    fun searchComicUrl(keyword: String, page: Int, limit: Int = SEARCH_LIMIT): String = endpoint(LIST)
        .addEncodedQueryParameter("keyword", URLEncoder.encode(keyword, Charsets.UTF_8.name()))
        .addQueryParameter("page", page.toString())
        .addQueryParameter("limit", limit.toString())
        .build().toString()

    fun isDetail(url: HttpUrl): Boolean = url.pathSegments.last() == DETAILS

    fun website(path: String): String = "${PluginMetaData.BASE_URL}$path"

    fun accepts(url: HttpUrl): Boolean =
        url.host == PluginMetaData.BASE_URL.toHttpUrl().host && url.port == HttpUrl.defaultPort(url.scheme)

    fun mangaPath(path: String): String? {
        if (!path.startsWith("/detail/")) return null
        val id = path.removeSuffix("/").removePrefix("/detail/").toIntOrNull() ?: return null
        return if (id > 0) comicPath(id) else null
    }

    fun comicPath(id: Int): String = "detail/$id"

    fun chapterPath(carId: Int, id: Int): String = "chapter/$carId/$id"

    // Preserve the signed part of the URL byte-for-byte.
    fun switchImageQuality(currentUrl: String, resolution: ResolutionOption): String =
        currentUrl.substringBefore("&imageMogr2") + "&" + resolution.imageSuffix

    private fun endpoint(name: String): HttpUrl.Builder = "$API_DOMAIN/c/$name".toHttpUrl().newBuilder()
}

fun SManga.toId(): String = url.substringAfterLast('/')

fun SChapter.toId(): String = url.substringAfterLast('/')
