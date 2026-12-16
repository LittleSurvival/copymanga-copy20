package eu.kanade.tachiyomi.extension.all.restexample.interceptor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import eu.kanade.tachiyomi.extension.all.restexample.HIGH
import eu.kanade.tachiyomi.extension.all.restexample.SITE
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayOutputStream

// Simulate the website entirely in memory. No request is forwarded to the network.
internal class DemoInterceptor : Interceptor {
    private data class Entry(val id: Long, val zh: String, val en: String, val genre: String, val views: Int, val updated: Int) {
        fun title(lang: String): String = if (lang == "en") en else zh
    }

    private val entries = listOf(
        Entry(42, "星空", "Starry Sky", "17", 900, 2),
        Entry(43, "海岸來信", "Coastal Letters", "42", 700, 3),
        Entry(44, "星空下的約定", "Starry Promise", "42", 500, 4),
        Entry(45, "雲端之城", "Cloud City", "17", 300, 1),
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val path = url.encodedPath.replace("/api/v1/", "/").trimStart('/').split('/')
        val lang = path.first()
        val type = "application/json".toMediaType()
        fun envelope(data: String): String = """{"code":0,"data":$data}"""
        val body = when {
            path[1] == "books" -> envelope(catalogue(url, lang)).toResponseBody(type)
            path.size == 3 -> envelope(details(entries.first { it.id.toString() == path[2] }, lang)).toResponseBody(type)
            path.size == 5 -> envelope(reader(url)).toResponseBody(type)
            else -> {
                val entry = entries.first { it.id.toString() == path[2] }
                val total = if (path.size == 4) 1 else 3 + path[4].toInt() % 2
                val label = if (path.size == 4) "Cover" else "Ch. ${path[4]}   /   ${path.last().removeSuffix(".png")} of $total"
                render(entry.title(lang), label, url.queryParameter("quality") == HIGH).toResponseBody("image/png".toMediaType())
            }
        }
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .header("Content-Type", body.contentType().toString())
            .body(body)
            .build()
    }

    private fun catalogue(url: HttpUrl, lang: String): String {
        val page = requireNotNull(url.queryParameter("page")).toInt()
        val genre = url.queryParameter("genre")
        val query = url.queryParameter("q").orEmpty()
        val updated = url.queryParameter("sort") == "updated"
        val matches = entries.filter { (genre == null || it.genre == genre) && it.title(lang).contains(query, ignoreCase = true) }
            .sortedByDescending { if (updated) it.updated else it.views }
        val pages = matches.chunked(2)
        val items = pages.getOrNull(page - 1).orEmpty()
        return buildJsonObject {
            put("page", page)
            put("total_pages", pages.size)
            putJsonArray("items") { items.forEach { add(jsonBook(it, lang)) } }
        }.toString()
    }

    private fun jsonBook(entry: Entry, lang: String) = buildJsonObject {
        put("id", entry.id)
        put("title", entry.title(lang))
        put("cover", "$SITE/$lang/comic/${entry.id}/0.png")
    }

    private fun details(entry: Entry, lang: String): String {
        val genre = when (entry.genre) {
            "17" -> if (lang == "en") "Fantasy" else "奇幻"
            else -> if (lang == "en") "Romance" else "戀愛"
        }
        val synopsis = if (lang == "en") "A short story from the island of Luma." else "一段發生在露瑪島上的短篇故事。"
        val numbers = 1..(2 + entry.id.toInt() % 3)
        fun title(n: Int) = if (lang == "en") "Chapter $n" else "第 $n 話"
        fun date(n: Int) = 1704067200L + n * 86400L
        return buildJsonObject {
            put("book", jsonBook(entry, lang))
            put("author", "Lin")
            put("artist", "Yu")
            put("genre", genre)
            put("description", synopsis)
            put("status", "finished")
            putJsonArray("chapters") {
                numbers.forEach { n ->
                    add(
                        buildJsonObject {
                            put("number", n)
                            put("id", n)
                            put("title", title(n))
                            put("timestamp", date(n))
                        },
                    )
                }
            }
        }.toString()
    }

    private fun reader(url: HttpUrl): String {
        val pages = 1..(3 + url.pathSegments.last().toInt() % 2)
        val quality = if (url.queryParameter("quality") == HIGH) HIGH else "normal"
        // Wire order differs from reading order.
        return buildJsonObject {
            putJsonArray("images") {
                pages.reversed().forEach { index ->
                    add(
                        buildJsonObject {
                            put("position", index)
                            put("url", "$SITE${url.encodedPath.replace("/api/v1/", "/")}/$index.png?quality=$quality")
                        },
                    )
                }
            }
        }.toString()
    }

    private fun render(title: String, label: String, high: Boolean): ByteArray {
        val scale = if (high) 2 else 1
        val bitmap = Bitmap.createBitmap(600 * scale, 900 * scale, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale.toFloat(), scale.toFloat())
        canvas.drawColor(Color.rgb(23, 37, 64))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            textSize = 60f
        }
        canvas.drawText(title, 300f, 420f, paint)
        paint.color = Color.rgb(133, 226, 212)
        paint.textSize = 36f
        canvas.drawText(label, 300f, 520f, paint)
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        bitmap.recycle()
        return bytes.toByteArray()
    }
}
