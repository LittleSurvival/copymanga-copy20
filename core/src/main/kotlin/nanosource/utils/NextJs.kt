package nanosource.utils

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializer
import okio.Buffer
import okio.ByteString.Companion.decodeBase64
import org.jsoup.nodes.Document

/**
 * Searches Next.js page props first, then the remaining page data and React Flight rows.
 *
 * @param T a serializable object or a non-empty list of objects.
 * @param json the decoder to use. Defaults to [jsonInstance].
 * @param matches optional filter on the object or the first item of a list.
 * @return The first matching value that decodes as [T], or `null` if none does.
 */
inline fun <reified T : Any> Document.extractNextJs(
    json: Json = jsonInstance,
    noinline matches: (JsonObject) -> Boolean = { true },
): T? = readNextData(serializer<T>(), json, matches)

@PublishedApi
internal fun <T : Any> Document.readNextData(
    codec: KSerializer<T>,
    json: Json,
    matches: (JsonObject) -> Boolean,
): T? {
    // A DTO with defaults can decode unrelated objects as a seemingly valid empty result.
    val isList = codec.descriptor.kind == StructureKind.LIST
    val descriptor = if (isList) codec.descriptor.getElementDescriptor(0) else codec.descriptor
    val fields = (0 until descriptor.elementsCount).map { descriptor.getElementName(it) }
    val required = fields.filterIndexed { i, _ ->
        !descriptor.isElementOptional(i) && !descriptor.getElementDescriptor(i).isNullable
    }

    fun hasFields(obj: JsonObject): Boolean = descriptor.kind != StructureKind.CLASS ||
        (fields.any(obj::containsKey) && required.all(obj::containsKey))

    fun decode(value: JsonElement, flight: Flight?): T? {
        if ((value is JsonArray) != isList) return null
        val first = if (value is JsonArray) value.firstOrNull() else value
        when (first) {
            is JsonObject -> if (!hasFields(first)) return null
            is JsonPrimitive -> if (flight == null || !reference.matches(first.content)) return null
            else -> return null
        }
        val resolved = if (flight == null) value else flight.expand(value) ?: return null
        val head = if (resolved is JsonArray) resolved.firstOrNull() else resolved
        if (head !is JsonObject || !hasFields(head) || !matches(head)) return null
        return try {
            json.decodeFromJsonElement(codec, resolved)
        } catch (_: IllegalArgumentException) {
            // A layout or preview card can have the same keys but different types.
            null
        }
    }

    fun find(value: JsonElement, flight: Flight? = null): T? {
        val children = when (value) {
            is JsonObject -> value.values
            is JsonArray -> value
            else -> return null
        }
        return decode(value, flight) ?: children.firstNotNullOfOrNull { find(it, flight) }
    }

    val page = selectFirst("script#__NEXT_DATA__")?.data()?.parsePayload() as? JsonObject
    val props = (page?.get("props") as? JsonObject)?.get("pageProps")
    if (props != null) find(props)?.let { return it }
    if (page != null) find(page)?.let { return it }

    val rows = flightRows()
    val flight = Flight(rows)
    return rows.values.firstNotNullOfOrNull { find(it, flight) }
}

private const val MAX_DEPTH = 64
private val push = Regex("""\bself\.__next_f\.push\(\s*\[\s*([13])\s*,\s*(?=")""")
private val pushEnd = Regex("""\s*]\s*\)""")
private val reference = Regex("""[$][L@]?([0-9a-f]+)(:.*)?""")

// A script contains JSON-encoded text (1) or base64 bytes (3). Chunks can end mid-row.
private fun Document.flightRows(): Map<String, JsonElement> {
    val stream = Buffer()
    for (script in select("script:not([src])")) {
        val source = script.data()
        for (match in push.findAll(source)) {
            val start = match.range.last + 1
            val end = source.afterQuote(start) ?: return emptyMap()
            if (!pushEnd.matchesAt(source, end)) return emptyMap()
            val chunk = source.substring(start, end).parsePayload() as? JsonPrimitive ?: return emptyMap()
            if (match.groupValues[1] == "1") {
                stream.writeUtf8(chunk.content)
            } else {
                stream.write(chunk.content.decodeBase64() ?: return emptyMap())
            }
        }
    }

    val rows = mutableMapOf<String, JsonElement>()
    while (!stream.exhausted()) {
        val colon = stream.indexOf(':'.code.toByte(), 0, 10)
        if (colon < 0) break
        val id = stream.readUtf8(colon).trim()
        if (id.isNotEmpty() && id.toIntOrNull(16) == null) break
        stream.skip(1)
        if (stream.exhausted()) break
        val tag = stream[0].toInt().toChar()
        // Flight text and typed arrays use a hexadecimal byte count instead of a newline.
        if (tag in "TAOobUSsLlGgMmV") {
            val comma = stream.indexOf(','.code.toByte(), 1, 10)
            if (comma < 0) break
            stream.skip(1)
            val size = stream.readUtf8(comma - 1).toLongOrNull(16) ?: break
            stream.skip(1)
            if (size !in 0..stream.size) break
            if (tag == 'T') {
                val text = stream.readUtf8(size)
                rows[id] = JsonPrimitive(if (text.startsWith('$')) "$" + text else text)
            } else {
                stream.skip(size)
            }
        } else {
            val line = stream.readUtf8Line() ?: break
            line.parsePayload()?.let { rows[id] = it }
        }
    }
    return rows
}

private class Flight(private val rows: Map<String, JsonElement>) {
    // Even a short reference chain can fan out exponentially.
    private var remaining = 100_000

    fun expand(value: JsonElement, depth: Int = 0): JsonElement? {
        if (depth > MAX_DEPTH || --remaining < 0) return null
        return when (value) {
            is JsonObject -> JsonObject(value.mapValues { expand(it.value, depth + 1) ?: return null })
            is JsonArray -> JsonArray(value.map { expand(it, depth + 1) ?: return null })
            is JsonPrimitive -> {
                if (value.content.startsWith("$$")) return JsonPrimitive(value.content.drop(1))
                val ref = reference.matchEntire(value.content) ?: return value
                var target = rows[ref.groupValues[1]] ?: return JsonNull
                for (key in ref.groupValues[2].split(':').drop(1)) {
                    if (target is JsonPrimitive) target = expand(target, depth + 1) ?: return null
                    target = when (target) {
                        is JsonObject -> target[key]
                        is JsonArray -> target.getOrNull(if (key == "props") 3 else key.toIntOrNull() ?: return JsonNull)
                        else -> null
                    } ?: return JsonNull
                }
                expand(target, depth + 1)
            }
        }
    }
}

private fun String.afterQuote(start: Int): Int? {
    var i = start + 1
    while (i < length) {
        when (this[i++]) {
            '"' -> return i
            '\\' -> i++
        }
    }
    return null
}

private fun String.parsePayload(): JsonElement? {
    // Bound nesting before handing an untrusted inline payload to the JSON decoder.
    var depth = 0
    var i = 0
    while (i < length) {
        when (this[i++]) {
            '"' -> i = afterQuote(i - 1) ?: return null
            '{', '[' -> if (++depth > MAX_DEPTH) return null
            '}', ']' -> depth--
        }
    }
    return try {
        Json.parseToJsonElement(this)
    } catch (_: IllegalArgumentException) {
        null
    }
}
