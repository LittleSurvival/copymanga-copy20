package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.dto

import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.CCOption
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.language.convertCC
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ComicList(
    val next: String = "",
    val items: List<ComicItem>,
)

@Serializable
data class ComicItem(
    @SerialName("comic_id") val comicId: String,
    @SerialName("type_names") val typeNames: List<String>,
    val author: String,
    val name: String,
    @SerialName("topic_img") val topicImg: String,
    @SerialName("region_name") val regionName: String = "",
    val region: String,
) {
    fun toSManga(option: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(comicId)
        title = this@ComicItem.name.convertCC(option)
        author = this@ComicItem.author.convertCC(option)
        genre = typeNames.joinToString(", ")
        status = SManga.UNKNOWN
        thumbnail_url = ApiRepo.cover(topicImg)
        initialized = false
    }
}
