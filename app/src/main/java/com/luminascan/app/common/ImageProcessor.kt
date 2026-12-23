package com.luminascan.app.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.luminascan.app.base.LogUtil
import kotlin.math.sqrt

/**
 * 扫描滤镜类型。
 *
 * @author AI-Generated
 */
enum class FilterType(val key: String) {

    ORIGINAL("original"),
    ENHANCE("enhance"),
    BW("bw"),
    GRAY("gray");

    companion object {

        fun fromKey(key: String?): FilterType {
            return entries.firstOrNull { it.key == key } ?: ENHANCE
        }
    }
}

/**
 * 透视裁切与文档画质增强。
 *
 * @author AI-Generated
 */
object ImageProcessor {

    const val JPEG_QUALITY = 98
    private const val TAG = "ImageProcessor"
    private const val MIN_STRETCH_SPAN = 40
    private const val MIN_LUMA_SPAN = 32
    private const val STRIP_ROWS = 64
    private const val DEFAULT_PROCESS_DIM = 5120
    private const val MIN_PROCESS_DIM = 2560
    private const val HARD_MAX_PROCESS_DIM = 8192
    private const val MIN_FALLBACK_DIM = 1600
    private const val MIN_MEMORY_BYTES = 64L * 1024L * 1024L
    private const val PEAK_BUDGET_RATIO = 0.60
    private const val BYTES_PER_PIXEL = 4.0
    private const val FOUR_THREE_AREA_FACTOR = 0.75

    /**
     * 裁切结果。
     *
     * @param bitmap 成片位图
     * @param isPoseCorrected 是否应用了姿态校正
     * @author AI-Generated
     */
    data class CropResult(val bitmap: Bitmap, val isPoseCorrected: Boolean)

    /**
     * 按堆上限估算的成片长边上限，兼顾原图与成片同时驻留的峰值内存。
     */
    fun maxProcessDim(): Int {
        val maxBytes = Runtime.getRuntime().maxMemory()
        if (maxBytes < MIN_MEMORY_BYTES) {
            return DEFAULT_PROCESS_DIM
        }
        val halfBudgetPixels = maxBytes * PEAK_BUDGET_RATIO / 2.0 / BYTES_PER_PIXEL
        val side = sqrt(halfBudgetPixels / FOUR_THREE_AREA_FACTOR)
        return side.toInt().coerceIn(MIN_PROCESS_DIM, HARD_MAX_PROCESS_DIM)
    }

    /**
     * 按归一化四边形做透视校正，返回新的位图。
     */
    fun cropPerspective(src: Bitmap, cornersFlat: List<Float>, maxDim: Int = 0): Bitmap {
        return cropPerspectiveWithPose(src, cornersFlat, null, 0f, maxDim).bitmap
    }

    /**
     * 带姿态参数的透视裁切，按传感器方案校正长宽比与页面方向。
     */
    fun cropPerspectiveWithPose(
        src: Bitmap,
        cornersFlat: List<Float>,
        pose: ScanPose?,
        focalPx: Float,
        maxDim: Int = 0
    ): CropResult {
        val limit = if (maxDim > 0) maxDim else maxProcessDim()
        val corners = QuadGeometry.clampToUnit(QuadGeometry.canonicalize(QuadGeometry.fromFlat(cornersFlat)))
        val canonicalFlat = QuadGeometry.toFlat(corners)
        if (QuadGeometry.isFullFrame(corners, 0.004)) {
            return CropResult(cropFullFrame(src, corners, limit), false)
        }
        val plan = SensorRectifier.plan(canonicalFlat, src.width, src.height, pose, focalPx)
        var attemptDim = limit
        while (true) {
            val size = SensorRectifier.targetSize(canonicalFlat, src.width, src.height, attemptDim, plan)
            try {
                return renderPerspective(src, corners, plan, size)
            } catch (e: OutOfMemoryError) {
                LogUtil.w(TAG, "透视裁切内存不足，降低目标分辨率重试: dim=$attemptDim")
                if (attemptDim <= MIN_FALLBACK_DIM) {
                    throw e
                }
                attemptDim = maxOf(MIN_FALLBACK_DIM, attemptDim * 2 / 3)
            }
        }
    }

