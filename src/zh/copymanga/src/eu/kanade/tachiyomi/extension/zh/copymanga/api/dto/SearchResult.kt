package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.extension.zh.copymanga.CCOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.language.translate
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SearchResult(
    val list: List<SearchComic>,
    val total: Int,
    val limit: Int,
    val offset: Int,
) {
    fun hasNext(): Boolean = list.isNotEmpty() && offset + limit < total
}

@Serializable
data class SearchComic(
    val name: String,
    val alias: String? = null,
    @SerialName("path_word") val pathWord: String,
    val cover: String,
    val ban: Int? = null,
    val author: List<SearchComicAuthorVO>,
    val popular: Int,
) {
    fun toSManga(language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(name, language)
        author = this@SearchComic.author.joinToString { translate(it.name, language) }
        description = ""
        genre = ""
        status = SManga.UNKNOWN
        thumbnail_url = cover
        initialized = false
    }
}

@Serializable
data class SearchComicAuthorVO(
    val alias: String?,
    val name: String,
    @SerialName("path_word") val pathWord: String,
)
