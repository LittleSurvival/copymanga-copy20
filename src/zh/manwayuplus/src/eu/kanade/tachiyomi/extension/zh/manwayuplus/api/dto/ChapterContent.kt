package eu.kanade.tachiyomi.extension.zh.manwayuplus.api.dto

import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ImagesData(
    val images: List<ImageDto> = emptyList(),
    val pagination: PaginationData? = null,
)

@Serializable
data class PaginationData(
    @SerialName("total_pages") val totalPages: Int = 1,
)

@Serializable
data class ImageDto(
    val url: String,
)

fun List<ImageDto>.toPages(): List<Page> = mapIndexed { index, image ->
    Page(index, imageUrl = image.url)
}