    /**
     * 原位应用扫描滤镜，按行分条处理以避免整图像素数组占用。
     */
    fun applyFilterInPlace(bitmap: Bitmap, filter: FilterType) {
        if (filter == FilterType.ORIGINAL || bitmap.isRecycled) {
            return
        }
        when (filter) {
            FilterType.ENHANCE -> enhanceColor(bitmap)
            FilterType.BW -> renderMonochrome(bitmap, isBlackWhite = true)
            FilterType.GRAY -> renderMonochrome(bitmap, isBlackWhite = false)
            FilterType.ORIGINAL -> Unit
        }
    }

    private fun cropFullFrame(src: Bitmap, corners: List<Pt>, limit: Int): Bitmap {
        var attemptDim = limit
        while (true) {
            val size = QuadGeometry.cropTargetSize(corners, src.width, src.height, attemptDim)
            try {
                return scaleCopy(src, size)
            } catch (e: OutOfMemoryError) {
                LogUtil.w(TAG, "整幅画面缩放内存不足，降低目标分辨率重试: dim=$attemptDim")
                if (attemptDim <= MIN_FALLBACK_DIM) {
                    throw e
                }
                attemptDim = maxOf(MIN_FALLBACK_DIM, attemptDim * 2 / 3)
            }
        }
    }

