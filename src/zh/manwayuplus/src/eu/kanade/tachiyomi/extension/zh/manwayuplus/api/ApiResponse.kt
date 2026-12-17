package eu.kanade.tachiyomi.extension.zh.manwayuplus.api

import kotlinx.serialization.Serializable
import nanosource.utils.parseAs
import okhttp3.Response

@Serializable
internal data class ApiResponse<T>(
    val code: Int,
    val msg: String,
    val data: T? = null,
)

internal inline fun <reified T : Any> Response.parseData(): T {
    val result = parseAs<ApiResponse<T>>()
    check(result.code == 200) { "漫蛙 API 錯誤：${result.msg}" }
    return checkNotNull(result.data) { "漫蛙 API 未提供資料" }
}
