package eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto

import eu.kanade.tachiyomi.extension.zh.manwayuplus.CCOption
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.manwayuplus.language.convertCC
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.Serializable

@Serializable
data class SearchData(
    val total: Int = 0,
    val list: List<SearchComicDto> = emptyList(),
)

@Serializable
data class SearchComicDto(
    val id: Int,
    val author: String = "",
    val cover: String,
    val description: String = "",
    val status: Int = -1,
    val tags: String = "",
    val title: String,
    val url: String = ApiRepo.comicPath(id),
) {
    fun toSManga(option: CCOption): SManga = SManga.create().apply {
        url = this@SearchComicDto.url
        title = this@SearchComicDto.title.convertCC(option)
        thumbnail_url = cover
        author = this@SearchComicDto.author.convertCC(option)
        description = this@SearchComicDto.description.convertCC(option)
        genre = tags.convertCC(option)
        status = this@SearchComicDto.status.toMangaStatus()
        initialized = false
    }
}
