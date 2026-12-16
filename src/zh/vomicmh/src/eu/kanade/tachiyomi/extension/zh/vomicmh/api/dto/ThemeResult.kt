package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

typealias ThemeResult = List<Theme>

@Serializable
data class Theme(
    val id: Int,
    val name: String,
    val num: Int,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    val value: String,
)
