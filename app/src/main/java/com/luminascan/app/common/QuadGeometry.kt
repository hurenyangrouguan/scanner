package com.luminascan.app.common

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 归一化平面坐标点。
 *
 * @author AI-Generated
 */
data class Pt(val x: Double, val y: Double) {

    fun dist(other: Pt): Double = hypot(x - other.x, y - other.y)
}

/**
 * 图像尺寸。
 *
 * @author AI-Generated
 */
data class ImageSize(val width: Int, val height: Int)

/**
 * 四边形几何计算工具，坐标约定为左上、右上、右下、左下。
 *
 * @author AI-Generated
 */
object QuadGeometry {

    const val ORDER_TL_TR_BR_BL = "TL,TR,BR,BL"
    private const val EPSILON = 1e-9

    fun fullFrame(): List<Pt> = listOf(
        Pt(0.0, 0.0),
        Pt(1.0, 0.0),
        Pt(1.0, 1.0),
        Pt(0.0, 1.0)
    )

    fun canonicalize(points: List<Pt>): List<Pt> {
        require(points.size == 4) { "quad must contain 4 points" }
        val cx = points.sumOf { it.x } / 4.0
        val cy = points.sumOf { it.y } / 4.0
        val ordered = points.indices.sortedWith(
            compareBy<Int> { atan2(points[it].y - cy, points[it].x - cx) }.thenBy { it }
        )
        var tlPos = 0
        var bestSum = Double.POSITIVE_INFINITY
        for (i in 0 until 4) {
            val p = points[ordered[i]]
            val sum = p.x + p.y
            if (sum < bestSum) {
                bestSum = sum
                tlPos = i
            }
        }
        return List(4) { i -> points[ordered[(tlPos + i) % 4]] }
    }

    fun isConvexClockwise(quad: List<Pt>): Boolean {
        if (quad.size != 4) {
            return false
        }
        var sign = 0
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            val c = quad[(i + 2) % 4]
            val cross = cross(a, b, c)
            if (abs(cross) <= EPSILON) {
                return false
            }
            val cur = if (cross > 0) 1 else -1
            if (i == 0) {
                if (cur < 0) {
                    return false
                }
                sign = cur
            } else if (cur != sign) {
                return false
            }
        }
        return true
    }

    fun area(quad: List<Pt>): Double {
        if (quad.size != 4) {
            return 0.0
        }
        var sum = 0.0
        for (i in 0 until 4) {
            val a = quad[i]
            val b = quad[(i + 1) % 4]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) * 0.5
    }

    fun edgeLengths(quad: List<Pt>): DoubleArray {
        require(quad.size == 4) { "quad must contain 4 points" }
        return DoubleArray(4) { i -> quad[i].dist(quad[(i + 1) % 4]) }
    }

    fun toFlat(quad: List<Pt>): List<Float> = quad.flatMap { listOf(it.x.toFloat(), it.y.toFloat()) }

    fun fromFlat(flat: List<Float>): List<Pt> {
        if (flat.size != 8) {
            return fullFrame()
        }
        return List(4) { i -> Pt(flat[i * 2].toDouble(), flat[i * 2 + 1].toDouble()) }
    }

    fun isFullFrame(quad: List<Pt>, eps: Double = 0.025): Boolean {
        val expected = fullFrame()
        return quad.size == 4 && quad.indices.all { i ->
            abs(quad[i].x - expected[i].x) <= eps && abs(quad[i].y - expected[i].y) <= eps
        }
    }

    fun clampToUnit(quad: List<Pt>): List<Pt> = quad.map {
        Pt(it.x.coerceIn(0.0, 1.0), it.y.coerceIn(0.0, 1.0))
    }

    fun isPlausibleNormalized(quad: List<Pt>, minArea: Double = 0.04, maxArea: Double = 0.998): Boolean {
        if (quad.size != 4) {
            return false
        }
        if (quad.any { it.x < -0.08 || it.x > 1.08 || it.y < -0.08 || it.y > 1.08 }) {
            return false
        }
        val canonical = canonicalize(quad)
        if (!isConvexClockwise(canonical)) {
            return false
        }
        val area = area(canonical)
        if (area < minArea || area > maxArea) {
            return false
        }
        val edges = edgeLengths(canonical)
        return edges.min() > 0.04 && edges.max() / edges.min() < 20.0
    }

    fun cropTargetSize(quad: List<Pt>, imgW: Int, imgH: Int, maxDim: Int): ImageSize {
        val w = (imgW - 1).coerceAtLeast(1).toDouble()
        val h = (imgH - 1).coerceAtLeast(1).toDouble()
        val px = quad.map { Pt(it.x * w, it.y * h) }
        val edges = edgeLengths(px)
        var outW = max(edges[0], edges[2])
        var outH = max(edges[3], edges[1])
        val longEdge = max(outW, outH)
        if (longEdge > maxDim) {
            val scale = maxDim / longEdge
            outW *= scale
            outH *= scale
        }
        return ImageSize(
            width = outW.roundToInt().coerceAtLeast(16),
            height = outH.roundToInt().coerceAtLeast(16)
        )
    }

    private fun cross(a: Pt, b: Pt, c: Pt): Double {
        return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
    }
}
