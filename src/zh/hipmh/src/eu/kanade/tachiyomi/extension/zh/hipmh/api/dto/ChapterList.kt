package eu.kanade.tachiyomi.extension.zh.hipmh.api.dto

import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.source.model.SChapter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Serializable
data class ChapterPage(
    val items: List<Chapter>,
    val page: Int,
    val total: Int,
    @SerialName("total_pages") val totalPages: Int,
)

@Serializable
data class Chapter(
    val hid: String,
    val title: String,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toSChapter(): SChapter {
        require(hid.matches(Regex("[A-Za-z0-9_-]+")) && title.isNotBlank()) { "章節資料缺少有效名稱或識別碼" }
        return SChapter.create().apply {
            url = ApiRepo.chapterPath(hid)
            name = title
            // API chapter_number includes extras and does not match printed episode numbers.
            chapter_number = -1f
            date_upload = parseDate(updatedAt)
        }
    }
}

internal fun parseDate(value: String?): Long {
    if (value.isNullOrBlank()) return 0L
    // Ignore optional fractional seconds; retain the UTC/offset part.
    val normalized = value.replace(Regex("\\.\\d+(?=Z|[+-]\\d\\d:\\d\\d$)"), "")
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val position = ParsePosition(0)
    return format.parse(normalized, position)?.takeIf { position.index == normalized.length }?.time ?: 0L
}
