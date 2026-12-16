package eu.kanade.tachiyomi.extension.all.restexample.api.dto

import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class Catalogue(
    val items: List<Book>,
    val page: Int,
    @SerialName("total_pages") val totalPages: Int,
) {
    fun toMangasPage(): MangasPage = MangasPage(
        items.map { it.toSManga() }.distinctBy { it.url },
        items.isNotEmpty() && page < totalPages,
    )
}

@Serializable
internal data class Book(val id: Long, val title: String, val cover: String? = null) {
    fun toSManga(): SManga = SManga.create().apply {
        url = "/comic/$id"
        title = this@Book.title
        thumbnail_url = cover
        initialized = false
    }
}
