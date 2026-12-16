package eu.kanade.tachiyomi.extension.zh.hipmh.api.dto

import eu.kanade.tachiyomi.extension.zh.hipmh.api.ApiRepo
import eu.kanade.tachiyomi.source.model.Page
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import okio.ByteString.Companion.decodeBase64
import java.math.BigInteger

@Serializable
data class ChapterContent(
    @Serializable(with = ImageListSerializer::class) val images: List<String>,
    @SerialName("order_id") val orderId: Long? = null,
    val sid: Long? = null,
    val line: Int = 1,
) {
    fun readingImages(): List<String> {
        require(images.isNotEmpty()) { "此章節沒有圖片" }
        if (orderId == null && sid == null) return images
        require(orderId != null && sid != null && orderId in 0..0xffffffffL && sid in 0..0xffffffffL) { "圖片排序資料不完整" }
        // Mirrors _ChapterHidPage's removal of one inserted non-page entry.
        // BigInteger preserves JS BigInt multiplication before XOR/modulo.
        val mask = (BigInteger.valueOf(sid) * BigInteger.valueOf(2654435761L))
            .xor(BigInteger.valueOf(images.size.toLong()) * BigInteger.valueOf(2246822507L))
            .mod(BigInteger.valueOf(images.size.toLong())).toLong()
        val index = (orderId xor mask).toInt()
        require(index in images.indices) { "圖片排序格式已變更，請更新擴充套件" }
        return images.filterIndexed { i, _ -> i != index }.also {
            require(it.isNotEmpty()) { "此章節沒有有效圖片" }
        }
    }
}

object ImageListSerializer : KSerializer<List<String>> {
    private val delegate = ListSerializer(String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<String> {
        val input = decoder as? JsonDecoder ?: throw SerializationException("圖片資料必須為 JSON")
        // The site's reader explicitly accepts both encoded strings and string arrays.
        return when (val value = input.decodeJsonElement()) {
            is JsonArray -> input.json.decodeFromJsonElement(delegate, value)
            is JsonPrimitive -> {
                if (!value.isString) throw SerializationException("無效的圖片資料")
                input.json.decodeFromString(delegate, decodeImages(value.content))
            }
            else -> throw SerializationException("無效的圖片資料")
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>) = delegate.serialize(encoder, value)
}

internal fun decodeImages(payload: String): String {
    // Public reader /assets/runtime/chapter-decoder.js, observed 2026-10-12:
    // remove markers, rotate thirds, reverse alternate 7-character blocks,
    // map its custom alphabet back to URL-safe Base64, then decode UTF-8 JSON.
    require(payload.startsWith("qM9") && payload.endsWith("Z7") && payload.length > 10) { "圖片編碼格式已變更，請更新擴充套件" }
    val body = payload.substring(3, payload.length - 2)
    val length = body.length - 5
    val tailLength = length / 3
    val headLength = (length - tailLength) / 2
    val middleLength = length - tailLength - headLength
    val middleStart = headLength + 2
    val tailMarker = middleStart + middleLength
    require(body.substring(headLength, middleStart) == "Vx" && body.substring(tailMarker, tailMarker + 3) == "pL0") {
        "圖片編碼資料損壞"
    }
    val rotated = body.substring(tailMarker + 3) +
        body.substring(0, headLength) +
        body.substring(middleStart, tailMarker)
    val restored = rotated.chunked(7).mapIndexed { index, chunk ->
        if (index % 2 == 1) chunk.reversed() else chunk
    }.joinToString("")
    val alphabet = "_-9876543210abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    val base64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    val translated = restored.map { char ->
        val index = alphabet.indexOf(char)
        require(index >= 0) { "圖片編碼含有無效字元" }
        base64[index]
    }.joinToString("")
    return translated.decodeBase64()?.utf8() ?: throw SerializationException("圖片編碼無法解碼")
}

data class ReaderConfig(
    val apiUrl: String,
    val imageBase: String,
    val specialImageBase: String,
) {
    fun pages(content: ChapterContent, readerUrl: String): List<Page> {
        val base = ApiRepo.imageBase(if (content.line == 9) specialImageBase else imageBase)
        return content.readingImages()
            .map { ApiRepo.image(base, it) }
            .distinct()
            .mapIndexed { index, url -> Page(index, readerUrl, url) }
    }
}
