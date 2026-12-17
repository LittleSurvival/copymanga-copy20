package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.extension.zh.copymanga.CCOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.language.translate
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NewestResult(
    val list: List<NewestItem>,
    val total: Int,
    val limit: Int,
    val offset: Int,
) {
    fun hasNext(): Boolean = list.isNotEmpty() && offset + limit < total
}

@Serializable
data class NewestItem(
    val name: String,
    @SerialName("datetime_created") val datetimeCreated: String,
    val comic: NewestComic,
)

@Serializable
data class NewestComic(
    val name: String,
    @SerialName("path_word") val pathWord: String,
    val author: List<AuthorInfo>,
    val theme: List<ThemeInfo> = emptyList(),
    val cover: String,
    val popular: Int,
    @SerialName("datetime_updated") val datetimeUpdated: String,
    @SerialName("last_chapter_name") val lastChapterName: String,
) {
    fun toSManga(resolution: String, language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(this@NewestComic.name, type = language)
        author = this@NewestComic.author.joinToString { it.name }
        description = ""
        genre = this@NewestComic.theme.joinToString { it.name }
        status = SManga.UNKNOWN
        thumbnail_url = ApiRepo.imageUrl(cover, resolution)
        initialized = false
    }
}
