package com.luminascan.app.ml

import java.nio.FloatBuffer
import kotlin.math.max

/**
 * DocAligner 输入预处理与多光照增强变体，像素格式为 ARGB 8888。
 *
 * @author AI-Generated
 */
object AlignerPreprocess {

    const val SIZE = 256
    const val PIXELS = SIZE * SIZE
    private const val R = 12
    private const val PAD_SIZE = SIZE + 2 * R
    private const val INTEGRAL_WIDTH = PAD_SIZE + 1
    private const val WINDOW_AREA = 25.0f * 25.0f
    private const val GAIN = 210.0f
    private const val BIAS = 20.0f
    private const val MIN_SPAN = 8
    private const val MIN_PERCENT = 0.01
    private const val MAX_PERCENT = 0.99

    fun lumaEqualize(base: IntArray): IntArray {
        require(base.size == PIXELS) { "base must contain $PIXELS pixels" }
        val lumaInt = IntArray(PIXELS)
        val lumaFloat = FloatArray(PIXELS)
        val hist = IntArray(256)
        for (i in 0 until PIXELS) {
            val c = base[i]
            val sum = 77 * ((c shr 16) and 0xFF) + 150 * ((c shr 8) and 0xFF) + 29 * (c and 0xFF)
            val yi = sum shr 8
            lumaInt[i] = yi
            lumaFloat[i] = sum / 256f
            hist[yi]++
        }
        val cdf = IntArray(256)
        var running = 0
        for (i in 0..255) {
            running += hist[i]
            cdf[i] = running
        }
        val cdfMin = cdf.firstOrNull { it > 0 } ?: return base.copyOf()
        val total = cdf[255]
        val denom = max(1, total - cdfMin).toDouble()
        val lut = IntArray(256) { i ->
            ((cdf[i] - cdfMin) * 255.0 / denom).toInt().coerceIn(0, 255)
        }
        val out = IntArray(PIXELS)
        for (i in 0 until PIXELS) {
            val c = base[i]
            val yi = lumaInt[i]
            val scale = if (yi > 4) {
                (lut[yi] / max(lumaFloat[i], 1f)).coerceIn(0f, 8f)
            } else {
                1f
            }
            val r = ((((c shr 16) and 0xFF) * scale).toInt()).coerceIn(0, 255)
            val g = ((((c shr 8) and 0xFF) * scale).toInt()).coerceIn(0, 255)
            val b = (((c and 0xFF) * scale).toInt()).coerceIn(0, 255)
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    fun localNormalize(base: IntArray): IntArray {
        require(base.size == PIXELS) { "base must contain $PIXELS pixels" }
        val integrals = Array(3) { IntArray(INTEGRAL_WIDTH * INTEGRAL_WIDTH) }
        for (ch in 0 until 3) {
            val shift = when (ch) {
                0 -> 16
                1 -> 8
                else -> 0
            }
            val integral = integrals[ch]
            for (py in 0 until PAD_SIZE) {
                val sy = reflect101(py - R, SIZE)
                val rowBase = sy * SIZE
                val outRow = (py + 1) * INTEGRAL_WIDTH
                val prevRow = py * INTEGRAL_WIDTH
                var rowSum = 0
                for (px in 0 until PAD_SIZE) {
                    val sx = reflect101(px - R, SIZE)
                    val value = (base[rowBase + sx] shr shift) and 0xFF
                    rowSum += value
                    integral[outRow + px + 1] = integral[prevRow + px + 1] + rowSum
                }
            }
        }
        val out = IntArray(PIXELS)
        for (y in 0 until SIZE) {
            for (x in 0 until SIZE) {
                val right = x + 2 * R + 1
                val bottom = y + 2 * R + 1
                val tl = y * INTEGRAL_WIDTH + x
                val tr = y * INTEGRAL_WIDTH + right
                val bl = bottom * INTEGRAL_WIDTH + x
                val br = bottom * INTEGRAL_WIDTH + right
                var packed = 0xFF shl 24
                for (ch in 0 until 3) {
                    val integral = integrals[ch]
                    val sum = integral[br] - integral[tr] - integral[bl] + integral[tl]
                    val mean = sum / WINDOW_AREA
                    val shift = when (ch) {
                        0 -> 16
                        1 -> 8
                        else -> 0
                    }
                    val src = (base[y * SIZE + x] shr shift) and 0xFF
                    val value = (src / (mean + BIAS) * GAIN).toInt().coerceIn(0, 255)
                    packed = packed or (value shl shift)
                }
                out[y * SIZE + x] = packed
            }
        }
        return autoContrast(out)
    }

    fun autoContrast(base: IntArray): IntArray {
        require(base.size == PIXELS) { "base must contain $PIXELS pixels" }
        val hist = Array(3) { IntArray(256) }
        for (c in base) {
            hist[0][(c shr 16) and 0xFF]++
            hist[1][(c shr 8) and 0xFF]++
            hist[2][c and 0xFF]++
        }
        val luts = Array(3) { ch ->
            val lo = percentile(hist[ch], MIN_PERCENT, PIXELS)
            val hi = percentile(hist[ch], MAX_PERCENT, PIXELS)
            val span = hi - lo
            if (span < MIN_SPAN) {
                null
            } else {
                IntArray(256) { v -> (((v - lo) * 255) / span).coerceIn(0, 255) }
            }
        }
        val out = IntArray(PIXELS)
        for (i in base.indices) {
            val c = base[i]
            val r = luts[0]?.let { it[(c shr 16) and 0xFF] } ?: ((c shr 16) and 0xFF)
            val g = luts[1]?.let { it[(c shr 8) and 0xFF] } ?: ((c shr 8) and 0xFF)
            val b = luts[2]?.let { it[c and 0xFF] } ?: (c and 0xFF)
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    /**
     * 将 ARGB 像素按 BGR 平面顺序写入归一化浮点缓冲。
     */
    fun fillInput(pixels: IntArray, buffer: FloatBuffer) {
        require(pixels.size == PIXELS) { "pixels must contain $PIXELS pixels" }
        for (i in 0 until PIXELS) {
            val color = pixels[i]
            buffer.put(i, (color and 0xFF) / 255f)
            buffer.put(PIXELS + i, ((color shr 8) and 0xFF) / 255f)
            buffer.put(2 * PIXELS + i, ((color shr 16) and 0xFF) / 255f)
        }
    }

    private fun percentile(hist: IntArray, fraction: Double, total: Int): Int {
        val target = (total * fraction).toInt().coerceAtLeast(1)
        var sum = 0
        for (v in 0..255) {
            sum += hist[v]
            if (sum >= target) {
                return v
            }
        }
        return 255
    }

    private fun reflect101(value: Int, size: Int): Int {
        var v = value
        if (v < 0) {
            v = -v
        }
        if (v >= size) {
            v = 2 * size - 2 - v
        }
        return v
    }
}
