package com.luminascan.app.common

import android.graphics.Bitmap
import com.luminascan.app.base.LogUtil
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 灰度图，用于文档边界吸附采样。
 *
 * @author AI-Generated
 */
class GrayImage(
    val width: Int,
    val height: Int,
    private val mPixels: FloatArray
) {

    init {
        require(width > 0 && height > 0 && mPixels.size == width * height) {
            "gray image size mismatch"
        }
    }

    fun sample(x: Float, y: Float): Float {
        val maxX = (width - 1).toFloat()
        val maxY = (height - 1).toFloat()
        val cx = x.coerceIn(0f, maxX)
        val cy = y.coerceIn(0f, maxY)
        val x0 = cx.toInt().coerceAtMost(width - 1)
        val y0 = cy.toInt().coerceAtMost(height - 1)
        val x1 = min(x0 + 1, width - 1)
        val y1 = min(y0 + 1, height - 1)
        val fx = cx - x0
        val fy = cy - y0
        val top = mPixels[y0 * width + x0] * (1f - fx) + mPixels[y0 * width + x1] * fx
        val bottom = mPixels[y1 * width + x0] * (1f - fx) + mPixels[y1 * width + x1] * fx
        return top * (1f - fy) + bottom * fy
    }
}

/**
 * 边缘吸附结果。
 *
 * @param cornersFlat 校正后的归一化四角
 * @param isRefined 是否发生了边界校正
 * @param shifts 四边位移像素数（正值向外、负值向内，基于灰度图尺度）
 * @author AI-Generated
 */
data class EdgeSnapResult(
    val cornersFlat: List<Float>,
    val isRefined: Boolean,
    val shifts: List<Float>
)

/**
 * 沿 AI 四边双向搜索纸边亮暗跃变，裁到纸边内侧并去除周边背景。
 *
 * @author AI-Generated
 */
object EdgeSnapRefiner {

    const val IN_FRAC = 0.04f
    private const val OUT_FRAC = 0.035f
    private const val TRIM_FRAC = 0.0025f
    private const val TAG = "EdgeSnapRefiner"
    private const val MIN_CONTRAST = 6f
    private const val PENALTY = 0.30f
    private const val PEAK_KEEP = 0.55f
    private const val GRID_STEPS = 40
    private const val SAMPLE_COUNT = 15
    private const val MIN_SIDE_PX = 8f
    private const val MIN_AREA_RATIO = 0.85
    private const val MAX_AREA_RATIO = 1.25
    private const val GRAY_MAX_DIM = 1024
    private const val LUMA_R = 0.299f
    private const val LUMA_G = 0.587f
    private const val LUMA_B = 0.114f

    private data class SideLine(val a: Pt, val b: Pt, val shift: Float)

