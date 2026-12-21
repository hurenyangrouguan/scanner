/*
 * 本文件基于 MakeACopy 项目的 DocQuadPostprocessor.java（Apache-2.0）改写为 Kotlin。
 * Original work Copyright 2026 Christian Kierdorf; modifications Copyright 2026 Lumina Scan contributors.
 * Licensed under the Apache License, Version 2.0: http://www.apache.org/licenses/LICENSE-2.0
 */
package com.luminascan.app.ml

import com.luminascan.app.common.Pt
import com.luminascan.app.common.QuadGeometry
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * DocQuadNet-256 输出后处理：角点热图细化、页面掩码四边形拟合与双分支择优。
 *
 * @author AI-Generated
 */
object DocQuadPostprocessor {

    const val MODEL_SIZE = 256
    const val GRID_SIZE = 64
    const val GRID_CELLS = GRID_SIZE * GRID_SIZE
    const val RESULT_SOURCE_CORNERS = "corners"
    const val RESULT_SOURCE_MASK = "mask"
    const val RESULT_SOURCE_FALLBACK = "fallback"

    private const val GRID_SCALE = 4.0
    private const val FRAME_SIZE = 256.0
    private const val OOB_TOL = 2.0
    private const val OOB_HARD = 16.0
    private const val HARD_PENALTY = 1e5
    private const val AGREEMENT_MAX_DIST = 32.0
    private const val MASK_SCORE_MARGIN = 50.0
    private const val LOW_CONFIDENCE = 0.40
    private const val VERY_LOW_CONFIDENCE = 0.22
    private const val MIN_MASK_CELLS = 10

    /**
     * 后处理结果。
     *
     * @param quad256 256×256 模型输入空间中的四角坐标，失败时为 null
     * @param minPeakProb 四个角点热图峰值概率的最小值
     * @param source 采用的候选来源：corners / mask / fallback
     * @param maskCells 掩码中概率大于 0.5 的格子数
     */
    data class Result(
        val quad256: List<Pt>?,
        val minPeakProb: Double,
        val source: String,
        val maskCells: Int
    )

    fun postprocess(cornerHeatmaps: Array<FloatArray>, maskLogits: FloatArray): Result {
        require(cornerHeatmaps.size == 4 && cornerHeatmaps.all { it.size == GRID_CELLS }) {
            "cornerHeatmaps must be 4 x 4096"
        }
        require(maskLogits.size == GRID_CELLS) { "maskLogits must be 4096" }

        val corners = refineCorners(cornerHeatmaps)
        val minPeak = minPeakProb(cornerHeatmaps)
        val maskQuad = quadFromMask(maskLogits)
        val maskCells = countMaskCells(maskLogits)

        val pAGeom = geometryPenalty(corners)
        val pA = pAGeom + maskDisagreementPenalty(corners, maskLogits)
        var chosen = corners
        var source = RESULT_SOURCE_CORNERS

        if (maskQuad != null) {
            val pB = geometryPenalty(maskQuad)
            when {
                pAGeom >= HARD_PENALTY && pB < HARD_PENALTY -> {
                    chosen = maskQuad
                    source = RESULT_SOURCE_MASK
                }
                pB >= HARD_PENALTY -> Unit
                maxCornerDistance(corners, maskQuad) > AGREEMENT_MAX_DIST -> Unit
                pB < pAGeom - MASK_SCORE_MARGIN -> {
                    chosen = maskQuad
                    source = RESULT_SOURCE_MASK
                }
            }
        }

        if (minPeak < LOW_CONFIDENCE) {
            if (maskQuad != null && geometryPenalty(maskQuad) < 5000.0) {
                chosen = maskQuad
                source = RESULT_SOURCE_MASK
            } else if (minPeak < VERY_LOW_CONFIDENCE && source == RESULT_SOURCE_CORNERS && pA > 5000.0) {
                return Result(null, minPeak, RESULT_SOURCE_FALLBACK, maskCells)
            }
        }

        if (geometryPenalty(chosen) >= HARD_PENALTY) {
            if (maskQuad != null && geometryPenalty(maskQuad) < HARD_PENALTY) {
                chosen = maskQuad
                source = RESULT_SOURCE_MASK
            } else {
                return Result(null, minPeak, RESULT_SOURCE_FALLBACK, maskCells)
            }
        }
        return Result(chosen, minPeak, source, maskCells)
    }

    fun sigmoid(value: Double): Double {
        return if (value >= 0) {
            1.0 / (1.0 + exp(-value))
        } else {
            val e = exp(value)
            e / (1.0 + e)
        }
    }

