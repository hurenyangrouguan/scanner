package com.luminascan.app

import com.luminascan.app.feature.camera.LiveQuadSmoother
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveQuadSmootherTest {

    private val baseQuad = listOf(0.2f, 0.2f, 0.8f, 0.2f, 0.8f, 0.8f, 0.2f, 0.8f)

    @Test
    fun firstDetection_isReturnedImmediatelyAndFresh() {
        val smoother = LiveQuadSmoother()
        val state = smoother.update(baseQuad, 0.8f, 1000L)
        assertNotNull(state)
        assertEquals(baseQuad, state!!.corners)
        assertEquals(0.8f, state.confidence, 1e-4f)
        assertTrue(state.isFresh)
    }

    @Test
    fun subsequentDetection_isSmoothedTowardNewQuad() {
        val smoother = LiveQuadSmoother(mAlpha = 0.5f)
        smoother.update(baseQuad, 0.8f, 1000L)
        val shifted = listOf(0.3f, 0.2f, 0.8f, 0.2f, 0.8f, 0.8f, 0.3f, 0.8f)
        val state = smoother.update(shifted, 0.9f, 1200L)!!
        assertEquals(0.25f, state.corners[0], 1e-4f)
        assertEquals(0.25f, state.corners[6], 1e-4f)
        assertEquals(0.9f, state.confidence, 1e-4f)
        assertTrue(state.isFresh)
    }

    @Test
    fun bigJump_snapsToNewQuad() {
        val smoother = LiveQuadSmoother(mAlpha = 0.2f, mMaxJump = 0.15f)
        smoother.update(baseQuad, 0.8f, 1000L)
        val jumped = listOf(0.5f, 0.2f, 0.9f, 0.2f, 0.9f, 0.8f, 0.5f, 0.8f)
        val state = smoother.update(jumped, 0.8f, 1200L)!!
        assertEquals(jumped, state.corners)
    }

    @Test
    fun missingDetection_holdsThenFadesThenExpires() {
        val smoother = LiveQuadSmoother(mHoldMs = 1000L, mFreshMs = 500L)
        smoother.update(baseQuad, 0.8f, 1000L)
        val held = smoother.update(null, 0f, 1300L)
        assertNotNull(held)
        assertTrue(held!!.isFresh)
        val stale = smoother.update(null, 0f, 1700L)
        assertNotNull(stale)
        assertFalse(stale!!.isFresh)
        assertTrue(stale.confidence < 0.8f)
        assertNull(smoother.update(null, 0f, 2100L))
    }

    @Test
    fun reset_clearsTrackedQuad() {
        val smoother = LiveQuadSmoother()
        smoother.update(baseQuad, 0.8f, 1000L)
        smoother.reset()
        assertNull(smoother.update(null, 0f, 1100L))
    }
}
