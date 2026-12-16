package eu.kanade.tachiyomi.extension.zh.vomicmh.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.Response
import java.io.IOException

@Serializable
data class ApiResponse<T>(
    val code: Int,
    val data: T,
)

val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    explicitNulls = false
}

inline fun <reified T> parseResult(response: Response): T {
    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
    return try {
        json.decodeFromString<ApiResponse<T>>(response.body.string()).data
    } catch (e: SerializationException) {
        throw IOException("解析失敗，請在 GitHub Issue 聯繫開發者", e)
    }
}
