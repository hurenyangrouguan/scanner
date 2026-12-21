package com.luminascan.app

import com.luminascan.app.common.Pt
import com.luminascan.app.common.QuadGeometry
import com.luminascan.app.ml.DocQuadPostprocessor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp

/**
 * DocQuadNet 后处理单元测试，含真实模型输出的黄金样例。
 *
 * @author AI-Generated
 */
class DocQuadPostprocessorTest {

    @Test
    fun goldenSample_recoversDocumentQuad() {
        val root = loadGolden()
        val heatmaps = Array(4) { channel ->
            val array = root.getJSONArray("heatmaps").getJSONArray(channel)
            FloatArray(array.length()) { index -> array.getDouble(index).toFloat() }
        }
        val maskArray = root.getJSONArray("mask")
        val mask = FloatArray(maskArray.length()) { index -> maskArray.getDouble(index).toFloat() }
        val width = root.getInt("sourceWidth")
        val height = root.getInt("sourceHeight")

        val result = DocQuadPostprocessor.postprocess(heatmaps, mask)
        val quad256 = result.quad256
        assertNotNull(quad256)
        assertTrue("最低角点置信度应较高", result.minPeakProb > 0.80)
        assertTrue(result.maskCells > 500)

        val lb = DocQuadPostprocessor.letterbox(width, height)
        val normalized = DocQuadPostprocessor.mapToNormalized(
            quad256 = quad256!!,
            srcWidth = width,
            srcHeight = height,
            scale = lb[0],
            offsetX = lb[1],
            offsetY = lb[2]
        )
        val expected = root.getJSONArray("expectedNorm")
        for (i in 0 until 4) {
            val ex = expected.getJSONArray(i).getDouble(0)
            val ey = expected.getJSONArray(i).getDouble(1)
            val dist = normalized[i].dist(Pt(ex, ey))
            assertTrue("角点 $i 偏差过大: $dist", dist < 0.035)
        }
        assertTrue(QuadGeometry.isConvexClockwise(normalized))
    }

    @Test
    fun blankInputs_returnNoQuad() {
        val heatmaps = Array(4) { FloatArray(DocQuadPostprocessor.GRID_CELLS) { -20f } }
        val mask = FloatArray(DocQuadPostprocessor.GRID_CELLS) { -20f }
        val result = DocQuadPostprocessor.postprocess(heatmaps, mask)
        assertNull(result.quad256)
        assertEquals(0, result.maskCells)
        assertTrue(result.minPeakProb < 0.01)
    }

    @Test
    fun maskOnlyInput_fallsBackToMaskRectangle() {
        val heatmaps = Array(4) { FloatArray(DocQuadPostprocessor.GRID_CELLS) { -12f } }
        val mask = FloatArray(DocQuadPostprocessor.GRID_CELLS) { -12f }
        for (y in 8..55) {
            for (x in 16..47) {
                mask[y * 64 + x] = 8f
            }
        }
        val quad = DocQuadPostprocessor.quadFromMask(mask)
        assertNotNull(quad)
        val corners = quad!!
        val expected = listOf(
            Pt(16.5 * 4, 8.5 * 4),
            Pt(47.5 * 4, 8.5 * 4),
            Pt(47.5 * 4, 55.5 * 4),
            Pt(16.5 * 4, 55.5 * 4)
        )
        for (i in 0 until 4) {
            assertTrue("掩码角点 $i 偏差过大: ${corners[i]}", corners[i].dist(expected[i]) < 6.0)
        }
        assertTrue(QuadGeometry.isConvexClockwise(corners))
    }

