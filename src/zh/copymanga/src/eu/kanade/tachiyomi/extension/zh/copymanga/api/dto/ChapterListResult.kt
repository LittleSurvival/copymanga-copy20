package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.extension.zh.copymanga.CCOption
import eu.kanade.tachiyomi.extension.zh.copymanga.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.copymanga.language.translate
import eu.kanade.tachiyomi.source.model.SChapter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import nanosource.utils.tryParse
import java.text.SimpleDateFormat
import java.util.Locale

@Serializable
data class ChapterListResult(
    val total: Int,
    val limit: Int,
    val offset: Int,
    val list: List<ChapterInfo>,
)

@Serializable
data class ChapterInfo(
    val index: Int = 0,
    val uuid: String = "",
    val name: String = "",
    @SerialName("comic_id") val comicId: String,
    @SerialName("comic_path_word") val comicPathWord: String = "",
    @SerialName("group_path_word") val groupPathWord: String = "",
    @SerialName("datetime_created") val datetimeCreated: String = "",
) {
    fun toSChapter(index: Int, language: CCOption, group: String?): SChapter = SChapter.create().apply {
        val prefix = if (group.isNullOrEmpty() || groupPathWord == "default") "" else "$group："

        url = ApiRepo.chapterPath(comicPathWord, uuid)
        name = translate("$prefix${this@ChapterInfo.name}", type = language)
        date_upload = parseDate(datetimeCreated) + index
        scanlator = null
    }

    fun toSMangaCommentChapter(language: CCOption, timestamp: Long): SChapter = SChapter.create().apply {
        url = ApiRepo.commentPath(comicId)
        name = translate("漫畫評論", language)
        date_upload = timestamp
        scanlator = null
    }
}

private fun parseDate(dateStr: String): Long = synchronized(dateFormat) {
    dateFormat.tryParse(dateStr)
}

private val dateFormat by lazy { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
