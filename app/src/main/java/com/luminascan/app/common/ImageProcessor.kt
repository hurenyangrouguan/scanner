package com.luminascan.app.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.luminascan.app.base.LogUtil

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

    const val MAX_PROCESS_DIM = 3200
    private const val TAG = "ImageProcessor"
    private const val MIN_STRETCH_SPAN = 40
    private const val MIN_LUMA_SPAN = 32

    /**
     * 裁切结果。
     *
     * @param bitmap 成片位图
     * @param isPoseCorrected 是否应用了姿态校正
     * @author AI-Generated
     */
    data class CropResult(val bitmap: Bitmap, val isPoseCorrected: Boolean)

    /**
     * 按归一化四边形做透视校正，返回新的位图。
     */
    fun cropPerspective(src: Bitmap, cornersFlat: List<Float>, maxDim: Int = MAX_PROCESS_DIM): Bitmap {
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
        maxDim: Int = MAX_PROCESS_DIM
    ): CropResult {
        val corners = QuadGeometry.clampToUnit(QuadGeometry.canonicalize(QuadGeometry.fromFlat(cornersFlat)))
        val canonicalFlat = QuadGeometry.toFlat(corners)
        if (QuadGeometry.isFullFrame(corners, 0.004)) {
            val size = QuadGeometry.cropTargetSize(corners, src.width, src.height, maxDim)
            return CropResult(scaleCopy(src, size), false)
        }
        val plan = SensorRectifier.plan(canonicalFlat, src.width, src.height, pose, focalPx)
        val size = SensorRectifier.targetSize(canonicalFlat, src.width, src.height, maxDim, plan)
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
        return try {
            val output = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(src, matrix, paint)
            CropResult(output, plan.isApplied)
        } catch (e: IllegalArgumentException) {
            LogUtil.e(TAG, "透视裁切失败", e)
            CropResult(scaleCopy(src, size), false)
        } catch (e: OutOfMemoryError) {
            LogUtil.e(TAG, "透视裁切内存不足", e)
            val half = ImageSize(
                (size.width / 2).coerceAtLeast(16),
                (size.height / 2).coerceAtLeast(16)
            )
            CropResult(scaleCopy(src, half), plan.isApplied)
        }
    }

    /**
     * 原位应用扫描滤镜。
     */
    fun applyFilterInPlace(bitmap: Bitmap, filter: FilterType) {
        if (filter == FilterType.ORIGINAL || bitmap.isRecycled) {
            return
        }
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        when (filter) {
            FilterType.ENHANCE -> enhanceColor(pixels)
            FilterType.BW -> renderMonochrome(pixels, isBlackWhite = true)
            FilterType.GRAY -> renderMonochrome(pixels, isBlackWhite = false)
            FilterType.ORIGINAL -> Unit
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    private fun enhanceColor(pixels: IntArray) {
        val histR = IntArray(256)
        val histG = IntArray(256)
        val histB = IntArray(256)
        for (pixel in pixels) {
            histR[(pixel shr 16) and 0xFF]++
            histG[(pixel shr 8) and 0xFF]++
            histB[pixel and 0xFF]++
        }
        val total = pixels.size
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
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val r = ((pixel shr 16) and 0xFF).let { if (useR) (((it - rLo) * rScale).toInt()).coerceIn(0, 255) else it }
            val g = ((pixel shr 8) and 0xFF).let { if (useG) (((it - gLo) * gScale).toInt()).coerceIn(0, 255) else it }
            val b = (pixel and 0xFF).let { if (useB) (((it - bLo) * bScale).toInt()).coerceIn(0, 255) else it }
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private fun renderMonochrome(pixels: IntArray, isBlackWhite: Boolean) {
        val rawHist = IntArray(256)
        for (pixel in pixels) {
            rawHist[luma(pixel)]++
        }
        val total = pixels.size
        var lo = percentile(rawHist, total, 0.015)
        var hi = percentile(rawHist, total, 0.985)
        if (hi - lo < MIN_LUMA_SPAN) {
            lo = 0
            hi = 255
        }
        val span = (hi - lo).coerceAtLeast(1)
        if (!isBlackWhite) {
            for (i in pixels.indices) {
                val value = (((luma(pixels[i]) - lo) * 255) / span).coerceIn(0, 255)
                pixels[i] = (0xFF shl 24) or (value shl 16) or (value shl 8) or value
            }
            return
        }
        val normalizedHist = IntArray(256)
        for (pixel in pixels) {
            normalizedHist[(((luma(pixel) - lo) * 255) / span).coerceIn(0, 255)]++
        }
        val threshold = otsuThreshold(normalizedHist, total)
        for (i in pixels.indices) {
            val value = (((luma(pixels[i]) - lo) * 255) / span).coerceIn(0, 255)
            val out = if (value > threshold) 255 else 0
            pixels[i] = (0xFF shl 24) or (out shl 16) or (out shl 8) or out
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
}