    @Test
    fun refineCorners_fitsParabolicSubpixelPeak() {
        val heatmaps = Array(4) { channel ->
            FloatArray(DocQuadPostprocessor.GRID_CELLS) { -10f }.also { hm ->
                val cx = 10 + channel
                val cy = 20 + channel
                hm[cy * 64 + cx] = 5f
                hm[cy * 64 + cx - 1] = 4f
                hm[cy * 64 + cx + 1] = 3f
                hm[(cy - 1) * 64 + cx] = 4f
                hm[(cy + 1) * 64 + cx] = 3f
            }
        }
        val corners = DocQuadPostprocessor.refineCorners(heatmaps)
        for (channel in 0 until 4) {
            val expectedX = (10 + channel + 0.5 - 1.0 / 6.0) * 4.0
            val expectedY = (20 + channel + 0.5 - 1.0 / 6.0) * 4.0
            assertEquals(expectedX, corners[channel].x, 1e-3)
            assertEquals(expectedY, corners[channel].y, 1e-3)
        }
    }

    @Test
    fun gaussianHeatmaps_reportHighConfidence() {
        val heatmaps = Array(4) { channel ->
            FloatArray(DocQuadPostprocessor.GRID_CELLS) { index ->
                val x = index % 64
                val y = index / 64
                val cx = 16 + channel * 8
                val cy = 18 + channel * 7
                val distSq = (x - cx) * (x - cx) + (y - cy) * (y - cy)
                (5.0 * exp(-distSq / 12.0) - 2.0).toFloat()
            }
        }
        val prob = DocQuadPostprocessor.minPeakProb(heatmaps)
        assertTrue(prob > 0.70)
        val corners = DocQuadPostprocessor.refineCorners(heatmaps)
        assertEquals(4, corners.size)
        for (channel in 0 until 4) {
            assertEquals((16 + channel * 8 + 0.5) * 4.0, corners[channel].x, 2.0)
            assertEquals((18 + channel * 7 + 0.5) * 4.0, corners[channel].y, 2.0)
        }
    }

    @Test
    fun geometryPenalty_flagsInvalidQuads() {
        val valid = listOf(Pt(40.0, 40.0), Pt(216.0, 40.0), Pt(216.0, 216.0), Pt(40.0, 216.0))
        assertEquals(0.0, DocQuadPostprocessor.geometryPenalty(valid), 1e-9)
        val outside = listOf(Pt(0.0, 0.0), Pt(400.0, 0.0), Pt(400.0, 256.0), Pt(0.0, 256.0))
        assertTrue(DocQuadPostprocessor.geometryPenalty(outside) >= 1e5)
        val bowTie = listOf(Pt(0.0, 0.0), Pt(256.0, 256.0), Pt(256.0, 0.0), Pt(0.0, 256.0))
        assertTrue(DocQuadPostprocessor.geometryPenalty(bowTie) >= 1e6)
        assertTrue(DocQuadPostprocessor.geometryPenalty(null) >= 1e6)
    }

    @Test
    fun letterbox_centersPortraitImage() {
        val lb = DocQuadPostprocessor.letterbox(900, 1600)
        assertEquals(0.16, lb[0], 1e-9)
        assertEquals(56.0, lb[1], 1e-9)
        assertEquals(0.0, lb[2], 1e-9)
        val landscape = DocQuadPostprocessor.letterbox(1600, 900)
        assertEquals(0.16, landscape[0], 1e-9)
        assertEquals(0.0, landscape[1], 1e-9)
        assertEquals(56.0, landscape[2], 1e-9)
    }

    @Test
    fun sigmoid_isStableAndMonotonic() {
        assertEquals(0.5, DocQuadPostprocessor.sigmoid(0.0), 1e-9)
        assertTrue(DocQuadPostprocessor.sigmoid(40.0) > 0.999)
        assertTrue(DocQuadPostprocessor.sigmoid(-40.0) < 0.001)
        assertFalse(DocQuadPostprocessor.sigmoid(-1000.0).isNaN())
        assertTrue(abs(DocQuadPostprocessor.sigmoid(1.0) - 0.7310585786) < 1e-6)
    }

    private fun loadGolden(): JSONObject {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream("docquad_sample.json")) {
            "缺少测试资源 docquad_sample.json"
        }
        return JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }
}
