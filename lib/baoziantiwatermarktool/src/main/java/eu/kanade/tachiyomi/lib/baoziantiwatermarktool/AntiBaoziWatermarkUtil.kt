package eu.kanade.tachiyomi.lib.baoziantiwatermarktool

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Log
import kotlin.math.abs
import kotlin.math.min

enum class RemovalMode { NONE, BANNER_ONLY, FULL_CLEAN }

/**
 * 固定的橫幅高度（以像素為單位）
 * 對應範例圖 template_banner.jpg 的高度。
 */
const val WATERMARK_BANNER_HEIGHT = 200
const val WATERMARK_SIMILARITY_THRESHOLD = 0.85f

class AntiBaoziWatermarkUtil {
    val bannerTemplate: Bitmap? by lazy {
        val resource = this::class.java.getResourceAsStream("/assets/template_banner.jpg")
        return@lazy resource?.let {
            Log.i("AntiBaoziWatermarkUtil", "Loaded banner template.")
            BitmapFactory.decodeStream(it)
        }
    }

    fun process(bitmap: Bitmap, mode: RemovalMode): Bitmap {
        if (mode == RemovalMode.NONE) return bitmap

        val bmp =
            if (bitmap.isMutable && bitmap.config == Bitmap.Config.ARGB_8888) {
                bitmap
            } else {
                bitmap.copy(Bitmap.Config.ARGB_8888, true)
            }

        // 目前 FULL_CLEAN == BANNER_ONLY（水印先停用）
        if (mode == RemovalMode.BANNER_ONLY || mode == RemovalMode.FULL_CLEAN) {
            return removeBannerBands(bmp)
        }

        return bmp
    }

    /**
     * 移除上下各一條可能是橫幅水印的區塊
     */
    private fun removeBannerBands(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w == 0 || h == 0) return src
        // 沒有範例圖就不要動圖
        val tpl = bannerTemplate ?: return src.also {
            Log.e("AntiBaoziWatermarkUtil", "No banner template found")
        }

        val bandH = WATERMARK_BANNER_HEIGHT.coerceAtMost(h / 2)

        var cutTop = 0
        var cutBottom = 0

        if (isBannerRegion(src, tpl, 0, bandH)) {
            cutTop = bandH
        }

        if (isBannerRegion(src, tpl, h - bandH, h)) {
            cutBottom = bandH
        }

        if (cutTop == 0 && cutBottom == 0) return src

        val newH = h - cutTop - cutBottom
        if (newH <= 0) return src

        return Bitmap.createBitmap(src, 0, cutTop, w, newH)
    }

    /**
     * 先做便宜的黃色 + 位置檢查，通過後再與 template_banner 進行相似度比對。
     * 只有同時符合兩個條件才會被視為橫幅。
     */
    private fun isBannerRegion(
        bmp: Bitmap,
        tpl: Bitmap,
        yStartRaw: Int,
        yEndRaw: Int
    ): Boolean {
        val w = bmp.width
        val h = bmp.height

        val yStart = yStartRaw.coerceIn(0, h)
        val yEnd = yEndRaw.coerceIn(0, h)
        if (yEnd <= yStart) return false

        // 1. 快速檢查：區域內是否有"置中"的黃色 blob
        var yellowHits = 0
        var minYellowX = Int.MAX_VALUE
        var maxYellowX = -1

        val step = 4
        for (y in yStart until yEnd step step) {
            val sy = min(y, h - 2)
            for (x in 0 until w step step) {
                val sx = min(x, w - 2)
                val c = bmp.getPixel(sx, sy)
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)

                if (isBaoziYellow(r, g, b)) {
                    yellowHits++
                    if (sx < minYellowX) minYellowX = sx
                    if (sx > maxYellowX) maxYellowX = sx
                }
            }
        }

        if (yellowHits < 3) return false

        if (minYellowX == Int.MAX_VALUE || maxYellowX < 0) return false
        val blobCenterX = (minYellowX + maxYellowX) / 2f
        val centerStart = w * 0.335f
        val centerEnd = w * 0.664f
        val isCentered = blobCenterX in centerStart..centerEnd
        if (!isCentered) return false

        // 2. 與 template_banner 做相似度比對（特徵分析）
        val bandHeight = yEnd - yStart
        if (bandHeight <= 0) return false

        // 取出當前 band 並縮放到與模板相同尺寸
        val band = Bitmap.createBitmap(bmp, 0, yStart, w, bandHeight)

        val targetWidth = 256
        val targetHeight = (targetWidth.toFloat() * tpl.height / tpl.width).toInt().coerceAtLeast(32)

        val scaledBand = Bitmap.createScaledBitmap(band, targetWidth, targetHeight, true)
        val scaledTpl = Bitmap.createScaledBitmap(tpl, targetWidth, targetHeight, true)

        val similarity = computeBannerSimilarity(scaledBand, scaledTpl)

        // 相似度閾值設定成 0.85 表示兩者非常接近
        return similarity >= WATERMARK_SIMILARITY_THRESHOLD
    }

    /**
     * 計算兩張等尺寸圖片的顏色相似度（0~1，越接近 1 越相似）
     * 使用平均 RGB 差異作為度量。
     */
    private fun computeBannerSimilarity(b1: Bitmap, b2: Bitmap): Float {
        val w = b1.width
        val h = b1.height
        if (w != b2.width || h != b2.height || w == 0 || h == 0) return 0f

        var totalDiff = 0L
        var count = 0

        val stepX = maxOf(1, w / 64)
        val stepY = maxOf(1, h / 32)

        for (y in 0 until h step stepY) {
            for (x in 0 until w step stepX) {
                val c1 = b1.getPixel(x, y)
                val c2 = b2.getPixel(x, y)

                val dr = abs(Color.red(c1) - Color.red(c2))
                val dg = abs(Color.green(c1) - Color.green(c2))
                val db = abs(Color.blue(c1) - Color.blue(c2))

                val diff = (dr + dg + db) / 3
                totalDiff += diff
                count++
            }
        }

        if (count == 0) return 0f

        val meanDiff = totalDiff.toFloat() / count.toFloat()   // 0..255
        val similarity = 1f - (meanDiff / 255f)
        return similarity.coerceIn(0f, 1f)
    }

    /**
     * color picker 確認：
     *  - 包子 icon: rgba(253, 212, 3)
     *  - 手指 emoji: rgb(252, 194, 28)
     */
    private fun isBaoziYellow(r: Int, g: Int, b: Int): Boolean {
        val hsv = FloatArray(3)
        Color.RGBToHSV(r, g, b, hsv)
        val h = hsv[0]     // Hue: 0–360
        val s = hsv[1]     // Saturation: 0–1
        val v = hsv[2]     // Value/Brightness: 0–1

        val hueMatch = (h in 40f..65f)
        val saturationMatch = (s >= 0.45f)
        val brightnessMatch = (v >= 0.60f)

        return hueMatch && saturationMatch && brightnessMatch
    }
}