    private fun renderPerspective(
        src: Bitmap,
        corners: List<Pt>,
        plan: RectifyPlan,
        size: ImageSize
    ): CropResult {
        val w = (src.width - 1).coerceAtLeast(1).toFloat()
        val h = (src.height - 1).coerceAtLeast(1).toFloat()
        val srcPoints = FloatArray(8)
        val turns = ((plan.rotationTurnsCcw % 4) + 4) % 4
        for (i in 0 until 4) {
            val corner = corners[(i + turns) % 4]
            srcPoints[i * 2] = (corner.x * w).toFloat()
            srcPoints[i * 2 + 1] = (corner.y * h).toFloat()
        }
        val dstPoints = floatArrayOf(
            0f, 0f,
            size.width.toFloat(), 0f,
            size.width.toFloat(), size.height.toFloat(),
            0f, size.height.toFloat()
        )
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)) {
            LogUtil.w(TAG, "透视矩阵求解失败，回退为整图缩放")
            return CropResult(scaleCopy(src, size), false)
        }
        var output: Bitmap? = null
        return try {
            val created = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            output = created
            val canvas = Canvas(created)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(src, matrix, paint)
            CropResult(created, plan.isApplied)
        } catch (e: IllegalArgumentException) {
            recycleQuietly(output)
            LogUtil.e(TAG, "透视裁切失败", e)
            CropResult(scaleCopy(src, size), false)
        } catch (e: OutOfMemoryError) {
            recycleQuietly(output)
            throw e
        }
    }

    private fun enhanceColor(bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return
        }
        val strip = IntArray(width * minOf(STRIP_ROWS, height))
        val histR = IntArray(256)
        val histG = IntArray(256)
        val histB = IntArray(256)
        var y = 0
        while (y < height) {
            val rows = minOf(STRIP_ROWS, height - y)
            forEachPixel(bitmap, strip, width, y, rows) { pixel ->
                histR[(pixel shr 16) and 0xFF]++
                histG[(pixel shr 8) and 0xFF]++
                histB[pixel and 0xFF]++
            }
            y += rows
        }
        val total = width * height
        val rLo = percentile(histR, total, 0.015)
        val rHi = percentile(histR, total, 0.985)
        val gLo = percentile(histG, total, 0.015)
        val gHi = percentile(histG, total, 0.985)
        val bLo = percentile(histB, total, 0.015)
        val bHi = percentile(histB, total, 0.985)
        val useR = rHi - rLo >= MIN_STRETCH_SPAN
        val useG = gHi - gLo >= MIN_STRETCH_SPAN
        val useB = bHi - bLo >= MIN_STRETCH_SPAN
        val rScale = if (useR) 255.0 / (rHi - rLo) else 0.0
        val gScale = if (useG) 255.0 / (gHi - gLo) else 0.0
        val bScale = if (useB) 255.0 / (bHi - bLo) else 0.0
        y = 0
        while (y < height) {
            val rows = minOf(STRIP_ROWS, height - y)
            val count = width * rows
            bitmap.getPixels(strip, 0, width, 0, y, width, rows)
            for (i in 0 until count) {
                val pixel = strip[i]
                val r = ((pixel shr 16) and 0xFF).let {
                    if (useR) (((it - rLo) * rScale).toInt()).coerceIn(0, 255) else it
                }
                val g = ((pixel shr 8) and 0xFF).let {
                    if (useG) (((it - gLo) * gScale).toInt()).coerceIn(0, 255) else it
                }
                val b = (pixel and 0xFF).let {
                    if (useB) (((it - bLo) * bScale).toInt()).coerceIn(0, 255) else it
                }
                strip[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            bitmap.setPixels(strip, 0, width, 0, y, width, rows)
            y += rows
        }
    }

    private inline fun forEachPixel(
        bitmap: Bitmap,
        strip: IntArray,
        width: Int,
        y: Int,
        rows: Int,
        action: (Int) -> Unit
    ) {
        bitmap.getPixels(strip, 0, width, 0, y, width, rows)
        val count = width * rows
        for (i in 0 until count) {
            action(strip[i])
        }
    }

    private fun renderMonochrome(bitmap: Bitmap, isBlackWhite: Boolean) {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return
        }
        val strip = IntArray(width * minOf(STRIP_ROWS, height))
        val rawHist = IntArray(256)
        var y = 0
        while (y < height) {
            val rows = minOf(STRIP_ROWS, height - y)
            forEachPixel(bitmap, strip, width, y, rows) { pixel ->
                rawHist[luma(pixel)]++
            }
            y += rows
        }
        val total = width * height
        var lo = percentile(rawHist, total, 0.015)
        var hi = percentile(rawHist, total, 0.985)
        if (hi - lo < MIN_LUMA_SPAN) {
            lo = 0
            hi = 255
        }
        val span = (hi - lo).coerceAtLeast(1)
        val normalized = IntArray(256) { v ->
            (((v - lo) * 255) / span).coerceIn(0, 255)
        }
        val outLut: IntArray
        if (isBlackWhite) {
            val normalizedHist = IntArray(256)
            for (v in 0..255) {
                normalizedHist[normalized[v]] += rawHist[v]
            }
            val threshold = otsuThreshold(normalizedHist, total)
            outLut = IntArray(256) { v -> if (normalized[v] > threshold) 255 else 0 }
        } else {
            outLut = normalized
        }
        y = 0
        while (y < height) {
            val rows = minOf(STRIP_ROWS, height - y)
            val count = width * rows
            bitmap.getPixels(strip, 0, width, 0, y, width, rows)
            for (i in 0 until count) {
                val value = outLut[luma(strip[i])]
                strip[i] = (0xFF shl 24) or (value shl 16) or (value shl 8) or value
            }
            bitmap.setPixels(strip, 0, width, 0, y, width, rows)
            y += rows
        }
    }

    private fun luma(pixel: Int): Int {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 77 + g * 150 + b * 29) shr 8
    }

    private fun percentile(hist: IntArray, total: Int, fraction: Double): Int {
        val target = (total * fraction).toInt().coerceAtLeast(1)
        var sum = 0
        for (value in 0..255) {
            sum += hist[value]
            if (sum >= target) {
                return value
            }
        }
        return 255
    }

    private fun otsuThreshold(hist: IntArray, total: Int): Int {
        var sumAll = 0.0
        for (value in 0..255) {
            sumAll += value.toDouble() * hist[value]
        }
        var weightBackground = 0
        var sumBackground = 0.0
        var bestVariance = -1.0
        var threshold = 127
        for (value in 0..255) {
            weightBackground += hist[value]
            if (weightBackground == 0) {
                continue
            }
            val weightForeground = total - weightBackground
            if (weightForeground == 0) {
                break
            }
            sumBackground += value.toDouble() * hist[value]
            val meanBackground = sumBackground / weightBackground
            val meanForeground = (sumAll - sumBackground) / weightForeground
            val diff = meanBackground - meanForeground
            val variance = weightBackground.toDouble() * weightForeground * diff * diff
            if (variance > bestVariance) {
                bestVariance = variance
                threshold = value
            }
        }
        return threshold
    }

    private fun scaleCopy(src: Bitmap, size: ImageSize): Bitmap {
        if (src.width == size.width && src.height == size.height) {
            return src.copy(Bitmap.Config.ARGB_8888, false)
        }
        return Bitmap.createScaledBitmap(src, size.width, size.height, true)
    }

    private fun recycleQuietly(bitmap: Bitmap?) {
        if (bitmap != null && !bitmap.isRecycled) {
            bitmap.recycle()
        }
    }

}
