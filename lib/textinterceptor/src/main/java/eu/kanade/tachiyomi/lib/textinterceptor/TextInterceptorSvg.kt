package eu.kanade.tachiyomi.lib.textinterceptor

import android.util.Log
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

class TextInterceptorSvg : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val url = req.url
        if (url.host != HOST) return chain.proceed(req)

        return runCatching {
            // 1. Parse Input
            val rawTitle = url.pathSegments.getOrNull(0).orEmpty()
            val rawHtml = url.encodedFragment.orEmpty()

            // Decode safely
            val bodyText =
                    try {
                        if (rawHtml.isNotEmpty()) URLDecoder.decode(rawHtml, "UTF-8") else ""
                    } catch (e: Exception) {
                        rawHtml
                    }

            val title = textFixer(rawTitle)
            val fixedBody = textFixer(bodyText)

            // Manual wrapping
            val titleLines =
                    if (title.isNotEmpty()) {
                        wrapText(title, HEADING_FONT_SIZE, (WIDTH - 2 * X_PADDING))
                    } else emptyList()

            val paragraphs = fixedBody.split('\n')

            val paragraphBlocks =
                    paragraphs.map {
                        if (it.isEmpty()) listOf("")
                        else wrapText(it, BODY_FONT_SIZE, (WIDTH - 2 * X_PADDING))
                    }

            // Measure Height
            val titleHeight =
                    if (titleLines.isNotEmpty()) {
                        calculateHeight(titleLines.size, HEADING_FONT_SIZE)
                    } else 0f

            var currentBodyY = 0f
            for (block in paragraphBlocks) {
                val blockHeight = calculateHeight(block.size, BODY_FONT_SIZE)
                currentBodyY += blockHeight
            }
            val extraSpacingTotal = EXTRA_PARAGRAPH_SPACING * (paragraphs.size - 1).coerceAtLeast(0)
            val totalBodyHeight = currentBodyY + extraSpacingTotal

            val totalHeight =
                    (titleHeight + totalBodyHeight + 2 * Y_PADDING).toInt().coerceAtLeast(1)

            // Generate SVG String
            val svgBuilder = StringBuilder()
            svgBuilder.append(
                    "<svg width=\"$WIDTH\" height=\"$totalHeight\" viewBox=\"0 0 $WIDTH $totalHeight\" version=\"1.1\" xmlns=\"http://www.w3.org/2000/svg\">\n"
            )
            svgBuilder.append("  <rect width=\"100%\" height=\"100%\" fill=\"white\"/>\n")

            var currentY = Y_PADDING

            // Draw Title
            if (titleLines.isNotEmpty()) {
                svgBuilder.append(
                        "  <g font-family=\"sans-serif\" font-size=\"${HEADING_FONT_SIZE}\" font-weight=\"bold\" fill=\"black\">\n"
                )
                val lineHeight = HEADING_FONT_SIZE * SPACING_MULT + SPACING_ADD
                val baselineOffset = HEADING_FONT_SIZE * 0.8f

                for (line in titleLines) {
                    val escapedFrom = escapeXml(line)
                    svgBuilder.append(
                            "    <text x=\"$X_PADDING\" y=\"${currentY + baselineOffset}\">$escapedFrom</text>\n"
                    )
                    currentY += lineHeight
                }
                svgBuilder.append("  </g>\n")
            }

            // Draw Body
            svgBuilder.append(
                    "  <g font-family=\"sans-serif\" font-size=\"${BODY_FONT_SIZE}\" font-weight=\"normal\" fill=\"black\">\n"
            )
            val bodyLineHeight = BODY_FONT_SIZE * SPACING_MULT + SPACING_ADD
            val bodyBaselineOffset = BODY_FONT_SIZE * 0.8f

            for ((index, block) in paragraphBlocks.withIndex()) {
                for (line in block) {
                    if (line.isNotEmpty()) {
                        val escaped = escapeXml(line)
                        svgBuilder.append(
                                "    <text x=\"$X_PADDING\" y=\"${currentY + bodyBaselineOffset}\">$escaped</text>\n"
                        )
                    }
                    currentY += bodyLineHeight
                }
                if (index < paragraphBlocks.size - 1) {
                    currentY += EXTRA_PARAGRAPH_SPACING
                }
            }
            svgBuilder.append("  </g>\n")
            svgBuilder.append("</svg>")

            Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                            svgBuilder
                                    .toString()
                                    .toByteArray(StandardCharsets.UTF_8)
                                    .toResponseBody("image/*".toMediaType())
                    )
                    .build()
        }
                .getOrElse {
                    Log.e("TextInterceptorSvg", "Error generating response: ${it.message}", it)
                    Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(500)
                            .message("Internal Server Error")
                            .body("Generation Failed".toResponseBody("text/plain".toMediaType()))
                            .build()
                }
    }

    private fun calculateHeight(lineCount: Int, fontSize: Float): Float {
        val lineHeight = fontSize * SPACING_MULT + SPACING_ADD
        return lineCount * lineHeight
    }

    private fun wrapText(text: String, fontSize: Float, maxWidth: Float): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()
        var currentWidth = 0f

        for (word in words) {
            val wordWidth = estimateTextWidth(word, fontSize)
            val spaceWidth = if (currentLine.isNotEmpty()) estimateTextWidth(" ", fontSize) else 0f

            if (currentWidth + spaceWidth + wordWidth <= maxWidth) {
                if (currentLine.isNotEmpty()) currentLine.append(" ")
                currentLine.append(word)
                currentWidth += spaceWidth + wordWidth
            } else {
                lines.add(currentLine.toString())
                currentLine = StringBuilder(word)
                currentWidth = wordWidth
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }
        return lines
    }

    private fun estimateTextWidth(text: String, fontSize: Float): Float {
        var width = 0f
        for (char in text) {
            width +=
                    when (char) {
                        'i', 'l', 'I', '.', ',', '!', ':', ';', '\'', '"', '|' -> fontSize * 0.28f
                        'm', 'M', 'w', 'W', '@', '%' -> fontSize * 0.88f
                        in 'A'..'Z', in '0'..'9' -> fontSize * 0.7f
                        ' ' -> fontSize * 0.28f
                        else -> fontSize * 0.55f
                    }
        }
        return width
    }

    private fun textFixer(html: String): String {
        var text = html.replace(Regex("<[^>]*>"), "")
        text =
                text.replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&amp;", "&")
                        .replace("&quot;", "\"")
                        .replace("&apos;", "'")
                        .replace("&nbsp;", " ")
        return text
    }

    private fun escapeXml(text: String): String {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
    }

    companion object {
        private const val WIDTH: Int = 1000
        private const val X_PADDING: Float = 50f
        private const val Y_PADDING: Float = 25f
        private const val HEADING_FONT_SIZE: Float = 50f
        private const val BODY_FONT_SIZE: Float = 35f
        private const val SPACING_MULT: Float = 1.1f
        private const val SPACING_ADD: Float = 1.0f
        private const val EXTRA_PARAGRAPH_SPACING = 15

        private const val HOST = TextInterceptorHelper.HOST
    }
}
