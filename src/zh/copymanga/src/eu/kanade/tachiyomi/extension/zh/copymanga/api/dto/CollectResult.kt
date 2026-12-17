package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.extension.zh.copymanga.ApiDomainOption
import eu.kanade.tachiyomi.extension.zh.copymanga.CCOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.language.translate
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class CollectResult(
    val total: Int,
    val limit: Int,
    val offset: Int,
    val list: List<CollectInfo>,
) {
    fun infoComic(domain: String, language: CCOption): SManga = SManga.create().apply {
        val isCopy = ApiDomainOption.isCopyManga(domain)
        val siteName = if (isCopy) "拷貝" else "熱辣"
        val oppositeSiteName = if (isCopy) "熱辣" else "拷貝"

        title = translate("此篩選結果為你的${siteName}漫畫帳號書櫃", language)
        url = "extension-info/collection/$siteName"
        author = "TheNano/LittleSurvival"
        description = translate("若要瀏覽${oppositeSiteName}漫畫收藏，請在插件設定中切換 API 域名\n\n此為提示頁，請勿收藏", language)
        genre = "插件資訊"
        status = SManga.COMPLETED
        thumbnail_url = ApiRepo.collectionIcon(isCopy)
        initialized = true
    }

    fun hasNext(): Boolean = total >= offset + limit
}

@Serializable
data class CollectInfo(
    val uuid: Int,
    val name: String? = null,
    @SerialName("b_folder") val bFolder: Boolean,
    @SerialName("folder_id") val folderId: Int? = null,
    @SerialName("last_browse") val lastBrowse: LastBrowse? = null,
    val comic: CollectComic,
)

@Serializable
data class CollectComic(
    val uuid: String,
    @SerialName("b_display") val bDisplay: Boolean,
    val name: String,
    @SerialName("path_word") val pathWord: String,
    val females: List<@Contextual JsonElement> = emptyList(),
    val males: List<@Contextual JsonElement> = emptyList(),
    val author: List<AuthorInfo>,
    val theme: List<@Contextual ThemeInfo> = emptyList(),
    val cover: String,
    val status: Int? = null,
    val popular: Int,
    @SerialName("datetime_updated") val datetimeUpdated: String? = null,
    @SerialName("last_chapter_id") val lastChapterId: String? = null,
    @SerialName("last_chapter_name") val lastChapterName: String? = null,
    val browse: Browse? = null,
) {
    fun toSManga(language: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(pathWord)
        title = translate(name, language)
        author = this@CollectComic.author.joinToString { translate(it.name, language) }
        description = ""
        genre = ""
        status = SManga.UNKNOWN
        thumbnail_url = cover
        initialized = false
    }
}

@Serializable
data class Browse(
    @SerialName("comic_uuid") val comicUuid: String? = "",
    @SerialName("path_word") val pathWord: String? = "",
    @SerialName("chapter_uuid") val chapterUuid: String? = "",
    @SerialName("chapter_name") val chapterName: String? = "",
)

@Serializable
data class LastBrowse(
    @SerialName("last_browse_id") val lastBrowseId: String? = "",
    @SerialName("last_browse_name") val lastBrowseName: String? = "",
)
