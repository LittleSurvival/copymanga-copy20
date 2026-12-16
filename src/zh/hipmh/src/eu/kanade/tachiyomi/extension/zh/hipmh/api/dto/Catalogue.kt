package eu.kanade.tachiyomi.extension.zh.hipmh.api.dto

import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CataloguePage(
    val items: List<CatalogueManga>,
    val page: Int,
    @SerialName("total_pages") val totalPages: Int,
) {
    fun toMangasPage(): MangasPage = MangasPage(
        items.map { it.toSManga() }.distinctBy { it.url },
        page < totalPages && items.isNotEmpty(),
    )
}

@Serializable
data class CatalogueManga(
    val mid: String,
    val title: String,
    @SerialName("vertical_image_url") val verticalImage: String? = null,
    @SerialName("cover_image_url") val coverImage: String? = null,
) {
    fun toSManga(): SManga = manga(mid, title, verticalImage ?: coverImage)
}

@Serializable
data class SearchPage(
    val data: List<SearchManga>,
    val page: Int,
    @SerialName("total_pages") val totalPages: Int,
) {
    fun toMangasPage(): MangasPage = MangasPage(
        data.map { it.toSManga() },
        page < totalPages && data.isNotEmpty(),
    )
}

@Serializable
data class SearchManga(
    val id: String,
    val title: String,
    @SerialName("vertical_image_url") val verticalImage: String? = null,
) {
    fun toSManga(): SManga = manga(id, title, verticalImage)
}

private fun manga(identity: String, title: String, cover: String?): SManga {
    require(identity.isNotBlank() && '/' !in identity && '?' !in identity && title.isNotBlank()) { "作品資料缺少有效名稱或識別碼" }
    return SManga.create().apply {
        url = ApiRepo.mangaPath(identity)
        this.title = title
        thumbnail_url = ApiRepo.cover(cover)
        initialized = false
    }
}