    fun minPeakProb(heatmaps: Array<FloatArray>): Double {
        var result = 1.0
        for (channel in 0 until 4) {
            var best = -Float.MAX_VALUE
            for (value in heatmaps[channel]) {
                if (value > best) {
                    best = value
                }
            }
            result = min(result, sigmoid(best.toDouble()))
        }
        return result
    }

    fun refineCorners(heatmaps: Array<FloatArray>): List<Pt> {
        return List(4) { channel -> refineOne(heatmaps[channel]) }
    }

    private fun refineOne(hm: FloatArray): Pt {
        var best = -Float.MAX_VALUE
        var bestX = 0
        var bestY = 0
        for (y in 0 until GRID_SIZE) {
            val row = y * GRID_SIZE
            for (x in 0 until GRID_SIZE) {
                val value = hm[row + x]
                if (value > best) {
                    best = value
                    bestX = x
                    bestY = y
                }
            }
        }
        var dx = 0.0
        var isDxValid = false
        if (bestX > 0 && bestX < GRID_SIZE - 1) {
            val left = hm[bestY * GRID_SIZE + bestX - 1].toDouble()
            val center = hm[bestY * GRID_SIZE + bestX].toDouble()
            val right = hm[bestY * GRID_SIZE + bestX + 1].toDouble()
            val denom = left - 2.0 * center + right
            if (denom < -1e-12) {
                dx = (0.5 * (left - right) / denom).coerceIn(-0.5, 0.5)
                isDxValid = true
            }
        }
        var dy = 0.0
        var isDyValid = false
        if (bestY > 0 && bestY < GRID_SIZE - 1) {
            val top = hm[(bestY - 1) * GRID_SIZE + bestX].toDouble()
            val center = hm[bestY * GRID_SIZE + bestX].toDouble()
            val bottom = hm[(bestY + 1) * GRID_SIZE + bestX].toDouble()
            val denom = top - 2.0 * center + bottom
            if (denom < -1e-12) {
                dy = (0.5 * (top - bottom) / denom).coerceIn(-0.5, 0.5)
                isDyValid = true
            }
        }
        val x64: Double
        val y64: Double
        if (isDxValid || isDyValid) {
            x64 = bestX + 0.5 + dx
            y64 = bestY + 0.5 + dy
        } else {
            val x0 = max(0, bestX - 2)
            val x1 = min(GRID_SIZE - 1, bestX + 2)
            val y0 = max(0, bestY - 2)
            val y1 = min(GRID_SIZE - 1, bestY + 2)
            var maxLogit = Double.NEGATIVE_INFINITY
            for (y in y0..y1) {
                for (x in x0..x1) {
                    val v = hm[y * GRID_SIZE + x].toDouble()
                    if (v > maxLogit) {
                        maxLogit = v
                    }
                }
            }
            var sumWeight = 0.0
            var sumX = 0.0
            var sumY = 0.0
            for (y in y0..y1) {
                for (x in x0..x1) {
                    val weight = exp(hm[y * GRID_SIZE + x].toDouble() - maxLogit)
                    sumWeight += weight
                    sumX += weight * (x + 0.5)
                    sumY += weight * (y + 0.5)
                }
            }
            if (sumWeight == 0.0 || !sumWeight.isFinite()) {
                x64 = bestX + 0.5
                y64 = bestY + 0.5
            } else {
                x64 = sumX / sumWeight
                y64 = sumY / sumWeight
            }
        }
        return Pt(x64 * GRID_SCALE, y64 * GRID_SCALE)
    }

    fun countMaskCells(maskLogits: FloatArray): Int {
        var count = 0
        for (value in maskLogits) {
            if (sigmoid(value.toDouble()) > 0.5) {
                count++
            }
        }
        return count
    }

