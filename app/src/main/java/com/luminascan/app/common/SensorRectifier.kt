package com.luminascan.app.common

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 拍摄时的姿态参数。
 *
 * @author AI-Generated
 */
data class ScanPose(
    val tiltDeg: Float,
    val rollDeg: Float,
    val upX: Float,
    val upY: Float
)

/**
 * 传感器辅助校正方案。
 *
 * @param targetAspect 校正后的输出宽高比，空表示保持原比例
 * @param rotationTurnsCcw 成片逆时针旋转 90° 的次数
 * @param tiltDeg 拍摄倾角
 * @param focalPx 估算得到的焦距像素值
 * @param isAspectCorrected 是否应用长宽比校正
 * @author AI-Generated
 */
data class RectifyPlan(
    val targetAspect: Double? = null,
    val rotationTurnsCcw: Int = 0,
    val tiltDeg: Double = 0.0,
    val focalPx: Double = 0.0,
    val isAspectCorrected: Boolean = false
) {

    val isApplied: Boolean
        get() = isAspectCorrected || rotationTurnsCcw != 0
}

/**
 * 基于重力方向与单应矩阵分解的透视比例校正和自动摆正。
 *
 * @author AI-Generated
 */
object SensorRectifier {

    private const val MIN_ASPECT_TILT_DEG = 2.0
    private const val MAX_ASPECT_TILT_DEG = 65.0
    private const val MIN_ROTATE_TILT_DEG = 8.0
    private const val MAX_ROTATE_TILT_DEG = 160.0
    private const val AXIS_ALIGN_MIN = 0.80
    private const val MIN_FOCAL_RATIO = 0.25
    private const val MAX_FOCAL_RATIO = 2.5
    private const val MIN_ASPECT = 0.25
    private const val MAX_ASPECT = 4.0
    private const val MAX_ASPECT_CHANGE = 1.6

    private data class AspectInfo(val aspect: Double, val focalPx: Double)

    fun plan(
        cornersFlat: List<Float>,
        imageWidth: Int,
        imageHeight: Int,
        pose: ScanPose?,
        focalPxHint: Float
    ): RectifyPlan {
        if (pose == null || !isValidPose(pose) || cornersFlat.size != 8) {
            return RectifyPlan()
        }
        if (imageWidth < 2 || imageHeight < 2) {
            return RectifyPlan()
        }
        val quad = QuadGeometry.fromFlat(cornersFlat)
        if (QuadGeometry.isFullFrame(quad, 0.004)) {
            return RectifyPlan()
        }
        val px = toPixelQuad(quad, imageWidth, imageHeight)
        val tilt = pose.tiltDeg.toDouble().coerceIn(0.0, 180.0)
        val aspectInfo = computeAspect(px, imageWidth, imageHeight, pose, tilt, focalPxHint.toDouble())
        val turns = computeRotation(px, pose, tilt)
        return RectifyPlan(
            targetAspect = aspectInfo?.aspect,
            rotationTurnsCcw = turns,
            tiltDeg = tilt,
            focalPx = aspectInfo?.focalPx ?: focalPxHint.toDouble(),
            isAspectCorrected = aspectInfo != null
        )
    }

    fun targetSize(
        cornersFlat: List<Float>,
        imageWidth: Int,
        imageHeight: Int,
        maxDim: Int,
        plan: RectifyPlan
    ): ImageSize {
        val quad = QuadGeometry.fromFlat(cornersFlat)
        val px = toPixelQuad(quad, imageWidth, imageHeight)
        val edges = QuadGeometry.edgeLengths(px)
        val baseW = max(edges[0], edges[2])
        val baseH = max(edges[1], edges[3])
        var outW = baseW
        var outH = baseH
        val aspect = plan.targetAspect
        if (aspect != null && aspect > 0.0 && baseW > 0.0 && baseH > 0.0) {
            if (baseW / baseH >= aspect) {
                outW = baseH * aspect
                outH = baseH
            } else {
                outW = baseW
                outH = baseW / aspect
            }
        }
        if (plan.rotationTurnsCcw % 2 != 0) {
            val swap = outW
            outW = outH
            outH = swap
        }
        val longEdge = max(outW, outH)
        if (longEdge > maxDim && longEdge > 0.0) {
            val scale = maxDim / longEdge
            outW *= scale
            outH *= scale
        }
        return ImageSize(
            width = outW.roundToInt().coerceAtLeast(16),
            height = outH.roundToInt().coerceAtLeast(16)
        )
    }

