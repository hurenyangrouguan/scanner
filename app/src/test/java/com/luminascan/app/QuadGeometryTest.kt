package com.luminascan.app

import com.luminascan.app.common.ImageSize
import com.luminascan.app.common.Pt
import com.luminascan.app.common.QuadGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/**
 * 四边形几何工具单元测试。
 *
 * @author AI-Generated
 */
class QuadGeometryTest {

    private val tl = Pt(0.0, 0.0)
    private val tr = Pt(1.0, 0.0)
    private val br = Pt(1.0, 1.0)
    private val bl = Pt(0.0, 1.0)

    @Test
    fun fullFrame_coversUnitSquare() {
        val quad = QuadGeometry.fullFrame()
        assertEquals(4, quad.size)
        assertEquals(tl, quad[0])
        assertEquals(tr, quad[1])
        assertEquals(br, quad[2])
        assertEquals(bl, quad[3])
        assertEquals(1.0, QuadGeometry.area(quad), 1e-9)
    }

    @Test
    fun canonicalize_ordersClockwiseFromTopLeft() {
        val shuffled = listOf(
            Pt(0.86, 0.82),
            Pt(0.18, 0.14),
            Pt(0.12, 0.88),
            Pt(0.80, 0.10)
        )
        val ordered = QuadGeometry.canonicalize(shuffled)
        assertEquals(Pt(0.18, 0.14), ordered[0])
        assertEquals(Pt(0.80, 0.10), ordered[1])
        assertEquals(Pt(0.86, 0.82), ordered[2])
        assertEquals(Pt(0.12, 0.88), ordered[3])
        assertTrue(QuadGeometry.isConvexClockwise(ordered))
    }

    @Test
    fun isConvexClockwise_rejectsSwappedOrCollinear() {
        assertFalse(QuadGeometry.isConvexClockwise(listOf(tl, bl, br, tr)))
        assertFalse(QuadGeometry.isConvexClockwise(listOf(tl, tr, Pt(0.5, 0.0), bl)))
        assertFalse(QuadGeometry.isConvexClockwise(listOf(tl, tr, br)))
    }

    @Test
    fun area_handlesTriangleAndBowTieMagnitude() {
        val triangle = listOf(Pt(0.0, 0.0), Pt(1.0, 0.0), Pt(0.0, 1.0), Pt(0.0, 0.0))
        assertEquals(0.5, QuadGeometry.area(triangle), 1e-9)
        val bowTie = listOf(Pt(0.0, 0.0), Pt(1.0, 1.0), Pt(1.0, 0.0), Pt(0.0, 1.0))
        assertEquals(0.0, QuadGeometry.area(bowTie), 1e-9)
    }

    @Test
    fun edgeLengths_returnsFourSides() {
        val edges = QuadGeometry.edgeLengths(QuadGeometry.fullFrame())
        assertEquals(4, edges.size)
        edges.forEach { assertEquals(1.0, it, 1e-9) }
    }

    @Test
    fun flatConversion_roundTrips() {
        val quad = listOf(Pt(0.1, 0.2), Pt(0.9, 0.15), Pt(0.88, 0.92), Pt(0.08, 0.87))
        val flat = QuadGeometry.toFlat(quad)
        assertEquals(8, flat.size)
        val restored = QuadGeometry.fromFlat(flat)
        for (i in 0 until 4) {
            assertEquals(quad[i].x, restored[i].x, 1e-6)
            assertEquals(quad[i].y, restored[i].y, 1e-6)
        }
        assertEquals(QuadGeometry.fullFrame(), QuadGeometry.fromFlat(listOf(1f, 2f)))
    }

