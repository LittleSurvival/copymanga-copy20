package eu.kanade.tachiyomi.extension.all.restexample.api

import kotlinx.serialization.Serializable
import java.io.IOException

@Serializable
internal data class ApiResponse<T>(val code: Int, val data: T? = null) {
    fun result(): T {
        if (code != 0) throw IOException("API error: $code")
        return data ?: throw IOException("Missing API data")
    }
}
