package com.luminascan.app

import com.luminascan.app.ml.AlignerPreprocess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.FloatBuffer
import kotlin.math.sqrt

/**
 * 模型输入预处理单元测试。
 *
 * @author AI-Generated
 */
class AlignerPreprocessTest {

    @Test
    fun autoContrast_stretchesLowRangeImage() {
        val pixels = IntArray(AlignerPreprocess.PIXELS) { i ->
            val x = i % 256
            val v = 50 + x / 2
            argb(v, v, v)
        }
        val out = AlignerPreprocess.autoContrast(pixels)
        val reds = out.map { (it shr 16) and 0xFF }
        assertEquals(0, reds.min())
        assertEquals(255, reds.max())
        assertTrue(out.all { (it ushr 24) == 0xFF })
    }

    @Test
    fun autoContrast_leavesConstantImageUnchanged() {
        val pixels = IntArray(AlignerPreprocess.PIXELS) { argb(120, 130, 140) }
        val out = AlignerPreprocess.autoContrast(pixels)
        assertTrue(pixels.contentEquals(out))
    }

    @Test
    fun lumaEqualize_boostsDarkImageContrast() {
        val pixels = IntArray(AlignerPreprocess.PIXELS) { i ->
            val x = i % 256
            val y = i / 256
            val v = 12 + (x + y) / 14
            argb(v, v, v)
        }
        val out = AlignerPreprocess.lumaEqualize(pixels)
        assertEquals(pixels.size, out.size)
        val srcMean = pixels.sumOf { (it shr 16) and 0xFF } / pixels.size.toDouble()
        val outMean = out.sumOf { (it shr 16) and 0xFF } / out.size.toDouble()
        assertTrue("暗图均衡后平均亮度应提高", outMean > srcMean + 30)
        assertTrue(out.all { (it ushr 24) == 0xFF })
        assertTrue(out.all { (it shr 16) and 0xFF in 0..255 })
    }

    @Test
    fun localNormalize_uniformImageProducesExpectedLevel() {
        val pixels = IntArray(AlignerPreprocess.PIXELS) { argb(128, 128, 128) }
        val out = AlignerPreprocess.localNormalize(pixels)
        val expected = (128f / (128f + 20f) * 210f).toInt()
        assertEquals(expected, (out[0] shr 16) and 0xFF)
        assertEquals(expected, (out[0] shr 8) and 0xFF)
        assertEquals(expected, out[0] and 0xFF)
    }

    @Test
    fun fillInput_writesBgrPlanesNormalized() {
        val pixels = IntArray(AlignerPreprocess.PIXELS)
        pixels[0] = argb(0x11, 0x22, 0x33)
        pixels[1] = argb(0xFF, 0x00, 0x80)
        val buffer = FloatBuffer.allocate(3 * AlignerPreprocess.PIXELS)
        AlignerPreprocess.fillInput(pixels, buffer)
        assertEquals(0x33 / 255f, buffer.get(0), 1e-6f)
        assertEquals(0x22 / 255f, buffer.get(AlignerPreprocess.PIXELS), 1e-6f)
        assertEquals(0x11 / 255f, buffer.get(2 * AlignerPreprocess.PIXELS), 1e-6f)
        assertEquals(0x80 / 255f, buffer.get(1), 1e-6f)
        assertEquals(0x00 / 255f, buffer.get(AlignerPreprocess.PIXELS + 1), 1e-6f)
        assertEquals(0xFF / 255f, buffer.get(2 * AlignerPreprocess.PIXELS + 1), 1e-6f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun lumaEqualize_rejectsWrongSize() {
        AlignerPreprocess.lumaEqualize(IntArray(10))
    }

    @Test
    fun goldenVectors_matchReferenceImplementation() {
        val base = loadRgb("preprocess_base.rgb")
        val expectedEq = loadRgb("preprocess_eq.rgb")
        val expectedLoc = loadRgb("preprocess_loc.rgb")
        val actualEq = AlignerPreprocess.lumaEqualize(base)
        val actualLoc = AlignerPreprocess.localNormalize(base)
        assertImagesClose(expectedEq, actualEq, "lumaEqualize")
        assertImagesClose(expectedLoc, actualLoc, "localNormalize")
    }

    private fun loadRgb(name: String): IntArray {
        val bytes = requireNotNull(javaClass.classLoader?.getResourceAsStream(name)) { "缺少测试资源 $name" }
            .use { it.readBytes() }
        assertEquals(AlignerPreprocess.PIXELS * 3, bytes.size)
        return IntArray(AlignerPreprocess.PIXELS) { i ->
            argb(bytes[i * 3].toInt() and 0xFF, bytes[i * 3 + 1].toInt() and 0xFF, bytes[i * 3 + 2].toInt() and 0xFF)
        }
    }

    private fun assertImagesClose(expected: IntArray, actual: IntArray, label: String) {
        var maxDiff = 0
        var diffCount = 0
        for (i in expected.indices) {
            for (shift in intArrayOf(0, 8, 16)) {
                val diff = kotlin.math.abs(((expected[i] shr shift) and 0xFF) - ((actual[i] shr shift) and 0xFF))
                if (diff > 0) {
                    diffCount++
                }
                if (diff > maxDiff) {
                    maxDiff = diff
                }
            }
        }
        assertTrue("$label 最大偏差过大: $maxDiff", maxDiff <= 1)
        assertTrue("$label 偏差像素过多: $diffCount", diffCount < AlignerPreprocess.PIXELS / 20)
    }

    private fun argb(r: Int, g: Int, b: Int): Int {
        return (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }

    private fun stdDev(values: List<Int>): Double {
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance)
    }
}
