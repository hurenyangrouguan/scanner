package com.luminascan.app

import com.luminascan.app.common.Pt
import com.luminascan.app.common.QuadGeometry
import com.luminascan.app.ml.DocAlignerPostprocessor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp

/**
 * DocAligner 热图解码单元测试。
 *
 * @author AI-Generated
 */
class DocAlignerPostprocessorTest {

    @Test
    fun goldenHeatmap_recoversDocumentQuad() {
        val bytes = requireNotNull(javaClass.classLoader?.getResourceAsStream("docaligner_sample.bin")) {
            "缺少 docaligner_sample.bin"
        }.use { it.readBytes() }
        assertEquals(DocAlignerPostprocessor.HEATMAP_SIZE * Float.SIZE_BYTES, bytes.size)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val heatmap = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE) { buffer.float }
        val metaText = requireNotNull(javaClass.classLoader?.getResourceAsStream("docaligner_sample.json"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val meta = JSONObject(metaText)

        val candidate = DocAlignerPostprocessor.decode(heatmap)
        assertNotNull(candidate)
        val result = candidate!!
        assertTrue(result.confidence > 0.85f)
        val expected = meta.getJSONArray("expectedNorm")
        for (i in 0 until 4) {
            val ex = expected.getJSONArray(i).getDouble(0)
            val ey = expected.getJSONArray(i).getDouble(1)
            assertTrue("角点 $i 偏差过大: ${result.quad[i]}", result.quad[i].dist(Pt(ex, ey)) < 0.008)
        }
        assertTrue(QuadGeometry.isConvexClockwise(result.quad))
    }

    @Test
    fun gaussianBlobs_decodeToCellCenters() {
        val heatmap = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)
        val centers = listOf(30 to 30, 97 to 30, 97 to 97, 30 to 97)
        centers.forEachIndexed { channel, (cx, cy) ->
            fillGaussian(heatmap, channel, cx, cy, 0.90f)
        }
        val candidate = DocAlignerPostprocessor.decode(heatmap)
        assertNotNull(candidate)
        assertEquals(0.90f, candidate!!.confidence, 1e-4f)
        for (i in 0 until 4) {
            val (cx, cy) = centers[i]
            val ex = (cx + 0.5) / 128.0
            val ey = (cy + 0.5) / 128.0
            assertEquals(ex, candidate.quad[i].x, 0.004)
            assertEquals(ey, candidate.quad[i].y, 0.004)
        }
    }

    @Test
    fun largestComponentAroundPeak_ignoresDistantBlob() {
        val heatmap = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)
        val centers = listOf(30 to 30, 97 to 30, 97 to 97, 30 to 97)
        centers.forEachIndexed { channel, (cx, cy) ->
            fillGaussian(heatmap, channel, cx, cy, 0.85f)
        }
        fillGaussian(heatmap, 0, 72, 72, 0.60f)
        val candidate = DocAlignerPostprocessor.decode(heatmap)
        assertNotNull(candidate)
        val ex = 30.5 / 128.0
        val ey = 30.5 / 128.0
        assertEquals(ex, candidate!!.quad[0].x, 0.006)
        assertEquals(ey, candidate.quad[0].y, 0.006)
    }

    @Test
    fun weakPeakOrBlankHeatmap_returnsNull() {
        val weak = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)
        val centers = listOf(30 to 30, 97 to 30, 97 to 97, 30 to 97)
        centers.forEachIndexed { channel, (cx, cy) -> fillGaussian(weak, channel, cx, cy, 0.25f) }
        assertNull(DocAlignerPostprocessor.decode(weak))
        assertNull(DocAlignerPostprocessor.decode(FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)))
    }

    @Test
    fun singleWeakChannel_lowersConfidence() {
        val heatmap = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)
        val centers = listOf(30 to 30, 97 to 30, 97 to 97, 30 to 97)
        centers.forEachIndexed { channel, (cx, cy) ->
            fillGaussian(heatmap, channel, cx, cy, if (channel == 2) 0.34f else 0.90f)
        }
        val candidate = DocAlignerPostprocessor.decode(heatmap)
        assertNotNull(candidate)
        assertEquals(0.34f, candidate!!.confidence, 1e-3f)
    }

    @Test
    fun collapsedCorners_failGeometryValidation() {
        val heatmap = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)
        fillGaussian(heatmap, 0, 50, 50, 0.90f)
        fillGaussian(heatmap, 1, 55, 52, 0.90f)
        fillGaussian(heatmap, 2, 57, 58, 0.90f)
        fillGaussian(heatmap, 3, 52, 60, 0.90f)
        assertNull(DocAlignerPostprocessor.decode(heatmap))
    }

    @Test
    fun canonicalOrder_isIndependentOfChannelOrder() {
        val heatmap = FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE)
        val shuffled = listOf(97 to 97, 30 to 30, 30 to 97, 97 to 30)
        shuffled.forEachIndexed { channel, (cx, cy) -> fillGaussian(heatmap, channel, cx, cy, 0.88f) }
        val candidate = DocAlignerPostprocessor.decode(heatmap)
        assertNotNull(candidate)
        assertEquals(Pt(30.5 / 128.0, 30.5 / 128.0).x, candidate!!.quad[0].x, 0.004)
        assertEquals(Pt(97.5 / 128.0, 97.5 / 128.0).x, candidate.quad[2].x, 0.004)
        assertTrue(QuadGeometry.isPlausibleNormalized(candidate.quad, 0.02, 0.995))
    }

    private fun fillGaussian(
        heatmap: FloatArray,
        channel: Int,
        cx: Int,
        cy: Int,
        peak: Float
    ) {
        val offset = channel * DocAlignerPostprocessor.GRID_CELLS
        for (y in 0 until 128) {
            for (x in 0 until 128) {
                val dx = x - cx
                val dy = y - cy
                val value = (peak * exp(-(dx * dx + dy * dy) / (2.0 * 3.0 * 3.0))).toFloat()
                if (value >= 0.02f) {
                    heatmap[offset + y * 128 + x] = value
                }
            }
        }
        assertTrue(abs(heatmap[offset + cy * 128 + cx] - peak) < 1e-4f)
    }
}