    /**
     * 从位图抽样灰度并执行边界吸附，失败时返回原四角。
     */
    fun refineBitmap(bitmap: Bitmap, cornersFlat: List<Float>): EdgeSnapResult {
        if (cornersFlat.size != 8 || bitmap.width < 16 || bitmap.height < 16 || bitmap.isRecycled) {
            return EdgeSnapResult(cornersFlat, false, emptyList())
        }
        var scaled: Bitmap? = null
        return try {
            val maxSide = max(bitmap.width, bitmap.height)
            val scale = min(1f, GRAY_MAX_DIM.toFloat() / maxSide.toFloat())
            val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(16)
            val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(16)
            val sampleBitmap = if (targetW == bitmap.width && targetH == bitmap.height) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true).also { scaled = it }
            }
            val pixels = IntArray(targetW * targetH)
            sampleBitmap.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
            val gray = FloatArray(pixels.size) { index ->
                val color = pixels[index]
                val r = (color shr 16) and 0xFF
                val g = (color shr 8) and 0xFF
                val b = color and 0xFF
                r * LUMA_R + g * LUMA_G + b * LUMA_B
            }
            refine(cornersFlat, GrayImage(targetW, targetH, gray))
        } catch (e: IllegalArgumentException) {
            LogUtil.w(TAG, "边缘吸附参数异常: ${e.message}")
            EdgeSnapResult(cornersFlat, false, emptyList())
        } catch (e: OutOfMemoryError) {
            LogUtil.w(TAG, "边缘吸附内存不足，保留原边框")
            EdgeSnapResult(cornersFlat, false, emptyList())
        } finally {
            if (scaled != null && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    /**
     * 在灰度图上双向修正 AI 四角。
     */
    fun refine(cornersFlat: List<Float>, gray: GrayImage): EdgeSnapResult {
        if (cornersFlat.size != 8) {
            return EdgeSnapResult(cornersFlat, false, emptyList())
        }
        val base = QuadGeometry.canonicalize(QuadGeometry.fromFlat(cornersFlat))
        if (!QuadGeometry.isPlausibleNormalized(base, 0.02, 0.999)) {
            return EdgeSnapResult(QuadGeometry.toFlat(base), false, emptyList())
        }
        val w = (gray.width - 1).toFloat()
        val h = (gray.height - 1).toFloat()
        val px = base.map { Pt(it.x * w, it.y * h) }
        val center = Pt(px.sumOf { it.x } / 4.0, px.sumOf { it.y } / 4.0)
        val lines = ArrayList<SideLine>(4)
        val shifts = ArrayList<Float>(4)
        for (i in 0 until 4) {
            val a = px[i]
            val b = px[(i + 1) % 4]
            val line = adjustSide(gray, a, b, center) ?: return fallbackTrim(base)
            lines.add(line)
            shifts.add(line.shift)
        }
        val refined = ArrayList<Pt>(4)
        for (i in 0 until 4) {
            val prev = lines[(i + 3) % 4]
            val current = lines[i]
            val corner = intersect(prev.a, prev.b, current.a, current.b)
                ?: return fallbackTrim(base)
            refined.add(Pt((corner.x / w).coerceIn(0.0, 1.0), (corner.y / h).coerceIn(0.0, 1.0)))
        }
        val candidate = QuadGeometry.canonicalize(refined)
        if (!isValidAdjustment(base, candidate)) {
            return fallbackTrim(base)
        }
        return EdgeSnapResult(QuadGeometry.toFlat(candidate), true, shifts)
    }

    private fun adjustSide(gray: GrayImage, a: Pt, b: Pt, center: Pt): SideLine? {
        val vx = b.x - a.x
        val vy = b.y - a.y
        val length = hypot(vx, vy)
        if (length < MIN_SIDE_PX) {
            return null
        }
        val ux = vx / length
        val uy = vy / length
        var nx = -uy
        var ny = ux
        val midX = (a.x + b.x) * 0.5
        val midY = (a.y + b.y) * 0.5
        val inward = (center.x - midX) * nx + (center.y - midY) * ny
        if (inward < 0.0) {
            nx = -nx
            ny = -ny
        }
        val outX = -nx
        val outY = -ny
        val lengthF = length.toFloat()
        val minD = -IN_FRAC * lengthF
        val maxD = OUT_FRAC * lengthF
        val maxAbs = max(IN_FRAC, OUT_FRAC) * lengthF
        val total = maxD - minD
        val step = max(0.5f, total / GRID_STEPS)
        val count = (total / step).toInt() + 1
        val ds = FloatArray(count) { (minD + it * step).coerceAtMost(maxD) }
        val delta = max(1.5f, 0.003f * lengthF)
        val scores = FloatArray(count)
        for (k in 0 until count) {
            val d = ds[k]
            val diffs = FloatArray(SAMPLE_COUNT)
            for (s in 0 until SAMPLE_COUNT) {
                val t = 0.10f + 0.80f * s / (SAMPLE_COUNT - 1).toFloat()
                val qx = (a.x + vx * t).toFloat()
                val qy = (a.y + vy * t).toFloat()
                val inX = qx + outX.toFloat() * (d - delta)
                val inY = qy + outY.toFloat() * (d - delta)
                val outPx = qx + outX.toFloat() * (d + delta)
                val outPy = qy + outY.toFloat() * (d + delta)
                diffs[s] = abs(gray.sample(inX, inY) - gray.sample(outPx, outPy))
            }
            scores[k] = median(diffs)
        }
        val smoothed = FloatArray(count) { index ->
            val prev = scores[(index - 1).coerceAtLeast(0)]
            val next = scores[(index + 1).coerceAtMost(count - 1)]
            (prev + 2f * scores[index] + next) * 0.25f
        }
        val peak = smoothed.maxOrNull() ?: 0f
        val trim = TRIM_FRAC * lengthF
        if (peak < MIN_CONTRAST) {
            return shiftLine(a, b, outX, outY, -trim)
        }
        var bestIndex = 0
        var bestScore = -Float.MAX_VALUE
        for (k in 0 until count) {
            val value = smoothed[k] / peak - PENALTY * (abs(ds[k]) / maxAbs)
            if (value > bestScore) {
                bestScore = value
                bestIndex = k
            }
        }
        val shift = if (smoothed[bestIndex] < PEAK_KEEP * peak) {
            -trim
        } else {
            ds[bestIndex] - trim
        }
        return shiftLine(a, b, outX, outY, shift)
    }

    private fun shiftLine(a: Pt, b: Pt, outX: Double, outY: Double, shift: Float): SideLine {
        val dx = outX * shift
        val dy = outY * shift
        return SideLine(Pt(a.x + dx, a.y + dy), Pt(b.x + dx, b.y + dy), shift)
    }

    private fun fallbackTrim(base: List<Pt>): EdgeSnapResult {
        val center = Pt(base.sumOf { it.x } / 4.0, base.sumOf { it.y } / 4.0)
        val factor = 1.0 - 2.0 * TRIM_FRAC
        val trimmed = base.map {
            Pt(
                (center.x + (it.x - center.x) * factor).coerceIn(0.0, 1.0),
                (center.y + (it.y - center.y) * factor).coerceIn(0.0, 1.0)
            )
        }
        val candidate = QuadGeometry.canonicalize(trimmed)
        if (!isValidAdjustment(base, candidate)) {
            return EdgeSnapResult(QuadGeometry.toFlat(base), false, emptyList())
        }
        return EdgeSnapResult(QuadGeometry.toFlat(candidate), true, emptyList())
    }

    private fun isValidAdjustment(base: List<Pt>, candidate: List<Pt>): Boolean {
        if (!QuadGeometry.isPlausibleNormalized(candidate, 0.02, 0.999)) {
            return false
        }
        val baseArea = QuadGeometry.area(base)
        val candidateArea = QuadGeometry.area(candidate)
        if (baseArea <= 0.0) {
            return false
        }
        val ratio = candidateArea / baseArea
        return ratio in MIN_AREA_RATIO..MAX_AREA_RATIO
    }

    private fun intersect(p1: Pt, p2: Pt, p3: Pt, p4: Pt): Pt? {
        val d = (p1.x - p2.x) * (p3.y - p4.y) - (p1.y - p2.y) * (p3.x - p4.x)
        if (abs(d) < 1e-9) {
            return null
        }
        val a = p1.x * p2.y - p1.y * p2.x
        val b = p3.x * p4.y - p3.y * p4.x
        return Pt(
            (a * (p3.x - p4.x) - (p1.x - p2.x) * b) / d,
            (a * (p3.y - p4.y) - (p1.y - p2.y) * b) / d
        )
    }

    private fun median(values: FloatArray): Float {
        values.sort()
        return values[values.size / 2]
    }
}
