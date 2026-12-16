package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptorHelper
import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

typealias MangaCommentResult = ChapterCommentResult

@Serializable
data class ChapterCommentResult(
    val total: Int,
    val list: List<CommentInfo>,
    val limit: Int,
    val offset: Int,
)

@Serializable
data class CommentInfo(
    val id: Int,
    @SerialName("create_at") val createdAt: String,
    @SerialName("user_id") val userId: String,
    @SerialName("user_name") val userName: String,
    @SerialName("user_avatar") val userAvatar: String,
    @SerialName("parent_user_name") val parentUserName: String? = null,
    val comment: String,
)

private const val LINES_PER_PAGE = 20

internal fun appendMergedComments(
    pageList: List<Page>,
    rawComments: List<CommentInfo>,
    footer: String,
): List<Page> {
    val lines = rawComments.map { it.htmlLine() } + "<br><br>$footer"
    val image = TextInterceptorHelper.createUrl("漫畫吐槽", lines.joinToString("<br>"))
    return pageList + Page(pageList.size, "", image)
}

internal fun appendSeparateComments(
    pageList: List<Page>,
    rawComments: List<CommentInfo>,
    footer: String,
): List<Page> {
    if (rawComments.isEmpty()) return appendMergedComments(pageList, rawComments, footer)
    val pages = mutableListOf<List<String>>()
    var current = mutableListOf<String>()
    var usedLines = 0
    for (item in rawComments) {
        val html = " ${item.htmlLine()}"
        val lines = TextInterceptorHelper.countLines(html)
        if (current.isNotEmpty() && usedLines + lines > LINES_PER_PAGE) {
            pages += current
            current = mutableListOf()
            usedLines = 0
        }
        current += html
        usedLines += lines
    }
    if (current.isNotEmpty()) pages += current

    return pageList + pages.mapIndexed { index, comments ->
        val used = comments.sumOf { TextInterceptorHelper.countLines(it) }
        val body = buildList {
            addAll(comments)
            if (used < LINES_PER_PAGE) add("<br>".repeat(((LINES_PER_PAGE - used) * 0.8).toInt()))
            if (index == pages.lastIndex) add(footer)
        }.joinToString("<br>")
        val title = if (pages.size == 1) "漫畫吐槽" else "漫畫吐槽 (${index + 1}/${pages.size})"
        Page(pageList.size + index, "", TextInterceptorHelper.createUrl(title, body))
    }
}

private fun CommentInfo.htmlLine(): String {
    val mention = parentUserName?.let { "@$it " }.orEmpty()
    return "$userName : $mention${comment.replace("\n", "<br>")}"
}
