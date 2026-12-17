package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import eu.kanade.tachiyomi.extension.zh.vomicmh.CCOption
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.vomicmh.language.Translate
import eu.kanade.tachiyomi.source.model.SChapter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nanosource.utils.tryParse
import java.text.SimpleDateFormat

@Serializable
data class ChapterGroup(
    val values: List<Chapter>,
)

@Serializable
data class Chapter(
    val id: Int,
    val name: String,
    @SerialName("car_id") val carId: Int,
    @SerialName("created_at") val createdAt: String,
    @SerialName("group_name") val groupName: String,
) {
    fun toSChapter(option: CCOption, dateFormat: SimpleDateFormat): SChapter = SChapter.create().apply {
        url = ApiRepo.chapterPath(carId, id)
        name = Translate.get(this@Chapter.name, option)
        date_upload = dateFormat.tryParse(createdAt)
        scanlator = Translate.get(this@Chapter.groupName, option)
    }
}
