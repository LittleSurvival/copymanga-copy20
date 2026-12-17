package eu.kanade.tachiyomi.extension.zh.hipmh.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nanosource.utils.parseAs
import okhttp3.Response
import java.io.IOException

val json = Json { ignoreUnknownKeys = true }

@Serializable
data class ApiResponse<T>(val code: Int, val data: T? = null)

inline fun <reified T> Response.parseResult(): T {
    val result = parseAs<ApiResponse<T>>(json)
    if (result.code != 200) throw IOException("網站 API 錯誤（${result.code}），請稍後重試")
    return result.data ?: throw IOException("網站沒有傳回必要資料，請更新擴充套件")
}
