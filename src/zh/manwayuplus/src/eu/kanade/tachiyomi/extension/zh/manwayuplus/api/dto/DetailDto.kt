package eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto

import eu.kanade.tachiyomi.extension.zh.manwayuplus.CCOption
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.manwayuplus.language.convertCC
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.Serializable

@Serializable
data class DetailDto(
    val id: Int,
    val title: String,
    val cover: String,
    val status: Int,
    val author: String = "",
    val tags: String = "",
    val intro: String = "",
) {
    fun toSManga(option: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(id)
        title = this@DetailDto.title.convertCC(option)
        thumbnail_url = cover
        author = this@DetailDto.author.convertCC(option)
        description = intro.convertCC(option)
        genre = tags.replace(",", ", ").convertCC(option)
        status = this@DetailDto.status.toMangaStatus()
        initialized = true
    }
}
