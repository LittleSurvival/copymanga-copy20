package eu.kanade.tachiyomi.extension.zh.vomicmh.api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginResult(
    val code: Int,
    val data: User? = null,
    val token: String? = null,
    val message: String = "",
    val ttl: Int? = null,
)

@Serializable
data class User(
    val id: Int,
    val name: String,
    val avatar: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    val logout: Int,
    val sex: String,
    val intro: String? = null,
    val background: String? = null,
    val block: Int,
    val ip: String,
)