    private fun isValidPose(pose: ScanPose): Boolean {
        return pose.tiltDeg in 0f..180f && pose.upX.isFinite() && pose.upY.isFinite()
    }

    private fun toPixelQuad(quad: List<Pt>, imageWidth: Int, imageHeight: Int): List<Pt> {
        val w = (imageWidth - 1).toDouble()
        val h = (imageHeight - 1).toDouble()
        return quad.map { Pt(it.x * w, it.y * h) }
    }

    private fun computeAspect(
        px: List<Pt>,
        imageWidth: Int,
        imageHeight: Int,
        pose: ScanPose,
        tiltDeg: Double,
        focalHint: Double
    ): AspectInfo? {
        if (tiltDeg < MIN_ASPECT_TILT_DEG || tiltDeg > MAX_ASPECT_TILT_DEG) {
            return null
        }
        val h = solveHomography(px) ?: return null
        if (!hasConsistentDepth(h)) {
            return null
        }
        val maxDim = max(imageWidth, imageHeight).toDouble()
        val cx = imageWidth / 2.0
        val cy = imageHeight / 2.0
        val upLen = hypot(pose.upX.toDouble(), pose.upY.toDouble())
        if (upLen < 1e-3) {
            return null
        }
        val tiltRad = Math.toRadians(tiltDeg)
        val sinTilt = sin(tiltRad)
        val nx = pose.upX / upLen * sinTilt
        val ny = pose.upY / upLen * sinTilt
        val nz = -cos(tiltRad)
        val h1 = doubleArrayOf(h[0], h[3], h[6])
        val h2 = doubleArrayOf(h[1], h[4], h[7])
        var estimate: Double? = null
        var bestWeight = 0.0
        for (hv in arrayOf(h1, h2)) {
            val denom = nz * hv[2]
            if (abs(denom) < maxDim * 1e-7) {
                continue
            }
            val numer = nx * (hv[0] - cx * hv[2]) + ny * (hv[1] - cy * hv[2])
            val focal = -numer / denom
            val weight = abs(hv[2])
            if (focal.isFinite() && focal in (maxDim * MIN_FOCAL_RATIO)..(maxDim * MAX_FOCAL_RATIO) &&
                weight > bestWeight
            ) {
                estimate = focal
                bestWeight = weight
            }
        }
        val hintValid = focalHint.isFinite() && focalHint in (maxDim * MIN_FOCAL_RATIO)..(maxDim * MAX_FOCAL_RATIO)
        val focal = when {
            estimate != null && hintValid -> {
                if (estimate in (focalHint * 0.7)..(focalHint * 1.4)) {
                    estimate * 0.5 + focalHint * 0.5
                } else {
                    focalHint
                }
            }
            estimate != null -> estimate
            hintValid -> focalHint
            else -> return null
        }
        val v1x = (h[0] - cx * h[6]) / focal
        val v1y = (h[3] - cy * h[6]) / focal
        val v1z = h[6]
        val v2x = (h[1] - cx * h[7]) / focal
        val v2y = (h[4] - cy * h[7]) / focal
        val v2z = h[7]
        val norm1 = sqrt(v1x * v1x + v1y * v1y + v1z * v1z)
        val norm2 = sqrt(v2x * v2x + v2y * v2y + v2z * v2z)
        if (norm1 < 1e-12 || norm2 < 1e-12) {
            return null
        }
        val aspect = norm1 / norm2
        if (!aspect.isFinite() || aspect < MIN_ASPECT || aspect > MAX_ASPECT) {
            return null
        }
        val edges = QuadGeometry.edgeLengths(px)
        val naiveW = max(edges[0], edges[2])
        val naiveH = max(edges[1], edges[3])
        if (naiveW <= 0.0 || naiveH <= 0.0) {
            return null
        }
        val naiveAspect = naiveW / naiveH
        val clamped = aspect.coerceIn(naiveAspect / MAX_ASPECT_CHANGE, naiveAspect * MAX_ASPECT_CHANGE)
        if (abs(clamped / naiveAspect - 1.0) < 0.006) {
            return null
        }
        return AspectInfo(clamped, focal)
    }

