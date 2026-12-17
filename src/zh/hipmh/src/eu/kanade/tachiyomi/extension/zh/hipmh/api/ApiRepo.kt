package eu.kanade.tachiyomi.extension.zh.hipmh.api

import eu.kanade.tachiyomi.extension.zh.hipmh.PluginMetaData
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

object ApiRepo {
    val siteHost: String = PluginMetaData.BASE_URL.toHttpUrl().host
    const val POPULAR = "/popularity"
    const val RANDOM = "/random"
    const val RECENT = "/#recent"

    fun website(path: String, page: Int = 1): String =
        PluginMetaData.BASE_URL.toHttpUrl().newBuilder().apply {
            require(path.startsWith("/") && !path.startsWith("//")) { "無效的網站路徑" }
            encodedPath(path)
            if (page > 1) addQueryParameter("page", page.toString())
        }.build().toString()

    fun popular(page: Int): String = website(POPULAR, page)

    fun random(index: Int): String = "${PluginMetaData.BASE_URL}/works/go?m=$index"

    fun mangaPath(identity: String): String = "/works/$identity"

    fun sitePath(url: HttpUrl): String = url.encodedPath.removePrefix("/zh").ifEmpty { "/" }

    fun mangaPath(url: HttpUrl): String? = sitePath(url).removeSuffix("/")
        .takeIf { it.matches(Regex("/works/[A-Za-z0-9_-]+")) }

    fun chapterPath(hid: String): String = "/chapter/$hid"

    fun search(query: String, page: Int): String = api("/v1/search")
        .addQueryParameter("q", query)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("page_size", "20")
        .build().toString()

    fun catalogue(filters: Map<String, String>, sort: String, page: Int): String = api("/v1/mangas")
        .apply { filters.forEach { (key, value) -> addQueryParameter(key, value) } }
        .addQueryParameter("sort", sort)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("per_page", "18")
        .build().toString()

    fun latest(page: Int): String = catalogue(emptyMap(), "updated", page)

    fun chapters(mid: String, page: Int): String = api("/v1/manga/chapters")
        .addQueryParameter("mid", mid)
        .addQueryParameter("page", page.toString())
        .addQueryParameter("per_page", "50")
        .addQueryParameter("order", "desc")
        .build().toString()

    fun reader(chapterPath: String): String {
        require(chapterPath.startsWith("/chapter/") && !chapterPath.contains('?')) { "無效的章節連結" }
        return PluginMetaData.READER_URL.toHttpUrl().newBuilder().encodedPath(chapterPath).build().toString()
    }

    fun content(apiBase: String, hid: String): String {
        require(apiBase.trimEnd('/') == PluginMetaData.API_URL) { "閱讀 API 已變更，請更新擴充套件" }
        return api("/v2/chapter").addQueryParameter("hid", hid).build().toString()
    }

    fun cover(path: String?): String? = path?.takeIf { it.isNotBlank() }?.let {
        PluginMetaData.COVER_URL.toHttpUrl().resolve(it)?.takeIf { url -> url.isHttps }?.toString()
    }

    fun imageBase(base: String): HttpUrl = base.toHttpUrl().also {
        require(it.isHttps && it.host in PluginMetaData.imageHosts) { "圖片線路已變更，請更新擴充套件" }
    }

    fun image(base: HttpUrl, path: String): String {
        require(path.isNotBlank()) { "章節包含空白圖片連結" }
        val url = base.resolve(path) ?: error("無效的圖片連結")
        require(url.isHttps && url.host in PluginMetaData.imageHosts) { "章節包含不支援的圖片連結" }
        return url.toString()
    }

    private fun api(path: String): HttpUrl.Builder = PluginMetaData.API_URL.toHttpUrl().newBuilder().encodedPath(path)
}
