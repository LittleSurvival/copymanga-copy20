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
data class ComicDetailResult(
    @SerialName("is_banned") val isBanned: Boolean = false,
    @SerialName("is_lock") val isLock: Boolean,
    @SerialName("is_login") val isLogin: Boolean,
    @SerialName("is_mobile_bind") val isMobileBind: Boolean,
    @SerialName("is_vip") val isVip: Boolean,
    val comic: ComicDetail,
    val popular: Int,
    val groups: Map<String, GroupInfo>,
)

@Serializable
data class ComicDetail(
    val uuid: String,
    @SerialName("b_404") val b404: Boolean,
    @SerialName("b_hidden") val bHidden: Boolean,
    val ban: Int,
    val name: String,
    val alias: String = "",
    @SerialName("path_word") val pathWord: String,
    @SerialName("close_comment") val closeComment: Boolean,
    @SerialName("close_roast") val closeRoast: Boolean,
    @SerialName("free_type") val freeType: FreeType? = null,
    val restrict: Restrict,
    val reclass: Reclass,
    val females: List<@Contextual JsonElement> = emptyList(),
    val males: List<@Contextual JsonElement> = emptyList(),
    val clubs: List<@Contextual JsonElement> = emptyList(),
    @SerialName("seo_baidu") val seoBaidu: String,
    val region: Region,
    val status: Status,
    val author: List<AuthorInfo>,
    val theme: List<ThemeInfo> = emptyList(),
    val parodies: List<@Contextual JsonElement> = emptyList(),
    val brief: String,
    @SerialName("datetime_updated") val datetimeUpdated: String? = null,
    val cover: String,
    @SerialName("last_chapter") val lastChapter: LastChapter,
    val popular: Int,
) {
    fun toSManga(resolution: String, language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(this@ComicDetail.name, type = language)
        author = this@ComicDetail.author.joinToString { it.name }
        description = translate(this@ComicDetail.brief, type = language)
        val themes = this@ComicDetail.theme.joinToString { it.name }
        genre = translate("${this@ComicDetail.region.display}, $themes", type = language)
        status = parseStatus(this@ComicDetail.status.value)
        thumbnail_url = ApiRepo.imageUrl(cover, resolution)
        initialized = true
    }
}

@Serializable
data class Restrict(val value: Int, val display: String)

@Serializable
data class Reclass(val value: Int, val display: String)

@Serializable
data class Region(val value: Int, val display: String)

@Serializable
data class Status(val value: Int, val display: String)

@Serializable
data class LastChapter(
    val uuid: String,
    val name: String,
)

@Serializable
data class GroupInfo(
    @SerialName("path_word") val pathWord: String,
    val count: Int,
    val name: String,
)

private fun parseStatus(status: Int): Int = when (status) {
    0 -> SManga.ONGOING
    in 1..2 -> SManga.COMPLETED
    else -> SManga.UNKNOWN
}
