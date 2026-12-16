package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import eu.kanade.tachiyomi.extension.zh.vomicmh.CCOption
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Locale

@Serializable
data class ComicDetailResult(
    val id: Int,
    val name: String,
    val cover: String,
    val intro: String,
    val author: String,
    val process: String,
    val tags: String = "",
    @SerialName("score_num") val scoreNum: Int = 0,
    @SerialName("collect_num") val collectNum: Int = 0,
    @SerialName("view_num") val viewNum: Int = 0,
    val score: String = "?",
    @SerialName("chapter_list") val chapterList: List<ChapterGroup>,
    val cat: List<Cat> = emptyList(),
) {
    fun toSManga(option: CCOption): SManga = ComicSummary(
        id = id,
        name = name,
        cover = cover,
        tags = tags,
        intro = intro,
        author = author,
        process = process,
        scoreNum = scoreNum,
        collectNum = collectNum,
        viewNum = viewNum,
        score = score,
        cat = cat,
    ).toSManga(option).apply { initialized = true }

    fun toSChapterList(option: CCOption): List<SChapter> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return chapterList.flatMap { group -> group.values.map { it.toSChapter(option, dateFormat) } }
    }
}
