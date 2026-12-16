package eu.kanade.tachiyomi.extension.all.restexample.api

import keiyoushi.utils.parseAs
import kotlinx.serialization.Serializable
import okhttp3.Response
import java.io.IOException

@Serializable
internal data class ApiResponse<T>(val code: Int, val data: T? = null)

internal inline fun <reified T> Response.parseResult(): T {
    val result = parseAs<ApiResponse<T>>()
    if (result.code != 0) throw IOException("API error: ${result.code}")
    return result.data ?: throw IOException("Missing API data")
}
