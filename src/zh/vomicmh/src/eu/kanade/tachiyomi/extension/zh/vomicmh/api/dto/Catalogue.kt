package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import eu.kanade.tachiyomi.extension.zh.vomicmh.CCOption
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.extension.zh.vomicmh.language.Translate
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

typealias ComicsListResult = List<ComicSummary>

fun ComicsListResult.hasNextComicList(): Boolean = size >= ApiRepo.LIST_LIMIT

typealias LatestResult = List<ComicSummary>

fun LatestResult.hasNextLatestResult(): Boolean = size >= ApiRepo.LIST_LIMIT

typealias PopularResult = List<ComicSummary>

fun PopularResult.hasNextPopularResult(): Boolean = size >= ApiRepo.LIST_LIMIT

typealias RanksResult = List<ComicSummary>

fun RanksResult.hasNextRankResult(): Boolean = size >= ApiRepo.RANK_LIMIT

typealias SearchResult = List<ComicSummary>

fun SearchResult.hasNextSearchResult(): Boolean = size >= ApiRepo.SEARCH_LIMIT

@Serializable
data class ComicSummary(
    val id: Int,
    val name: String,
    val cover: String,
    val tags: String,
    val intro: String,
    val author: String,
    val process: String,
    @SerialName("score_num") val scoreNum: Int = 0,
    @SerialName("collect_num") val collectNum: Int = 0,
    @SerialName("view_num") val viewNum: Int = 0,
    val score: String = "?",
    val cat: List<Cat> = emptyList(),
) {
    fun toSManga(option: CCOption): SManga = SManga.create().apply {
        url = ApiRepo.comicPath(this@ComicSummary.id)
        author = this@ComicSummary.author
        title = Translate.get(this@ComicSummary.name, option)
        description = Translate.get(
            """
            ${collectNum.formatWK()}追過 | ${viewNum.formatWK()}人氣 | ${scoreNum.formatWK()}人評分 | ${score.fixMangaScore()}分

            ${this@ComicSummary.intro}
            """.trimIndent(),
            option,
        )
        genre = listOf(
            tags.replace(" ", ", "),
            this@ComicSummary.cat.joinToString(", ") { Translate.get(it.name, option) },
        ).filter { it.isNotBlank() }.joinToString(", ")
        status = when (this@ComicSummary.process) {
            "已完结" -> SManga.COMPLETED
            "连载中" -> SManga.ONGOING
            else -> SManga.UNKNOWN
        }
        thumbnail_url = cover
        initialized = false
    }
}

@Serializable
data class Cat(
    val name: String,
)

private fun Int.formatWK(): String = when {
    this >= 10000 -> "%.1fw".format(this / 10000f)
    this >= 1000 -> "%.1fk".format(this / 1000f)
    else -> toString()
}

private fun String.fixMangaScore(): String = toFloatOrNull()?.let { "%.1f".format(it * 2.0) } ?: this
