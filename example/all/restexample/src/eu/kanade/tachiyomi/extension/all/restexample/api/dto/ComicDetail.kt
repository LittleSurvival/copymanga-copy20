package eu.kanade.tachiyomi.extension.all.restexample.api.dto

import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.Serializable

@Serializable
internal data class ComicDetail(
    val book: Book,
    val author: String? = null,
    val artist: String? = null,
    val genre: String? = null,
    val description: String? = null,
    val status: String? = null,
    val chapters: List<Chapter>,
) {
    fun toSManga(): SManga = book.toSManga().apply {
        author = this@ComicDetail.author
        artist = this@ComicDetail.artist
        genre = this@ComicDetail.genre
        description = this@ComicDetail.description
        status = when (this@ComicDetail.status) {
            "finished" -> SManga.COMPLETED
            "ongoing" -> SManga.ONGOING
            else -> SManga.UNKNOWN
        }
        initialized = true
    }

    fun toChapters(): List<SChapter> = chapters.distinctBy { it.id }.sortedByDescending { it.number }.map { item ->
        SChapter.create().apply {
            url = "/comic/${book.id}/chapter/${item.id}"
            name = item.title
            chapter_number = item.number
            date_upload = (item.timestamp ?: 0L) * 1000L
        }
    }
}

@Serializable
internal data class Chapter(val id: Long, val title: String, val number: Float, val timestamp: Long? = null)
