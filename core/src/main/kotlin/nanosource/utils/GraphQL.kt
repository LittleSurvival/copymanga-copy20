package nanosource.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

/**
 * Builds a JSON request body for a GraphQL POST.
 *
 * @param query the GraphQL document.
 * @param variables a JSON object or [JsonNull]. Defaults to an empty object.
 * @param operationName the operation to run when [query] contains several operations.
 */
fun graphQLBody(
    query: String,
    variables: JsonElement = buildJsonObject { },
    operationName: String? = null,
): RequestBody {
    require(query.isNotBlank()) { "GraphQL 查詢不可為空" }
    require(variables is JsonObject || variables === JsonNull) { "GraphQL 變數必須是物件" }
    val payload = buildJsonObject {
        put("query", query)
        put("variables", variables)
        if (operationName != null) put("operationName", operationName)
    }
    return payload.toString().toRequestBody("application/json".toMediaType())
}

/**
 * Decodes the GraphQL `data` object as [T] using [json], which defaults to [jsonInstance].
 *
 * @throws IOException on HTTP failure, GraphQL errors (including partial results), or invalid data.
 */
inline fun <reified T> Response.parseGraphQLAs(json: Json = jsonInstance): T {
    if (!isSuccessful) throw IOException("GraphQL 請求失敗（HTTP $code）")
    return try {
        val result = parseAs<JsonObject>(json)
        val errors = result["errors"]
        if (errors != null && (errors !is JsonArray || errors.isNotEmpty())) {
            throw IOException("GraphQL 查詢失敗，請檢查網站狀態與登入權限")
        }
        val data = result["data"] as? JsonObject ?: throw IOException("GraphQL 回應缺少資料")
        json.decodeFromJsonElement<T>(data)
    } catch (_: IllegalArgumentException) {
        // Raw decoding errors can include the response or login credentials.
        throw IOException("GraphQL 回應格式與書源不符")
    }
}
