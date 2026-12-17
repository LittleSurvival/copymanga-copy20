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
data class RecommendResult(
    val total: Int,
    val limit: Int,
    val offset: Int,
    val list: List<Recommendation>,
) {
    fun hasNext(): Boolean = list.isNotEmpty() && offset + limit < total
}

@Serializable
data class Recommendation(
    val type: Int,
    val comic: RecommendComic,
)

@Serializable
data class RecommendComic(
    val name: String,
    val females: List<@Contextual JsonElement> = emptyList(),
    val males: List<@Contextual JsonElement> = emptyList(),
    val theme: List<@Contextual ThemeInfo> = emptyList(),
    @SerialName("path_word") val pathWord: String,
    val author: List<AuthorInfo>,
    val cover: String,
    val popular: Int,
) {
    fun toSManga(resolution: String, language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(this@RecommendComic.name, type = language)
        author = this@RecommendComic.author.joinToString { it.name }
        description = ""
        genre = theme.joinToString()
        status = SManga.UNKNOWN
        thumbnail_url = ApiRepo.imageUrl(cover, resolution)
        initialized = false
    }
}
