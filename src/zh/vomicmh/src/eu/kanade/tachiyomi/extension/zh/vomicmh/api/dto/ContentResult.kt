package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import eu.kanade.tachiyomi.extension.zh.vomicmh.ResolutionOption
import eu.kanade.tachiyomi.extension.zh.vomicmh.api.ApiRepo
import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ContentResult(
    val id: Int,
    @SerialName("car_id") val carId: Int,
    @SerialName("img_list") val imgList: List<Img>,
) {
    fun toPageList(resolution: ResolutionOption): List<Page> = imgList.mapIndexed { index, img ->
        val url = ApiRepo.switchImageQuality(img.url, resolution)
        Page(index = index, imageUrl = url, url = url)
    }
}

@Serializable
data class Img(
    val url: String,
)