    /**
     * 从页面掩码的 PCA 主轴与投影极值重建四边形。
     */
    fun quadFromMask(maskLogits: FloatArray): List<Pt>? {
        var count = 0
        var sumX = 0.0
        var sumY = 0.0
        for (y in 0 until GRID_SIZE) {
            for (x in 0 until GRID_SIZE) {
                if (sigmoid(maskLogits[y * GRID_SIZE + x].toDouble()) > 0.5) {
                    count++
                    sumX += x + 0.5
                    sumY += y + 0.5
                }
            }
        }
        if (count < MIN_MASK_CELLS) {
            return null
        }
        val cx = sumX / count
        val cy = sumY / count
        var sxx = 0.0
        var sxy = 0.0
        var syy = 0.0
        for (y in 0 until GRID_SIZE) {
            for (x in 0 until GRID_SIZE) {
                if (sigmoid(maskLogits[y * GRID_SIZE + x].toDouble()) > 0.5) {
                    val dx = (x + 0.5) - cx
                    val dy = (y + 0.5) - cy
                    sxx += dx * dx
                    sxy += dx * dy
                    syy += dy * dy
                }
            }
        }
        sxx /= count
        sxy /= count
        syy /= count
        val trace = sxx + syy
        if (!trace.isFinite() || trace < 1e-12) {
            return null
        }
        val det = sxx * syy - sxy * sxy
        val disc = kotlin.math.sqrt(max(0.0, trace * trace / 4.0 - det))
        val lambda1 = trace / 2.0 + disc
        var v1x: Double
        var v1y: Double
        if (abs(sxy) > 1e-12) {
            v1x = lambda1 - syy
            v1y = sxy
        } else if (sxx >= syy) {
            v1x = 1.0
            v1y = 0.0
        } else {
            v1x = 0.0
            v1y = 1.0
        }
        val norm = hypot(v1x, v1y)
        if (norm == 0.0 || !norm.isFinite()) {
            return null
        }
        v1x /= norm
        v1y /= norm
        val v2x = -v1y
        val v2y = v1x
        var uMin = Double.POSITIVE_INFINITY
        var uMax = Double.NEGATIVE_INFINITY
        var vMin = Double.POSITIVE_INFINITY
        var vMax = Double.NEGATIVE_INFINITY
        for (y in 0 until GRID_SIZE) {
            for (x in 0 until GRID_SIZE) {
                if (sigmoid(maskLogits[y * GRID_SIZE + x].toDouble()) > 0.5) {
                    val px = (x + 0.5) - cx
                    val py = (y + 0.5) - cy
                    val u = px * v1x + py * v1y
                    val v = px * v2x + py * v2y
                    if (u < uMin) uMin = u
                    if (u > uMax) uMax = u
                    if (v < vMin) vMin = v
                    if (v > vMax) vMax = v
                }
            }
        }
        if (!uMin.isFinite() || !uMax.isFinite() || !vMin.isFinite() || !vMax.isFinite()) {
            return null
        }
        if (uMax - uMin < 1e-12 || vMax - vMin < 1e-12) {
            return null
        }
        val quad64 = listOf(
            Pt(cx + uMax * v1x + vMax * v2x, cy + uMax * v1y + vMax * v2y),
            Pt(cx + uMin * v1x + vMax * v2x, cy + uMin * v1y + vMax * v2y),
            Pt(cx + uMin * v1x + vMin * v2x, cy + uMin * v1y + vMin * v2y),
            Pt(cx + uMax * v1x + vMin * v2x, cy + uMax * v1y + vMin * v2y)
        )
        val ordered = QuadGeometry.canonicalize(quad64)
        return ordered.map { Pt(it.x * GRID_SCALE, it.y * GRID_SCALE) }
    }

    fun geometryPenalty(quad: List<Pt>?): Double {
        if (quad == null || quad.size != 4) {
            return 1e6
        }
        if (quad.any { !it.x.isFinite() || !it.y.isFinite() }) {
            return 1e6
        }
        var penalty = 0.0
        var oobSum = 0.0
        var oobMax = 0.0
        for (p in quad) {
            val ox = oob1d(p.x, FRAME_SIZE, OOB_TOL)
            val oy = oob1d(p.y, FRAME_SIZE, OOB_TOL)
            oobSum += ox + oy
            oobMax = max(oobMax, max(ox, oy))
        }
        if (oobSum > 0.0) {
            penalty += oobSum * 10.0
        }
        if (oobMax > OOB_HARD) {
            penalty += HARD_PENALTY + (oobMax - OOB_HARD) * 1000.0
        }
        if (selfIntersects(quad)) {
            penalty += 1e6
        }
        if (!QuadGeometry.isConvexClockwise(quad)) {
            penalty += 1e6
        }
        if (QuadGeometry.area(quad) <= 1.0) {
            penalty += 1e6
        }
        val edges = QuadGeometry.edgeLengths(quad)
        val edgeMin = edges.min()
        val edgeMax = edges.max()
        if (edgeMin < 8.0) {
            penalty += (8.0 - edgeMin) * 1000.0
        }
        val ratio = edgeMax / max(edgeMin, 1e-9)
        if (ratio > 25.0) {
            penalty += (ratio - 25.0) * 100.0
        }
        return penalty
    }

