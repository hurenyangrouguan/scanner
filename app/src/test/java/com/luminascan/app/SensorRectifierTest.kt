package com.luminascan.app

import com.luminascan.app.common.Pt
import com.luminascan.app.common.QuadGeometry
import com.luminascan.app.common.ScanPose
import com.luminascan.app.common.SensorRectifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class SensorRectifierTest {

    private data class Vec3(val x: Double, val y: Double, val z: Double)

    private data class Projection(val corners: List<Float>, val pose: ScanPose)

    private fun projectPage(tiltDeg: Double, focalPx: Double = 1000.0): Projection {
        val imageW = 1080
        val imageH = 1920
        val pageW = 0.210
        val pageH = 0.297
        val distance = 0.35
        val rad = Math.toRadians(tiltDeg)
        val forward = Vec3(0.0, sin(rad), -cos(rad))
        val right = Vec3(1.0, 0.0, 0.0)
        val down = Vec3(
            forward.y * right.z - forward.z * right.y,
            forward.z * right.x - forward.x * right.z,
            forward.x * right.y - forward.y * right.x
        )
        val camera = Vec3(0.0, 0.0, distance)
        val world = listOf(
            Vec3(-pageW / 2.0, pageH / 2.0, 0.0),
            Vec3(pageW / 2.0, pageH / 2.0, 0.0),
            Vec3(pageW / 2.0, -pageH / 2.0, 0.0),
            Vec3(-pageW / 2.0, -pageH / 2.0, 0.0)
        )
        val pixels = world.map { point ->
            val rel = Vec3(point.x - camera.x, point.y - camera.y, point.z - camera.z)
            val x = dot(rel, right)
            val y = dot(rel, down)
            val z = dot(rel, forward)
            Pt(focalPx * x / z + imageW / 2.0, focalPx * y / z + imageH / 2.0)
        }
        val normalized = pixels.map { Pt(it.x / (imageW - 1), it.y / (imageH - 1)) }
        val upX = 0.0
        val upY = -1.0
        return Projection(QuadGeometry.toFlat(normalized), ScanPose(tiltDeg.toFloat(), 0f, upX.toFloat(), upY.toFloat()))
    }

    private fun dot(a: Vec3, b: Vec3): Double = a.x * b.x + a.y * b.y + a.z * b.z

    @Test
    fun frontoParallelShot_needsNoCorrection() {
        val projection = projectPage(0.0)
        val plan = SensorRectifier.plan(projection.corners, 1080, 1920, projection.pose, 0f)
        assertFalse(plan.isApplied)
        assertNull(plan.targetAspect)
        assertEquals(0, plan.rotationTurnsCcw)
    }

    @Test
    fun tiltedShot_recoversTrueAspectRatioFromPoseAndHomography() {
        val projection = projectPage(30.0)
        val plan = SensorRectifier.plan(projection.corners, 1080, 1920, projection.pose, 0f)
        val trueAspect = 0.210 / 0.297
        assertTrue(plan.isAspectCorrected)
        assertNotNull(plan.targetAspect)
        assertEquals(trueAspect, plan.targetAspect!!, 0.01)
        assertEquals(1000.0, plan.focalPx, 25.0)
        assertEquals(0, plan.rotationTurnsCcw)
    }

    @Test
    fun obliqueShots_recoverAspectAtMultipleAngles() {
        val trueAspect = 0.210 / 0.297
        for (tilt in listOf(15.0, 25.0, 40.0)) {
            val projection = projectPage(tilt)
            val plan = SensorRectifier.plan(projection.corners, 1080, 1920, projection.pose, 0f)
            assertTrue("tilt=$tilt", plan.isAspectCorrected)
            assertEquals("tilt=$tilt", trueAspect, plan.targetAspect!!, 0.015)
        }
    }

    @Test
    fun targetSize_matchesCorrectedAspectAndRespectsMaxDim() {
        val projection = projectPage(30.0)
        val plan = SensorRectifier.plan(projection.corners, 1080, 1920, projection.pose, 0f)
        val size = SensorRectifier.targetSize(projection.corners, 1080, 1920, 3200, plan)
        val base = QuadGeometry.cropTargetSize(
            QuadGeometry.fromFlat(projection.corners), 1080, 1920, 3200
        )
        val trueAspect = 0.210 / 0.297
        assertEquals(trueAspect, size.width.toDouble() / size.height.toDouble(), 0.012)
        assertTrue(base.width > 0 && base.height > 0)
        assertTrue(maxOf(size.width, size.height) <= 3200)
    }

    @Test
    fun focalHint_isUsedWhenSensorEstimateUnavailable() {
        val corners = listOf(0.2f, 0.15f, 0.8f, 0.15f, 0.8f, 0.65f, 0.2f, 0.65f)
        val plan = SensorRectifier.plan(
            corners, 1000, 1000, ScanPose(30f, 0f, 0f, -1f), 720f
        )
        assertEquals(720.0, plan.focalPx, 0.01)
        assertFalse(plan.isAspectCorrected)
    }

    @Test
    fun rotationFollowsGravityDirectionOnAxisAlignedQuad() {
        val corners = listOf(0.2f, 0.15f, 0.8f, 0.15f, 0.8f, 0.65f, 0.2f, 0.65f)
        val cases = listOf(
            Triple(0f, -1f, 0),
            Triple(0f, 1f, 2),
            Triple(1f, 0f, 1),
            Triple(-1f, 0f, 3)
        )
        for ((upX, upY, expected) in cases) {
            val plan = SensorRectifier.plan(
                corners, 1000, 1000, ScanPose(30f, 0f, upX, upY), 0f
            )
            assertEquals("up=($upX,$upY)", expected, plan.rotationTurnsCcw)
        }
    }

    @Test
    fun rotation_isIgnoredWhenPhoneNearlyFlat() {
        val corners = listOf(0.2f, 0.15f, 0.8f, 0.15f, 0.8f, 0.65f, 0.2f, 0.65f)
        val plan = SensorRectifier.plan(
            corners, 1000, 1000, ScanPose(3f, 0f, 1f, 0f), 700f
        )
        assertEquals(0, plan.rotationTurnsCcw)
    }

    @Test
    fun rotatedTargetSize_swapsDimensionsForOddQuarterTurns() {
        val corners = listOf(0.1f, 0.2f, 0.8f, 0.2f, 0.8f, 0.6f, 0.1f, 0.6f)
        val plan = SensorRectifier.plan(
            corners, 1000, 1000, ScanPose(30f, 0f, 1f, 0f), 0f
        )
        assertEquals(1, plan.rotationTurnsCcw)
        val size = SensorRectifier.targetSize(corners, 1000, 1000, 3200, plan)
        assertTrue(size.width in 398..401)
        assertEquals(699, size.height)
    }

    @Test
    fun invalidInputs_returnEmptyPlanAndNullPoseIsSafe() {
        val corners = QuadGeometry.toFlat(QuadGeometry.fullFrame())
        val plan = SensorRectifier.plan(
            corners, 1000, 1000, ScanPose(30f, 0f, 0f, -1f), 700f
        )
        assertFalse(plan.isApplied)
        val invalid = SensorRectifier.plan(corners, 1000, 1000, null, 700f)
        assertFalse(invalid.isApplied)
    }
}
