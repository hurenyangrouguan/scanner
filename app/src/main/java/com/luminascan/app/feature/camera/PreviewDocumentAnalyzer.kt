package com.luminascan.app.feature.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.luminascan.app.base.LogUtil
import com.luminascan.app.ml.PreviewDocumentScanner

/**
 * 实时文稿预览结果，坐标为正向画面归一化坐标。
 *
 * @author AI-Generated
 */
data class LiveDocumentFrame(
    val corners: List<Float>,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val confidence: Float,
    val isFresh: Boolean
)

/**
 * 平滑后的实时文稿四边形。
 *
 * @author AI-Generated
 */
data class LiveQuadState(
    val corners: List<Float>,
    val confidence: Float,
    val isFresh: Boolean
)

/**
 * 实时文稿四边形指数平滑与短时保持。
 *
 * @author AI-Generated
 */
class LiveQuadSmoother(
    private val mAlpha: Float = 0.48f,
    private val mHoldMs: Long = 1100L,
    private val mFreshMs: Long = 650L,
    private val mMaxJump: Float = 0.24f
) {

    private var mQuad: FloatArray? = null
    private var mLastDetectedAt = 0L
    private var mConfidence = 0f

    @Synchronized
    fun update(corners: List<Float>?, confidence: Float, nowMs: Long): LiveQuadState? {
        if (corners != null && corners.size == 8) {
            val next = FloatArray(8) { corners[it].coerceIn(0f, 1f) }
            val prev = mQuad
            if (prev == null || isBigJump(prev, next)) {
                mQuad = next
            } else {
                for (i in 0 until 8) {
                    prev[i] += (next[i] - prev[i]) * mAlpha
                }
            }
            mLastDetectedAt = nowMs
            mConfidence = confidence.coerceIn(0f, 1f)
        }
        val quad = mQuad ?: return null
        val age = nowMs - mLastDetectedAt
        if (age > mHoldMs) {
            mQuad = null
            return null
        }
        val fade = (1f - age.toFloat() / mHoldMs.toFloat()).coerceIn(0f, 1f)
        return LiveQuadState(
            corners = quad.toList(),
            confidence = mConfidence * (0.55f + 0.45f * fade),
            isFresh = age <= mFreshMs
        )
    }

    @Synchronized
    fun reset() {
        mQuad = null
        mLastDetectedAt = 0L
        mConfidence = 0f
    }

    private fun isBigJump(prev: FloatArray, next: FloatArray): Boolean {
        for (i in 0 until 4) {
            val dx = prev[i * 2] - next[i * 2]
            val dy = prev[i * 2 + 1] - next[i * 2 + 1]
            if (dx * dx + dy * dy > mMaxJump * mMaxJump) {
                return true
            }
        }
        return false
    }
}

/**
 * 预览帧分析器：节流检测文稿四边并输出平滑后的预览结果。
 *
 * @author AI-Generated
 */
class PreviewDocumentAnalyzer(
    context: Context,
    private val mOnResult: (LiveDocumentFrame?) -> Unit
) : ImageAnalysis.Analyzer {

    private val mScanner = PreviewDocumentScanner(context.applicationContext)
    private val mSmoother = LiveQuadSmoother()
    private val mMainHandler = Handler(Looper.getMainLooper())
    private var mLastAnalyzeAt = 0L
    @Volatile
    private var mIsReleased = false

    fun reset() {
        mScanner.reset()
        mSmoother.reset()
        mMainHandler.post {
            if (!mIsReleased) {
                mOnResult(null)
            }
        }
    }

    fun release() {
        mIsReleased = true
        mMainHandler.removeCallbacksAndMessages(null)
    }

    override fun analyze(image: ImageProxy) {
        var raw: Bitmap? = null
        var rotated: Bitmap? = null
        var upright: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            if (mIsReleased) {
                return
            }
            val now = SystemClock.elapsedRealtime()
            if (now - mLastAnalyzeAt < ANALYZE_INTERVAL_MS) {
                return
            }
            mLastAnalyzeAt = now
            val source = image.toBitmap()
            raw = source
            val rotation = image.imageInfo.rotationDegrees
            val up = if (rotation == 0) {
                source
            } else {
                Bitmap.createBitmap(
                    source,
                    0,
                    0,
                    source.width,
                    source.height,
                    Matrix().apply { postRotate(rotation.toFloat()) },
                    true
                ).also { rotated = it }
            }
            upright = up
            val small = Bitmap.createScaledBitmap(up, MODEL_SIZE, MODEL_SIZE, true)
            scaled = small
            val pixels = IntArray(MODEL_SIZE * MODEL_SIZE)
            small.getPixels(pixels, 0, MODEL_SIZE, 0, 0, MODEL_SIZE, MODEL_SIZE)
            val nowMs = SystemClock.elapsedRealtime()
            val detection = mScanner.scan(pixels, nowMs)
            if (mIsReleased) {
                return
            }
            val state = mSmoother.update(
                detection?.corners,
                detection?.confidence ?: 0f,
                nowMs
            )
            val frame = state?.let {
                LiveDocumentFrame(
                    corners = it.corners,
                    sourceWidth = up.width,
                    sourceHeight = up.height,
                    confidence = it.confidence,
                    isFresh = it.isFresh
                )
            }
            mMainHandler.post {
                if (!mIsReleased) {
                    mOnResult(frame)
                }
            }
        } catch (e: IllegalArgumentException) {
            LogUtil.w(TAG, "预览帧解析失败: ${e.message}")
        } catch (e: IllegalStateException) {
            LogUtil.w(TAG, "预览帧状态异常: ${e.message}")
        } catch (e: OutOfMemoryError) {
            LogUtil.w(TAG, "预览检测内存不足")
        } finally {
            val up = upright
            if (scaled != null && scaled !== up && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (rotated != null && !rotated.isRecycled) {
                rotated.recycle()
            }
            if (raw != null && !raw.isRecycled) {
                raw.recycle()
            }
            image.close()
        }
    }

    companion object {

        private const val TAG = "PreviewDocumentAnalyzer"
        private const val MODEL_SIZE = 256
        private const val ANALYZE_INTERVAL_MS = 320L
    }
}
