package eu.kanade.tachiyomi.extension.all.restexample.api

import eu.kanade.tachiyomi.extension.all.restexample.SITE
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

internal class ApiRepo(lang: String) {
    val baseUrl: String = "$SITE/$lang"

    private val dataUrl = "$baseUrl/api/v1"

    fun details(path: String): String = dataUrl + checked(path)

    fun books(
        page: Int,
        sort: String,
        genre: String? = null,
        query: String = "",
    ): String = dataUrl.toHttpUrl().newBuilder()
        .addPathSegment("books")
        .addQueryParameter("sort", sort)
        .addQueryParameter("page", page.toString())
        .apply {
            if (genre != null) addQueryParameter("genre", genre)
            if (query.isNotBlank()) addQueryParameter("q", query.trim())
        }
        .build()
        .toString()

    fun reader(path: String, quality: String): String =
        details(path).toHttpUrl().newBuilder().addQueryParameter("quality", quality).build().toString()

    fun mangaPath(url: HttpUrl): String? {
        val path = url.encodedPath.removeSuffix("/")
        val prefix = baseUrl.toHttpUrl().encodedPath
        if (!path.startsWith("$prefix/")) return null
        return path.removePrefix(prefix).takeIf { it.matches(Regex("/comic/[0-9]+")) }
    }

    fun website(path: String): String = baseUrl + checked(path)

    private fun checked(path: String): String {
        require(path.matches(Regex("/comic/[0-9]+(/chapter/[0-9]+)?")))
        return path
    }
}
