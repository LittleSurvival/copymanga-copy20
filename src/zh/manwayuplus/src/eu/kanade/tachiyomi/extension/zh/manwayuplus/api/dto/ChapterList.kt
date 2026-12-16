package eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto

import eu.kanade.tachiyomi.extension.zh.manwayuplus.CCOption
import eu.kanade.tachiyomi.extension.zh.manwayuplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.manwayuplus.language.convertCC
import eu.kanade.tachiyomi.source.model.SChapter
import kotlinx.serialization.Serializable

@Serializable
data class ChaptersData(
    val list: List<ChapterDto> = emptyList(),
)

@Serializable
data class ChapterDto(
    val id: Int,
    val title: String,
    val comicId: Int,
    val sortId: Double,
    val editTime: Long,
) {
    fun toSChapter(option: CCOption): SChapter = SChapter.create().apply {
        url = ApiRepo.chapterPath(comicId, id)
        name = title.convertCC(option)
        chapter_number = sortId.toFloat()
        date_upload = editTime * 1000L
    }
}
