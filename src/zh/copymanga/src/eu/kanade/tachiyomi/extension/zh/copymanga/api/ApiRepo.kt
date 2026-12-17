package eu.kanade.tachiyomi.extension.zh.copymanga.api

import android.content.SharedPreferences
import eu.kanade.tachiyomi.extension.zh.copymanga.ApiDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.WebViewDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.apiDomain
import eu.kanade.tachiyomi.extension.zh.copymanga.getHttpApiDomain
import eu.kanade.tachiyomi.extension.zh.copymanga.getHttpChapterCommentApiDomain
import eu.kanade.tachiyomi.extension.zh.copymanga.getHttpWebViewDomain
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class ApiRepo(private val preferences: SharedPreferences) {
    private val apiUrl: String get() = preferences.getHttpApiDomain() + API_PATH

    // Both path forms exist in libraries saved by previous versions.
    fun url2comicPath(comicUrl: String): String =
        comicUrl.substringAfter("/comic/").substringAfter("/comic2/")

    fun accepts(url: HttpUrl): Boolean {
        // WebView and API mirrors are independent. Only the work slug goes to the selected API.
        val mirror = WebViewDomainOption.values().any { it != WebViewDomainOption.CUSTOM && it.entryKey == url.host }
        if (mirror) return url.port == HttpUrl.defaultPort(url.scheme)
        val site = preferences.getHttpWebViewDomain().toHttpUrlOrNull() ?: return false
        return url.scheme == site.scheme && url.host == site.host && url.port == site.port
    }

    fun mangaPath(path: String): String? = comicLink.matchEntire(path)?.groupValues?.get(1)?.let(::comicPath)

    fun commentUrl2comicId(commentUrl: String): String = commentUrl.substringAfter("comicId=")

    fun fixChapterId(chapterId: String): String {
        val path = chapterId.removePrefix("/comic/")
        // HotManga returns 404 for chapter2.
        return if (ApiDomainOption.isHotManga(preferences.apiDomain)) path else path.replace("/chapter/", "/chapter2/")
    }

    fun loginURL(domain: String): String = "https://$domain$API_PATH/login"

    fun tagList(): HttpUrl? = "$apiUrl/theme/comic/count?limit=100".toHttpUrlOrNull()

    fun newestPageUrl(page: Int): String = "$apiUrl$NEWEST?${pagination(page)}"

    fun updatedPageUrl(page: Int): String = "$apiUrl$COMICS?${pagination(page)}&ordering=-datetime_updated"

    fun recommendPageUrl(page: Int): String = "$apiUrl/recs?pos=3200102&${pagination(page)}"

    fun searchUrl(page: Int, query: String, type: String): HttpUrl =
        "$apiUrl$SEARCH?${pagination(page)}".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("q_type", type)
            .addQueryParameter("_update", "true")
            .build()

    fun comicListUrl(
        page: Int,
        region: String?,
        theme: String?,
        freeType: String?,
        ordering: String,
    ): HttpUrl = "$apiUrl$COMICS?${pagination(page)}".toHttpUrl().newBuilder()
        .apply {
            if (!region.isNullOrEmpty()) addQueryParameter("top", region)
            if (!theme.isNullOrEmpty()) addQueryParameter("theme", theme)
            if (!freeType.isNullOrEmpty()) addQueryParameter("free_type", freeType)
        }
        .addQueryParameter("ordering", ordering)
        .addQueryParameter("_update", "true")
        .build()

    fun comicRankUrl(page: Int, rank: String, audience: String): HttpUrl =
        "$apiUrl$RANKS?type=1&${pagination(page)}".toHttpUrl().newBuilder()
            .addQueryParameter("date_type", rank)
            .addQueryParameter("audience_type", audience)
            .addQueryParameter("_update", "true")
            .build()

    fun comicDetailUrl(comicPath: String): String = "$apiUrl/comic2/$comicPath"

    fun chapterListUrl(comicPath: String, group: String, offset: Int): String =
        "$apiUrl/comic/$comicPath/group/$group/chapters?limit=$CHAPTER_LIMIT&offset=$offset&_update=true"

    fun chapterContentDetailUrl(chapterId: String): String = "$apiUrl/comic/$chapterId"

    fun mangaCommentUrl(comicId: String, limit: Int = 9999, offset: Int = 0): String {
        val current = apiUrl
        val host = if (ApiDomainOption.isHotManga(current)) "https://${ApiDomainOption.DEFAULT}$API_PATH" else current
        return "$host/comments?comic_id=$comicId&limit=$limit&offset=$offset"
    }

    fun chapterCommentUrl(chapterId: String, offset: Int): String =
        "${preferences.getHttpChapterCommentApiDomain()}$API_PATH/roasts?limit=20&offset=$offset&chapter_id=$chapterId"

    fun memberCollectUrl(page: Int): HttpUrl =
        "$apiUrl$COLLECTION?${pagination(page)}&ordering=-datetime_modifier&_update=true".toHttpUrl()

    fun toComicUrl(comicId: String): String = "${preferences.getHttpWebViewDomain()}${comicPath(comicId)}"

    fun toChapterUrl(chapterUrl: String): String = "${preferences.getHttpWebViewDomain()}/comic/$chapterUrl"

    fun webLoginUrl(): String = "${preferences.getHttpWebViewDomain()}/h5"

    private fun pagination(page: Int): String = "limit=$PAGE_SIZE&offset=${(page - 1) * PAGE_SIZE}"

    companion object {
        private const val API_PATH = "/api/v3"
        private const val PAGE_SIZE = 21
        const val CHAPTER_LIMIT = 100
        private const val NEWEST = "/update/newest"
        private const val COMICS = "/comics"
        private const val SEARCH = "/search/comic"
        private const val RANKS = "/ranks"
        const val COLLECTION = "/member/collect/comics"
        const val CONFIG = "/system/config/2020/1"
        const val USER_AGENTS = "https://keiyoushi.github.io/user-agents/user-agents.json"

        private val comicLink = Regex("/comic2?/([A-Za-z0-9_-]+)/?")
        private val imageResolution = Regex("\\d+(?=x\\.(?:jpg|webp)$)")

        fun comicPath(pathWord: String): String = "/comic/$pathWord"

        fun chapterPath(pathWord: String, uuid: String): String = "$pathWord/chapter/$uuid"

        fun commentPath(comicId: String): String = "commentList?comicId=$comicId"

        fun collectionIcon(isCopy: Boolean): String {
            val icon = if (isCopy) "free.ico" else "favicon.ico"
            return "https://hi77-overseas.mangafuna.xyz/static/$icon"
        }

        fun imageUrl(imageUrl: String, resolution: String): String =
            imageUrl.replaceFirst(imageResolution, resolution)
    }
}
