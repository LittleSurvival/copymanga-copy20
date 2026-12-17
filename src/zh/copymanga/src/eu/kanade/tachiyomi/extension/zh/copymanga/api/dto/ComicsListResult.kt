package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.extension.zh.copymanga.CCOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.language.translate
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ComicsListResult(
    val total: Int,
    val list: List<ComicSummary>,
    val limit: Int,
    val offset: Int,
) {
    // /comics can still return one book at offset == total, unlike /recs, /ranks and /search/comic.
    fun hasNext(): Boolean = list.isNotEmpty() && offset + limit <= total
}

@Serializable
data class ComicSummary(
    val name: String,
    @SerialName("path_word") val pathWord: String,
    @SerialName("free_type") val freeType: FreeType? = null,
    val females: List<@Contextual JsonElement> = emptyList(),
    val males: List<@Contextual JsonElement> = emptyList(),
    val author: List<AuthorInfo>,
    val theme: List<ThemeInfo> = emptyList(),
    val cover: String,
    val popular: Int,
    @SerialName("datetime_updated") val datetimeUpdated: String? = null,
) {
    fun toSManga(language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(name, language)
        author = this@ComicSummary.author.joinToString { translate(it.name, language) }
        description = ""
        genre = ""
        status = SManga.UNKNOWN
        thumbnail_url = cover
        initialized = false
    }
}

@Serializable
data class FreeType(
    val display: String,
    val value: Int,
)

@Serializable
data class AuthorInfo(
    val name: String,
    @SerialName("path_word") val pathWord: String,
)

@Serializable
data class ThemeInfo(
    val name: String,
    @SerialName("path_word") val pathWord: String,
)