    @Test
    fun isFullFrame_detectsSmallDeviations() {
        assertTrue(QuadGeometry.isFullFrame(QuadGeometry.fullFrame()))
        val slightlyInset = listOf(Pt(0.01, 0.01), Pt(0.99, 0.01), Pt(0.99, 0.99), Pt(0.01, 0.99))
        assertTrue(QuadGeometry.isFullFrame(slightlyInset))
        val cropped = listOf(Pt(0.2, 0.15), Pt(0.85, 0.15), Pt(0.85, 0.9), Pt(0.2, 0.9))
        assertFalse(QuadGeometry.isFullFrame(cropped))
    }

    @Test
    fun isPlausibleNormalized_checksAreaBoundsAndShape() {
        val largeCrop = listOf(Pt(0.05, 0.05), Pt(0.95, 0.05), Pt(0.95, 0.95), Pt(0.05, 0.95))
        assertTrue(QuadGeometry.isPlausibleNormalized(largeCrop))
        assertFalse(QuadGeometry.isPlausibleNormalized(QuadGeometry.fullFrame()))
        val tiny = listOf(Pt(0.1, 0.1), Pt(0.2, 0.1), Pt(0.2, 0.2), Pt(0.1, 0.2))
        assertFalse(QuadGeometry.isPlausibleNormalized(tiny))
        val outside = listOf(Pt(-0.3, 0.0), Pt(1.0, 0.0), Pt(1.0, 1.0), Pt(0.0, 1.0))
        assertFalse(QuadGeometry.isPlausibleNormalized(outside))
        val concave = listOf(Pt(0.1, 0.1), Pt(0.9, 0.1), Pt(0.9, 0.9), Pt(0.5, 0.5))
        assertFalse(QuadGeometry.isPlausibleNormalized(concave))
    }

    @Test
    fun clampToUnit_keepsCoordinatesInsideImage() {
        val clamped = QuadGeometry.clampToUnit(
            listOf(Pt(-0.2, 0.5), Pt(1.3, -0.1), Pt(0.9, 1.4), Pt(0.1, 0.1))
        )
        assertEquals(Pt(0.0, 0.5), clamped[0])
        assertEquals(Pt(1.0, 0.0), clamped[1])
        assertEquals(Pt(0.9, 1.0), clamped[2])
        assertEquals(Pt(0.1, 0.1), clamped[3])
    }

    @Test
    fun cropTargetSize_matchesDocumentEdgesAndLimitsLongSide() {
        val quad = QuadGeometry.toFlat(
            listOf(Pt(0.1, 0.1), Pt(0.9, 0.1), Pt(0.9, 0.9), Pt(0.1, 0.9))
        )
        val full = QuadGeometry.cropTargetSize(QuadGeometry.fromFlat(quad), 1000, 1000, 2000)
        assertEquals(799, full.width)
        assertEquals(799, full.height)
        val limited = QuadGeometry.cropTargetSize(QuadGeometry.fromFlat(quad), 6000, 6000, 3200)
        assertEquals(3200, limited.width)
        assertEquals(3200, limited.height)
        assertTrue(limited is ImageSize)
    }

    @Test
    fun cropTargetSize_handlesPerspectiveEdgeVariance() {
        val quad = listOf(Pt(0.1, 0.1), Pt(0.9, 0.1), Pt(0.8, 0.9), Pt(0.2, 0.9))
        val sizeData = QuadGeometry.cropTargetSize(quad, 1000, 500, 5000)
        val w = 999.0
        val h = 499.0
        val pixelQuad = listOf(
            Pt(0.1 * w, 0.1 * h),
            Pt(0.9 * w, 0.1 * h),
            Pt(0.8 * w, 0.9 * h),
            Pt(0.2 * w, 0.9 * h)
        )
        val edges = QuadGeometry.edgeLengths(pixelQuad)
        val expectedWidth = maxOf(edges[0], edges[2]).roundToInt()
        val expectedHeight = maxOf(edges[3], edges[1]).roundToInt()
        assertEquals(expectedWidth, sizeData.width)
        assertEquals(expectedHeight, sizeData.height)
        assertTrue(sizeData.width > sizeData.height)
    }
}
