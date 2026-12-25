package com.luminascan.app

import com.luminascan.app.common.EdgeSnapRefiner
import com.luminascan.app.common.GrayImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeSnapRefinerTest {

    private val width = 400
    private val height = 500

    private fun buildGray(pageLeft: Int, pageTop: Int, pageRight: Int, pageBottom: Int): GrayImage {
        val pixels = FloatArray(width * height) { 40f }
        for (y in pageTop..pageBottom) {
            for (x in pageLeft..pageRight) {
                pixels[y * width + x] = 220f
            }
        }
        return GrayImage(width, height, pixels)
    }

    private fun corners(left: Int, top: Int, right: Int, bottom: Int): List<Float> {
        val w = (width - 1).toFloat()
        val h = (height - 1).toFloat()
        return listOf(
            left / w, top / h,
            right / w, top / h,
            right / w, bottom / h,
            left / w, bottom / h
        )
    }

    private fun pxX(corners: List<Float>, index: Int): Float = corners[index * 2] * (width - 1)
    private fun pxY(corners: List<Float>, index: Int): Float = corners[index * 2 + 1] * (height - 1)

    @Test
    fun insetAiQuad_expandsToPaperBoundaryThenTrimsInside() {
        val gray = buildGray(100, 90, 300, 430)
        val inset = corners(106, 96, 294, 424)
        val result = EdgeSnapRefiner.refine(inset, gray)
        assertTrue(result.isRefined)
        assertEquals(4, result.shifts.size)
        // 左、上两边吸附到纸边后再向纸内收约 0.25%
        assertEquals(100f, pxX(result.cornersFlat, 0), 2.0f)
        assertEquals(90f, pxY(result.cornersFlat, 0), 2.0f)
        assertEquals(300f, pxX(result.cornersFlat, 1), 2.0f)
        assertEquals(430f, pxY(result.cornersFlat, 2), 2.0f)
        assertTrue(pxX(result.cornersFlat, 0) > 100f)
        assertTrue(result.shifts.all { it > 5f })
    }

    @Test
    fun looseAiQuad_trimsSurroundingBackgroundToPaperEdge() {
        val gray = buildGray(100, 90, 300, 430)
        val loose = corners(92, 82, 308, 438)
        val result = EdgeSnapRefiner.refine(loose, gray)
        assertTrue(result.isRefined)
        assertEquals(4, result.shifts.size)
        assertTrue(result.shifts.all { it < -7f })
        assertEquals(100f, pxX(result.cornersFlat, 0), 2.0f)
        assertEquals(90f, pxY(result.cornersFlat, 0), 2.0f)
        assertEquals(300f, pxX(result.cornersFlat, 1), 2.0f)
        assertEquals(430f, pxY(result.cornersFlat, 2), 2.0f)
        assertTrue(pxX(result.cornersFlat, 0) > 100f)
        assertTrue(pxX(result.cornersFlat, 1) < 300f)
    }

    @Test
    fun lowContrastBackground_trimsSmallSafetyMarginWithoutExpanding() {
        val flat = GrayImage(width, height, FloatArray(width * height) { 128f })
        val inset = corners(108, 98, 292, 422)
        val result = EdgeSnapRefiner.refine(inset, flat)
        assertTrue(result.isRefined)
        // 无边界时只向纸内收约 0.25% 边长，不会向外带入背景
        val shiftLeft = 108f - pxX(result.cornersFlat, 0)
        assertTrue(shiftLeft in -1.5f..-0.05f)
        val areaBefore = (292 - 108).toFloat() * (422 - 98)
        val areaAfter = (pxX(result.cornersFlat, 1) - pxX(result.cornersFlat, 0)) *
            (pxY(result.cornersFlat, 2) - pxY(result.cornersFlat, 0))
        assertTrue(areaAfter < areaBefore)
        assertTrue(areaAfter / areaBefore > 0.98f)
    }

    @Test
    fun hugeInset_doesNotJumpToFarBackground() {
        val gray = buildGray(60, 50, 340, 450)
        val inset = corners(100, 80, 300, 420)
        val result = EdgeSnapRefiner.refine(inset, gray)
        assertTrue(result.isRefined)
        // 纸边远在向外搜索范围之外时不强跳，只做 0.25% 向内安全收边
        val shiftLeft = 100f - pxX(result.cornersFlat, 0)
        val shiftTop = 80f - pxY(result.cornersFlat, 0)
        assertTrue(shiftLeft in -1.5f..-0.05f)
        assertTrue(shiftTop in -1.5f..-0.05f)
        assertTrue(pxX(result.cornersFlat, 0) > 95f)
        assertTrue(pxY(result.cornersFlat, 0) > 75f)
    }

    @Test
    fun fullFrameCorners_areRejectedUnchanged() {
        val gray = buildGray(0, 0, width - 1, height - 1)
        val frame = corners(0, 0, width - 1, height - 1)
        val result = EdgeSnapRefiner.refine(frame, gray)
        assertFalse(result.isRefined)
        assertEquals(frame, result.cornersFlat)
    }

    @Test
    fun resultRemainsConvexAndWithinUnitSquare() {
        val gray = buildGray(100, 90, 300, 430)
        val result = EdgeSnapRefiner.refine(corners(108, 98, 292, 422), gray)
        assertTrue(result.cornersFlat.all { it in 0f..1f })
        val pts = result.cornersFlat.chunked(2).map { it[0] to it[1] }
        assertTrue(pts[0].first < pts[1].first)
        assertTrue(pts[0].second < pts[3].second)
        assertEquals(pts[1].second, pts[0].second, 1e-3f)
        assertEquals(pts[2].first, pts[1].first, 1e-3f)
        assertEquals(pts[3].second, pts[2].second, 1e-3f)
    }
}
