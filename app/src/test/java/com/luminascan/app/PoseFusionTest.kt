package com.luminascan.app

import com.luminascan.app.common.PoseFusion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PoseFusionTest {

    @Test
    fun snapshot_isNullBeforeFirstAccelerometerSample() {
        val fusion = PoseFusion()
        assertNull(fusion.snapshot(0L))
    }

    @Test
    fun flatPhone_reportsZeroTiltAndDefaultUp() {
        val fusion = PoseFusion()
        fusion.onAccelerometer(0.0, 0.0, 9.81)
        val snapshot = fusion.snapshot(1L)
        assertNotNull(snapshot)
        assertEquals(0f, snapshot!!.tiltDeg, 0.3f)
        assertEquals(0f, snapshot.rollDeg, 0.3f)
        assertEquals(0f, snapshot.upX, 0.01f)
        assertEquals(-1f, snapshot.upY, 0.01f)
    }

    @Test
    fun uprightPhone_reportsNinetyDegreeTilt() {
        val fusion = PoseFusion()
        fusion.onAccelerometer(0.0, 9.81, 0.0)
        val snapshot = fusion.snapshot(1L)!!
        assertEquals(90f, snapshot.tiltDeg, 0.3f)
        assertEquals(0f, snapshot.upX, 0.01f)
        assertEquals(-1f, snapshot.upY, 0.01f)
        assertEquals(0f, snapshot.rollDeg, 0.3f)
    }

    @Test
    fun tiltedPhone_reportsTiltAngleAndUpDirection() {
        val tilt = 30.0
        val rad = Math.toRadians(tilt)
        val fusion = PoseFusion()
        fusion.onAccelerometer(0.0, 9.81 * kotlin.math.sin(rad), 9.81 * kotlin.math.cos(rad))
        val snapshot = fusion.snapshot(1L)!!
        assertEquals(tilt.toFloat(), snapshot.tiltDeg, 0.4f)
        assertEquals(0f, snapshot.upX, 0.01f)
        assertEquals(-1f, snapshot.upY, 0.01f)
        assertEquals(0f, snapshot.rollDeg, 0.4f)
    }

    @Test
    fun rolledPhone_reportsClockwiseRollAndRotatedUpVector() {
        val roll = 25.0
        val rad = Math.toRadians(roll)
        val fusion = PoseFusion()
        fusion.onAccelerometer(-9.81 * kotlin.math.sin(rad), 9.81 * kotlin.math.cos(rad), 0.0)
        val snapshot = fusion.snapshot(1L)!!
        assertEquals(90f, snapshot.tiltDeg, 0.4f)
        assertEquals(roll.toFloat(), snapshot.rollDeg, 0.6f)
        assertEquals(-kotlin.math.sin(rad).toFloat(), snapshot.upX, 0.01f)
        assertEquals(-kotlin.math.cos(rad).toFloat(), snapshot.upY, 0.01f)
    }

    @Test
    fun gyroscope_integratesRotationFromUpright() {
        val fusion = PoseFusion()
        fusion.onAccelerometer(0.0, 9.81, 0.0)
        val omega = -Math.toRadians(20.0) / 0.2
        fusion.onGyroscope(0.0, 0.0, 0.0, 0L)
        fusion.onGyroscope(omega, 0.0, 0.0, 100_000_000L)
        fusion.onGyroscope(omega, 0.0, 0.0, 200_000_000L)
        val snapshot = fusion.snapshot(1L)!!
        assertEquals(70f, snapshot.tiltDeg, 1.5f)
        assertEquals(0f, snapshot.upX, 0.03f)
    }

    @Test
    fun accelerometer_pullsGyroDriftBackToMeasuredTilt() {
        val fusion = PoseFusion()
        fusion.onAccelerometer(0.0, 9.81, 0.0)
        val omega = -Math.toRadians(20.0) / 0.2
        fusion.onGyroscope(0.0, 0.0, 0.0, 0L)
        fusion.onGyroscope(omega, 0.0, 0.0, 100_000_000L)
        fusion.onGyroscope(omega, 0.0, 0.0, 200_000_000L)
        val tiltRad = Math.toRadians(30.0)
        repeat(400) {
            fusion.onAccelerometer(0.0, 9.81 * kotlin.math.sin(tiltRad), 9.81 * kotlin.math.cos(tiltRad))
        }
        val snapshot = fusion.snapshot(1L)!!
        assertEquals(30f, snapshot.tiltDeg, 1.2f)
        assertEquals(-1f, snapshot.upY, 0.03f)
    }

    @Test
    fun gyroscope_gapIsIgnored() {
        val fusion = PoseFusion()
        fusion.onAccelerometer(0.0, 9.81, 0.0)
        fusion.onGyroscope(0.0, 0.0, 0.0, 0L)
        fusion.onGyroscope(-2.0, 0.0, 0.0, 1_000_000_000L)
        val snapshot = fusion.snapshot(1L)!!
        assertEquals(90f, snapshot.tiltDeg, 0.3f)
    }
}
