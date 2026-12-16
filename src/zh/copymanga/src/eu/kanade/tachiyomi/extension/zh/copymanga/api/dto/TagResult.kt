package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ThemeResult(
    @SerialName("list")
    val themeList: List<ThemeDetail>,
)

@Serializable
data class ThemeDetail(
    val initials: Int,
    val name: String,
    val logo: String? = null,
    @SerialName("color_h5") val colorH5: String? = null,
    @SerialName("path_word") val pathWord: String,
    val count: Int,
)
