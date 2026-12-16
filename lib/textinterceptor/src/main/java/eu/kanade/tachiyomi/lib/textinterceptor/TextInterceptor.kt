package eu.kanade.tachiyomi.lib.textinterceptor

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Html
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayOutputStream
import kotlin.system.measureTimeMillis

/**
 * ReDesign by TheNano/LittleSurvival
 * Optimized for large payload via fragment-based fake URL transport
 */
private const val WIDTH: Int = 1000
private const val X_PADDING: Float = 50f
private const val Y_PADDING: Float = 25f
private const val HEADING_FONT_SIZE: Float = 50f
private const val BODY_FONT_SIZE: Float = 35f
private const val SPACING_MULT: Float = 1.1f
private const val SPACING_ADD: Float = 1.0f
private const val EXTRA_PARAGRAPH_SPACING = 15

private const val HOST = TextInterceptorHelper.HOST
private const val TAG = "TextInterceptor"
private val HTML_LINE_BREAK = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

@SuppressLint("ObsoleteSdkInt")
private fun htmlToPlainText(html: String): String {
    // Suwayomi removes <br> tags in its Html.fromHtml implementation. Parse
    // each segment separately, then restore the line breaks without passing a
    // placeholder character through its text and font compatibility layers.
    return HTML_LINE_BREAK.split(html).joinToString("\n") { segment ->
        if (Build.VERSION.SDK_INT >= 24) {
            Html.fromHtml(segment, Html.FROM_HTML_MODE_LEGACY).toString()
        } else {
            @Suppress("DEPRECATION")
            Html.fromHtml(segment).toString()
        }
    }
}

class TextInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val url = req.url
        if (url.host != HOST) return chain.proceed(req)

        var bitmap: Bitmap
        var contentSize = 0
        val elapsedMs = measureTimeMillis {

            // title from path[0], body from fragment
            val rawTitle = url.pathSegments.getOrNull(0).orEmpty()
            val rawHtml = Uri.decode(url.encodedFragment.orEmpty())

            contentSize = rawHtml.length

            val headingLayout = rawTitle.takeIf { it.isNotEmpty() }?.let {
                val title = textFixer(it)
                val paint = TextPaint().apply {
                    color = Color.BLACK
                    textSize = HEADING_FONT_SIZE
                    typeface = Typeface.DEFAULT_BOLD
                    isAntiAlias = true
                }
                @Suppress("DEPRECATION")
                StaticLayout(
                    title,
                    paint,
                    (WIDTH - 2 * X_PADDING).toInt(),
                    Layout.Alignment.ALIGN_NORMAL,
                    SPACING_MULT,
                    SPACING_ADD,
                    true
                )
            }

            val fixedBody = textFixer(rawHtml)
            val paragraphs = fixedBody.split('\n')

            val paintBody = TextPaint().apply {
                color = Color.BLACK
                textSize = BODY_FONT_SIZE
                typeface = Typeface.DEFAULT
                isAntiAlias = true
            }

            val bodyLayouts = paragraphs.map { paragraph ->
                @Suppress("DEPRECATION")
                StaticLayout(
                    paragraph.ifEmpty { " " },
                    paintBody,
                    (WIDTH - 2 * X_PADDING).toInt(),
                    Layout.Alignment.ALIGN_NORMAL,
                    SPACING_MULT,
                    SPACING_ADD,
                    true
                )
            }

            val headingHeight = headingLayout?.height ?: 0
            val bodyHeightSum =
                bodyLayouts.sumOf { it.height } +
                    EXTRA_PARAGRAPH_SPACING * (paragraphs.size - 1).coerceAtLeast(0)

            val imgHeight = (headingHeight + bodyHeightSum + 2 * Y_PADDING).toInt()
            bitmap = Bitmap.createBitmap(WIDTH, imgHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            headingLayout?.draw(canvas, X_PADDING, Y_PADDING)
            var y = Y_PADDING + headingHeight
            for (layout in bodyLayouts) {
                layout.draw(canvas, X_PADDING, y)
                y += layout.height + EXTRA_PARAGRAPH_SPACING
            }
        }

        Log.i(TAG, "render finished in ${elapsedMs}ms, " +
            "titleLen=${url.pathSegments.getOrNull(0)?.length ?: 0}, " +
            "bodyLen=${contentSize}"
        )

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)

        return Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(out.toByteArray().toResponseBody("image/png".toMediaType()))
            .build()
    }

    private fun textFixer(html: String): String {
        return htmlToPlainText(html)
    }

    private fun StaticLayout.draw(canvas: Canvas, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        draw(canvas)
        canvas.restore()
    }
}

object TextInterceptorHelper {
    const val HOST = "tachiyomi-lib-textinterceptor"

    fun countLines(html: String): Int {
        try {
            val plain = htmlToPlainText(html)
            val paintBody = TextPaint().apply {
                color = Color.BLACK
                textSize = BODY_FONT_SIZE
                typeface = Typeface.DEFAULT
                isAntiAlias = true
            }
            val layout = if (Build.VERSION.SDK_INT >= 23) {
                StaticLayout.Builder.obtain(
                    plain, 0, plain.length,
                    paintBody, (WIDTH - 2 * X_PADDING).toInt()
                )
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(SPACING_ADD, SPACING_MULT)
                    .setIncludePad(true)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(
                    plain,
                    paintBody,
                    (WIDTH - 2 * X_PADDING).toInt(),
                    Layout.Alignment.ALIGN_NORMAL,
                    SPACING_MULT,
                    SPACING_ADD,
                    true
                )
            }
            return layout.lineCount
        } catch (_: Throwable) {
            return html.length / 22 + 1
        }
    }

    fun createUrl(title: String, text: String): String {
        /**
         * VIRTUAL ENDPOINT (Local Only)
         *
         * This interceptor implements a fake local endpoint.
         * The request is intercepted before any real network or TLS operation.
         *
         * Uses HTTP intentionally.
         * Do NOT switch to HTTPS or network interceptors.
         */
        return "http://$HOST/${Uri.encode(title)}#${Uri.encode(text)}"
    }
}
