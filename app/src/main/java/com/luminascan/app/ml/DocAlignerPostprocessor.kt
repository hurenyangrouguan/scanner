package com.luminascan.app.ml

import com.luminascan.app.common.Pt
import com.luminascan.app.common.QuadGeometry

/**
 * DocAligner 四角热图解码：阈值连通域 + 概率平方加权质心。
 *
 * @author AI-Generated
 */
object DocAlignerPostprocessor {

    const val GRID_SIZE = 128
    const val GRID_CELLS = GRID_SIZE * GRID_SIZE
    const val CHANNELS = 4
    const val HEATMAP_SIZE = CHANNELS * GRID_CELLS
    const val THRESHOLD = 0.30f
    private const val MIN_AREA = 0.02
    private const val MAX_AREA = 0.995

    /**
     * 解码后的候选四边形。
     *
     * @param quad 归一化四角坐标，顺序为左上、右上、右下、左下
     * @param flat 8 个归一化浮点数
     * @param confidence 四个通道峰值的最小值
     */
    data class Candidate(
        val quad: List<Pt>,
        val flat: List<Float>,
        val confidence: Float
    )

    fun decode(heatmaps: FloatArray): Candidate? {
        require(heatmaps.size == HEATMAP_SIZE) { "heatmaps must contain $HEATMAP_SIZE floats" }
        val points = ArrayList<Pt>(CHANNELS)
        var minPeak = 1f
        for (channel in 0 until CHANNELS) {
            val offset = channel * GRID_CELLS
            val decoded = decodeChannel(heatmaps, offset) ?: return null
            points.add(decoded.first)
            if (decoded.second < minPeak) {
                minPeak = decoded.second
            }
        }
        val ordered = QuadGeometry.canonicalize(points)
        if (!QuadGeometry.isPlausibleNormalized(ordered, MIN_AREA, MAX_AREA)) {
            return null
        }
        return Candidate(ordered, QuadGeometry.toFlat(ordered), minPeak)
    }

    private fun decodeChannel(data: FloatArray, offset: Int): Pair<Pt, Float>? {
        var peakIndex = 0
        var peakValue = -Float.MAX_VALUE
        for (i in 0 until GRID_CELLS) {
            val value = data[offset + i]
            if (value > peakValue) {
                peakValue = value
                peakIndex = i
            }
        }
        if (peakValue < THRESHOLD) {
            return null
        }
        val visited = BooleanArray(GRID_CELLS)
        val queue = IntArray(GRID_CELLS)
        var head = 0
        var tail = 0
        queue[tail++] = peakIndex
        visited[peakIndex] = true
        var sumWeight = 0.0
        var sumX = 0.0
        var sumY = 0.0
        while (head < tail) {
            val index = queue[head++]
            val x = index % GRID_SIZE
            val y = index / GRID_SIZE
            val probability = data[offset + index]
            val weight = probability.toDouble() * probability.toDouble()
            sumWeight += weight
            sumX += weight * (x + 0.5)
            sumY += weight * (y + 0.5)
            val minY = (y - 1).coerceAtLeast(0)
            val maxY = (y + 1).coerceAtMost(GRID_SIZE - 1)
            val minX = (x - 1).coerceAtLeast(0)
            val maxX = (x + 1).coerceAtMost(GRID_SIZE - 1)
            for (ny in minY..maxY) {
                for (nx in minX..maxX) {
                    val next = ny * GRID_SIZE + nx
                    if (!visited[next] && data[offset + next] >= THRESHOLD) {
                        visited[next] = true
                        queue[tail++] = next
                    }
                }
            }
        }
        if (sumWeight <= 0.0) {
            return null
        }
        val cx = (sumX / sumWeight) / GRID_SIZE
        val cy = (sumY / sumWeight) / GRID_SIZE
        return Pt(cx, cy) to peakValue
    }
}
