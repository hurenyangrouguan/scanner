package com.luminascan.app.ml

import ai.onnxruntime.OrtException
import android.content.Context
import com.luminascan.app.base.LogUtil
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * 预览帧文稿检测器：逐帧轮询轻量模型与主模型的不同增强变体，锁定命中率最高的分支。
 *
 * @author AI-Generated
 */
class PreviewDocumentScanner(context: Context) {

    private val mContext = context.applicationContext
    private var mActiveStep = -1
    private var mExploreStep = 0
    private var mMissStreak = 0
    private var mBest: Hit? = null
    private var mBestAt = 0L

    @Synchronized
    fun scan(pixels: IntArray, nowMs: Long): DocumentDetection? {
        if (pixels.size != AlignerPreprocess.PIXELS) {
            return null
        }
        val step = chooseStep()
        val hit = try {
            evaluate(step, pixels)
        } catch (e: OrtException) {
            LogUtil.w(TAG, "预览推理失败: ${e.message}")
            null
        } catch (e: IOException) {
            LogUtil.w(TAG, "预览模型读取失败: ${e.message}")
            null
        } catch (e: IllegalStateException) {
            LogUtil.w(TAG, "预览模型状态异常: ${e.message}")
            null
        } catch (e: IllegalArgumentException) {
            LogUtil.w(TAG, "预览模型输入异常: ${e.message}")
            null
        } catch (e: OutOfMemoryError) {
            LogUtil.w(TAG, "预览模型内存不足")
            null
        }
        if (hit != null && hit.confidence >= MIN_CONFIDENCE) {
            mActiveStep = step
            mMissStreak = 0
            mBest = hit
            mBestAt = nowMs
            return hit.toDetection()
        }
        if (mActiveStep == step) {
            mMissStreak++
        }
        val best = mBest
        if (best == null || nowMs - mBestAt > BEST_HOLD_MS) {
            mBest = null
            mActiveStep = -1
            return null
        }
        return best.toDetection()
    }

    @Synchronized
    fun reset() {
        mActiveStep = -1
        mExploreStep = 0
        mMissStreak = 0
        mBest = null
        mBestAt = 0L
    }

    private fun chooseStep(): Int {
        if (mActiveStep >= 0) {
            if (mMissStreak < MAX_MISS_STREAK) {
                return mActiveStep
            }
            mActiveStep = -1
            mMissStreak = 0
        }
        val step = mExploreStep
        mExploreStep = (mExploreStep + 1) % STEP_COUNT
        return step
    }

    private fun evaluate(step: Int, base: IntArray): Hit? {
        val variant: AlignerModel
        val variantName: String
        when (step) {
            0 -> {
                variant = AlignerModel.LC100
                variantName = "raw"
            }
            1 -> {
                variant = AlignerModel.LC100
                variantName = "eq"
            }
            2 -> {
                variant = AlignerModel.SA24
                variantName = "raw"
            }
            3 -> {
                variant = AlignerModel.SA24
                variantName = "eq"
            }
            4 -> {
                variant = AlignerModel.LC100
                variantName = "auto"
            }
            5 -> {
                variant = AlignerModel.SA24
                variantName = "loc"
            }
            else -> {
                variant = AlignerModel.LC100
                variantName = "loc"
            }
        }
        val input = when (variantName) {
            "eq" -> AlignerPreprocess.lumaEqualize(base)
            "auto" -> AlignerPreprocess.autoContrast(base)
            "loc" -> AlignerPreprocess.localNormalize(base)
            else -> base
        }
        val model = DocAlignerModel.getInstance(mContext)
        val heatmap = runBlocking { model.run(variant, input) }
        val candidate = DocAlignerPostprocessor.decode(heatmap) ?: return null
        return Hit(candidate.flat, candidate.confidence, "${variant.name}/$variantName")
    }

    private data class Hit(
        val corners: List<Float>,
        val confidence: Float,
        val source: String
    ) {
        fun toDetection(): DocumentDetection {
            return DocumentDetection(
                corners = corners,
                confidence = confidence,
                isAiUsed = true,
                isFallback = false,
                source = source
            )
        }
    }

    companion object {

        private const val TAG = "PreviewDocumentScanner"
        private const val STEP_COUNT = 7
        private const val MAX_MISS_STREAK = 2
        private const val MIN_CONFIDENCE = 0.33f
        private const val BEST_HOLD_MS = 1500L
    }
}
