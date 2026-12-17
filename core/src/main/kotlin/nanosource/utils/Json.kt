package nanosource.utils

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.Response
import uy.kohesive.injekt.injectLazy

/** The reader's shared JSON configuration, retrieved on first use. */
val jsonInstance: Json by injectLazy()

/** Decodes this JSON string as [T]. Pass [json] to override [jsonInstance]. */
inline fun <reified T> String.parseAs(json: Json = jsonInstance): T =
    json.decodeFromString(this)

/**
 * Decodes the response body as [T] using [json] or [jsonInstance].
 * The caller must close the response after reading it.
 */
inline fun <reified T> Response.parseAs(json: Json = jsonInstance): T =
    json.decodeFromStream(body.byteStream())

/** Encodes this value as a JSON string using [json], which defaults to [jsonInstance]. */
inline fun <reified T> T.toJsonString(json: Json = jsonInstance): String =
    json.encodeToString(this)