    private fun computeRotation(px: List<Pt>, pose: ScanPose, tiltDeg: Double): Int {
        if (tiltDeg < MIN_ROTATE_TILT_DEG || tiltDeg > MAX_ROTATE_TILT_DEG) {
            return 0
        }
        val upLen = hypot(pose.upX.toDouble(), pose.upY.toDouble())
        if (upLen < 0.5) {
            return 0
        }
        val ux = pose.upX / upLen
        val uy = pose.upY / upLen
        val midTopX = (px[0].x + px[1].x) * 0.5
        val midTopY = (px[0].y + px[1].y) * 0.5
        val midBottomX = (px[3].x + px[2].x) * 0.5
        val midBottomY = (px[3].y + px[2].y) * 0.5
        val midLeftX = (px[0].x + px[3].x) * 0.5
        val midLeftY = (px[0].y + px[3].y) * 0.5
        val midRightX = (px[1].x + px[2].x) * 0.5
        val midRightY = (px[1].y + px[2].y) * 0.5
        val upDirX = midTopX - midBottomX
        val upDirY = midTopY - midBottomY
        val rightDirX = midRightX - midLeftX
        val rightDirY = midRightY - midLeftY
        val upDirLen = hypot(upDirX, upDirY)
        val rightDirLen = hypot(rightDirX, rightDirY)
        if (upDirLen < 1e-6 || rightDirLen < 1e-6) {
            return 0
        }
        val dotUp = ux * (upDirX / upDirLen) + uy * (upDirY / upDirLen)
        val dotRight = ux * (rightDirX / rightDirLen) + uy * (rightDirY / rightDirLen)
        if (abs(dotUp) >= abs(dotRight)) {
            if (abs(dotUp) < AXIS_ALIGN_MIN) {
                return 0
            }
            return if (dotUp > 0.0) 0 else 2
        }
        if (abs(dotRight) < AXIS_ALIGN_MIN) {
            return 0
        }
        return if (dotRight > 0.0) 1 else 3
    }

    private fun hasConsistentDepth(h: DoubleArray): Boolean {
        val w0 = 1.0
        val w1 = h[6] + 1.0
        val w2 = h[6] + h[7] + 1.0
        val w3 = h[7] + 1.0
        val allPositive = w0 > 1e-9 && w1 > 1e-9 && w2 > 1e-9 && w3 > 1e-9
        val allNegative = w0 < -1e-9 && w1 < -1e-9 && w2 < -1e-9 && w3 < -1e-9
        return allPositive || allNegative
    }

    private fun solveHomography(px: List<Pt>): DoubleArray? {
        val u = doubleArrayOf(0.0, 1.0, 1.0, 0.0)
        val v = doubleArrayOf(0.0, 0.0, 1.0, 1.0)
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val x = px[i].x
            val y = px[i].y
            val r0 = i * 2
            val r1 = r0 + 1
            a[r0][0] = u[i]
            a[r0][1] = v[i]
            a[r0][2] = 1.0
            a[r0][6] = -x * u[i]
            a[r0][7] = -x * v[i]
            a[r0][8] = x
            a[r1][3] = u[i]
            a[r1][4] = v[i]
            a[r1][5] = 1.0
            a[r1][6] = -y * u[i]
            a[r1][7] = -y * v[i]
            a[r1][8] = y
        }
        for (col in 0 until 8) {
            var pivot = col
            var best = abs(a[col][col])
            for (row in col + 1 until 8) {
                val value = abs(a[row][col])
                if (value > best) {
                    best = value
                    pivot = row
                }
            }
            if (best < 1e-12) {
                return null
            }
            if (pivot != col) {
                val tmp = a[col]
                a[col] = a[pivot]
                a[pivot] = tmp
            }
            for (row in col + 1 until 8) {
                val factor = a[row][col] / a[col][col]
                if (factor == 0.0) {
                    continue
                }
                for (c in col..8) {
                    a[row][c] -= factor * a[col][c]
                }
            }
        }
        val h = DoubleArray(8)
        for (row in 7 downTo 0) {
            var sum = a[row][8]
            for (c in row + 1 until 8) {
                sum -= a[row][c] * h[c]
            }
            h[row] = sum / a[row][row]
        }
        return doubleArrayOf(h[0], h[1], h[2], h[3], h[4], h[5], h[6], h[7], 1.0)
    }
}
