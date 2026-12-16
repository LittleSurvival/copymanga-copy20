package eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto

import eu.kanade.tachiyomi.extension.zh.manwayuplus.CCOption
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.manwayuplus.language.convertCC
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.Serializable

@Serializable
data class CategoryPayload(
    val page: PagePayload,
    val category: String = "comic",
    val sort: Int,
    val comic: ComicPayload,
    val video: VideoPayload = VideoPayload(),
    val novel: NovelPayload = NovelPayload(),
)

@Serializable
data class PagePayload(
    val page: Int,
    val pageSize: Int = ApiRepo.PAGE_SIZE,
)

@Serializable
data class ComicPayload(
    val status: Int = -1,
    val day: Int = 0,
    val tag: String = "",
    val level: Int = 0,
    val areaId: Int = 0,
    val typeId: Int = 0,
)

@Serializable
data class VideoPayload(
    val year: Int = 0,
    val typeId: Int = 0,
    val typeId1: Int = 0,
    val area: String = "",
    val lang: String = "",
    val status: Int = -1,
    val day: Int = 0,
    val level: Int = 0,
)

@Serializable
data class NovelPayload(
    val status: Int = -1,
    val day: Int = 0,
    val sortId: Int = 0,
    val level: Int = 0,
)

@Serializable
data class CategoryData(
    val list: List<ComicDto> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class ComicDto(
    val title: String,
    val pic: String,
    val author: String = "",
    val tagUp: Int = 0,
    val intro: String = "",
    val tags: String = "",
    val status: Int = -1,
    val url: String,
) {
    fun toSManga(option: CCOption): SManga = SManga.create().apply {
        url = this@ComicDto.url
        title = this@ComicDto.title.convertCC(option)
        thumbnail_url = pic
        author = this@ComicDto.author.convertCC(option)
        description = intro.convertCC(option)
        genre = tags.convertCC(option)
        status = this@ComicDto.status.toMangaStatus()
        initialized = false
    }
}

internal fun Int.toMangaStatus(): Int = when (this) {
    0 -> SManga.ONGOING
    1 -> SManga.COMPLETED
    else -> SManga.UNKNOWN
}
