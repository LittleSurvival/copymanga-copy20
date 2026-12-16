package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ContentResult(
    @SerialName("show_app") val showApp: Boolean = false,
    @SerialName("is_lock") val isLock: Boolean,
    @SerialName("is_login") val isLogin: Boolean,
    @SerialName("is_mobile_bind") val isMobileBind: Boolean,
    @SerialName("is_vip") val isVip: Boolean,
    @SerialName("is_banned") val isBanned: Boolean = false,
    val comic: ComicSummaryFace,
    val chapter: ChapterDetail,
)

@Serializable
data class ComicSummaryFace(
    val name: String,
    val uuid: String,
    @SerialName("path_word") val pathWord: String,
    val restrict: FreeType? = null,
)

@Serializable
data class ChapterDetail(
    val index: Int,
    val uuid: String,
    val count: Int,
    val ordered: Int,
    val size: Int,
    val name: String,
    @SerialName("comic_id") val comicId: String,
    @SerialName("comic_path_word") val comicPathWord: String,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("group_path_word") val groupPathWord: String,
    val type: Int,
    val news: String,
    @SerialName("datetime_created") val datetimeCreated: String,
    val prev: String? = null,
    val next: String? = null,
    val contents: List<ContentItem>,
    val words: List<Int>? = null,
    @SerialName("is_long") val isLong: Boolean,
) {
    fun toPageList(resolution: String): List<Page>? {
        if (contents.firstOrNull()?.url.isNullOrEmpty()) return null
        val ordered = if (words.isNullOrEmpty()) {
            contents
        } else {
            contents.zip(words).sortedBy { it.second }.map { it.first }
        }
        return ordered.mapIndexed { index, content ->
            val url = requireNotNull(content.url?.takeIf { it.isNotBlank() }) { "章節缺少圖片網址" }
            val image = ApiRepo.imageUrl(url, resolution)
            Page(index = index, imageUrl = image, url = image)
        }
    }
}

@Serializable
data class ContentItem(
    val url: String?,
)
