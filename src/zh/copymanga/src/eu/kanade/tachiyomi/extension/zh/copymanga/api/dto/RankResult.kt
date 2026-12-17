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
data class RankResult(
    val list: List<ListItem>,
    val total: Int,
    val limit: Int,
    val offset: Int,
) {
    fun hasNext(): Boolean = list.isNotEmpty() && offset + limit < total
}

@Serializable
data class ListItem(
    val sort: Int,
    @SerialName("sort_last") val sortLast: Int,
    @SerialName("rise_sort") val riseSort: Int,
    @SerialName("rise_num") val riseNum: Int,
    @SerialName("date_type") val dateType: Int,
    val popular: Int,
    val comic: ComicInfo,
)

@Serializable
data class ComicInfo(
    val name: String,
    @SerialName("path_word") val pathWord: String,
    val females: List<@Contextual JsonElement>,
    val males: List<@Contextual JsonElement>,
    val author: List<AuthorInfo>,
    val theme: List<@Contextual ThemeInfo>,
    val cover: String,
    val popular: Int,
) {
    fun toSManga(language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(name, language)
        author = this@ComicInfo.author.joinToString { translate(it.name, language) }
        description = ""
        genre = ""
        status = SManga.UNKNOWN
        thumbnail_url = cover
        initialized = false
    }
}
