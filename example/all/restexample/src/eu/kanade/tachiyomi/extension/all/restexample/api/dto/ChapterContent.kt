package eu.kanade.tachiyomi.extension.all.restexample.api.dto

import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.Serializable

@Serializable
internal data class ChapterContent(val images: List<ChapterImage>) {
    fun toPages(baseUrl: String): List<Page> = images.sortedBy { it.position }
        .map { it.url }
        .filter { it.startsWith("$baseUrl/comic/") && it.substringBefore('?').endsWith(".png") }
        .distinct()
        .also { require(it.isNotEmpty()) { "找不到閱讀圖片" } }
        .mapIndexed { index, url -> Page(index, imageUrl = url) }
}

@Serializable
internal data class ChapterImage(val position: Int, val url: String)
