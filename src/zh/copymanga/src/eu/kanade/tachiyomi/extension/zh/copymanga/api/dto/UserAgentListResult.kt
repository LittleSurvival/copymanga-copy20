package eu.kanade.tachiyomi.extension.zh.copymanga.api.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class UserAgentListResult(
    val desktop: List<String>,
    val mobile: List<String>,
)