    private fun oob1d(value: Double, minValue: Double, tol: Double): Double {
        val low = -tol
        val high = FRAME_SIZE + tol
        return when {
            value < low -> low - value
            value > high -> value - high
            else -> 0.0
        }
    }

    private fun maxCornerDistance(a: List<Pt>, b: List<Pt>): Double {
        var best = 0.0
        for (i in 0 until 4) {
            best = max(best, a[i].dist(b[i]))
        }
        return best
    }

    private fun maskDisagreementPenalty(corners256: List<Pt>, maskLogits: FloatArray): Double {
        val quad64 = corners256.map { Pt(it.x / GRID_SCALE, it.y / GRID_SCALE) }
        var disagree = 0
        for (gy in 0 until GRID_SIZE step 8) {
            for (gx in 0 until GRID_SIZE step 8) {
                val px = gx + 0.5
                val py = gy + 0.5
                val isInQuad = pointInPolyInclusive(quad64, px, py)
                val isInMask = sigmoid(maskLogits[gy * GRID_SIZE + gx].toDouble()) > 0.5
                if (isInQuad != isInMask) {
                    disagree++
                }
            }
        }
        return disagree * 10.0
    }

    private fun pointInPolyInclusive(poly: List<Pt>, px: Double, py: Double): Boolean {
        for (i in 0 until 4) {
            val a = poly[i]
            val b = poly[(i + 1) % 4]
            if (onSegment(a, b, px, py)) {
                return true
            }
        }
        var isInside = false
        var j = 3
        for (i in 0 until 4) {
            val xi = poly[i].x
            val yi = poly[i].y
            val xj = poly[j].x
            val yj = poly[j].y
            val isIntersect = (yi > py) != (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi) + xi
            if (isIntersect) {
                isInside = !isInside
            }
            j = i
        }
        return isInside
    }

    private fun onSegment(a: Pt, b: Pt, px: Double, py: Double): Boolean {
        val orient = orient(a, b, Pt(px, py))
        if (abs(orient) > 1e-9) {
            return false
        }
        return px >= min(a.x, b.x) - 1e-9 && px <= max(a.x, b.x) + 1e-9 &&
            py >= min(a.y, b.y) - 1e-9 && py <= max(a.y, b.y) + 1e-9
    }

    private fun orient(a: Pt, b: Pt, c: Pt): Double {
        return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
    }

    private fun selfIntersects(quad: List<Pt>): Boolean {
        return segmentsIntersect(quad[0], quad[1], quad[2], quad[3]) ||
            segmentsIntersect(quad[1], quad[2], quad[3], quad[0])
    }

    private fun segmentsIntersect(a: Pt, b: Pt, c: Pt, d: Pt): Boolean {
        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)
        if (((o1 > 1e-9 && o2 < -1e-9) || (o1 < -1e-9 && o2 > 1e-9)) &&
            ((o3 > 1e-9 && o4 < -1e-9) || (o3 < -1e-9 && o4 > 1e-9))
        ) {
            return true
        }
        return (abs(o1) <= 1e-9 && onSegment(a, b, c.x, c.y)) ||
            (abs(o2) <= 1e-9 && onSegment(a, b, d.x, d.y)) ||
            (abs(o3) <= 1e-9 && onSegment(c, d, a.x, a.y)) ||
            (abs(o4) <= 1e-9 && onSegment(c, d, b.x, b.y))
    }

    /**
     * 将 256 空间坐标映射回归一化的原图坐标。
     */
    fun mapToNormalized(
        quad256: List<Pt>,
        srcWidth: Int,
        srcHeight: Int,
        scale: Double,
        offsetX: Double,
        offsetY: Double
    ): List<Pt> {
        val mapped = quad256.map { p ->
            val sx = (p.x - offsetX) / scale
            val sy = (p.y - offsetY) / scale
            Pt(sx / srcWidth, sy / srcHeight)
        }
        return QuadGeometry.clampToUnit(QuadGeometry.canonicalize(mapped))
    }

    /**
     * 计算从原图尺寸到 256×256 letterbox 输入的缩放与偏移。
     */
    fun letterbox(srcWidth: Int, srcHeight: Int, dstSize: Int = MODEL_SIZE): DoubleArray {
        val scale = min(dstSize.toDouble() / srcWidth, dstSize.toDouble() / srcHeight)
        val offsetX = (dstSize - srcWidth * scale) / 2.0
        val offsetY = (dstSize - srcHeight * scale) / 2.0
        return doubleArrayOf(scale, offsetX, offsetY)
    }
}
