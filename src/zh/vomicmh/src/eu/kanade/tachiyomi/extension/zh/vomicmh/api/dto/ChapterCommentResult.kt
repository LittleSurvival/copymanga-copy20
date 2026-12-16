package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import eu.kanade.tachiyomi.lib.textinterceptor.TextInterceptorHelper
import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChapterCommentResult(
    val data: List<Comment>,
    val commentNum: Int,
) {
    fun toPage(index: Int): Page {
        val body = buildString {
            data.forEach { comment ->
                appendLine("${comment.user.name} : ${comment.content}")
                comment.children.forEach { child ->
                    appendLine("${child.user.name} : @${comment.user.name} ${child.content}")
                }
            }
            if (data.isEmpty()) appendLine("暫無評論")
        }
        return Page(
            index = index,
            imageUrl = TextInterceptorHelper.createUrl("漫畫評論", body.replace("\n", "<br>")),
            url = "",
        )
    }
}

@Serializable
data class Comment(
    val id: Int,
    val user: User,
    @SerialName("created_at") val createdAt: String,
    val content: String,
    val children: List<Comment> = emptyList(),
)
