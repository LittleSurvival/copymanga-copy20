package eu.kanade.tachiyomi.extension.zh.baozimanhuaplus.api

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.Response
import java.io.IOException

internal val json: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
    explicitNulls = false
}

internal inline fun <reified T> parseResult(response: Response): T {
    check(response.isSuccessful) { "HTTP ${response.code}" }
    return try {
        json.decodeFromString<T>(response.body.string())
    } catch (e: SerializationException) {
        throw IOException("解析失敗，請在 GitHub Issue 聯繫開發者", e)
    }
}
