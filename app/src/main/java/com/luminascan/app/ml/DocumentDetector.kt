package com.luminascan.app.ml

import ai.onnxruntime.OrtException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.EdgeSnapRefiner
import com.luminascan.app.common.QuadGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 文档检测结果。
 *
 * @param corners 归一化四角坐标，顺序为左上、右上、右下、左下
 * @author AI-Generated
 */
data class DocumentDetection(
    val corners: List<Float>,
    val confidence: Float,
    val isAiUsed: Boolean,
    val isFallback: Boolean,
    val source: String,
    val fallbackMessage: String? = null
)

/**
 * 文档四角检测入口：DocAligner FastViT-SA24 主模型，LC100 辅助模型，未命中时回退整幅画面。
 *
 * @author AI-Generated
 */
object DocumentDetector {

    private const val TAG = "DocumentDetector"
    private const val SA_ACCEPT_CONFIDENCE = 0.72f
    private const val SA_MIN_CONFIDENCE = 0.30f
    private const val LC_ACCEPT_CONFIDENCE = 0.45f
    private const val MODEL_SIZE = 256
    private const val RESULT_FALLBACK = "fallback"

    fun fullFrameDetection(confidence: Float = 0f, message: String? = null): DocumentDetection {
        return DocumentDetection(
            corners = QuadGeometry.toFlat(QuadGeometry.fullFrame()),
            confidence = confidence,
            isAiUsed = false,
            isFallback = true,
            source = RESULT_FALLBACK,
            fallbackMessage = message
        )
    }

    suspend fun detect(context: Context, bitmap: Bitmap): DocumentDetection {
        return try {
            val base = withContext(Dispatchers.Default) { resizeTo256(bitmap) }
            val raw = withContext(Dispatchers.Default) { runCascade(context, base) }
            withContext(Dispatchers.Default) { refineEdges(bitmap, raw) }
        } catch (e: OrtException) {
            LogUtil.e(TAG, "端侧模型推理失败", e)
            fullFrameDetection(0f, "AI 推理失败，已保留整幅画面")
        } catch (e: IOException) {
            LogUtil.e(TAG, "读取模型资源失败", e)
            fullFrameDetection(0f, "模型资源读取失败，已保留整幅画面")
        } catch (e: SecurityException) {
            LogUtil.e(TAG, "模型资源访问被拒绝", e)
            fullFrameDetection(0f, "模型资源读取失败，已保留整幅画面")
        } catch (e: IllegalStateException) {
            LogUtil.e(TAG, "模型输出异常", e)
            fullFrameDetection(0f, "AI 输出异常，已保留整幅画面")
        } catch (e: IllegalArgumentException) {
            LogUtil.e(TAG, "模型输入异常", e)
            fullFrameDetection(0f, "输入图片异常，已保留整幅画面")
        } catch (e: OutOfMemoryError) {
            LogUtil.e(TAG, "AI 裁切内存不足", e)
            fullFrameDetection(0f, "内存不足，已保留整幅画面")
        }
    }

    private fun refineEdges(bitmap: Bitmap, detection: DocumentDetection): DocumentDetection {
        if (detection.isFallback) {
            return detection
        }
        val snapped = EdgeSnapRefiner.refineBitmap(bitmap, detection.corners)
        if (!snapped.isRefined) {
            return detection
        }
        LogUtil.i(TAG, "边界吸附校正: source=${detection.source}, shifts=${snapped.shifts}")
        return detection.copy(
            corners = snapped.cornersFlat,
            source = "${detection.source}+snap"
        )
    }

    private fun resizeTo256(src: Bitmap): IntArray {
        val resized = Bitmap.createBitmap(MODEL_SIZE, MODEL_SIZE, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(resized)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(src, null, Rect(0, 0, MODEL_SIZE, MODEL_SIZE), paint)
            val pixels = IntArray(AlignerPreprocess.PIXELS)
            resized.getPixels(pixels, 0, MODEL_SIZE, 0, 0, MODEL_SIZE, MODEL_SIZE)
            return pixels
        } finally {
            if (!resized.isRecycled) {
                resized.recycle()
            }
        }
    }

    private suspend fun runCascade(context: Context, base: IntArray): DocumentDetection {
        val model = DocAlignerModel.getInstance(context)
        val cache = VariantCache(base)
        val saCandidates = ArrayList<ScoredCandidate?>(3)
        saCandidates.add(evaluate(model, AlignerModel.SA24, "raw", base))
        if (bestConfidence(saCandidates) < SA_ACCEPT_CONFIDENCE) {
            saCandidates.add(evaluate(model, AlignerModel.SA24, "eq", cache.equalized()))
            if (bestConfidence(saCandidates) < SA_ACCEPT_CONFIDENCE) {
                saCandidates.add(evaluate(model, AlignerModel.SA24, "loc", cache.localNormalized()))
            }
        }
        val bestSa = saCandidates.filterNotNull().maxByOrNull { it.confidence }
        if (bestSa != null && bestSa.confidence >= SA_MIN_CONFIDENCE) {
            LogUtil.i(TAG, "主模型命中: source=${bestSa.source}, confidence=${bestSa.confidence}")
            return bestSa.toDetection()
        }
        val lcCandidates = ArrayList<ScoredCandidate?>(4)
        val lcVariants = listOf(
            "eq" to cache.equalized(),
            "raw" to base,
            "loc" to cache.localNormalized(),
            "auto" to cache.autoContrasted()
        )
        for ((name, pixels) in lcVariants) {
            lcCandidates.add(evaluate(model, AlignerModel.LC100, name, pixels))
        }
        val bestLc = lcCandidates.filterNotNull().maxByOrNull { it.confidence }
        if (bestLc != null && bestLc.confidence >= LC_ACCEPT_CONFIDENCE) {
            LogUtil.i(TAG, "辅助模型命中: source=${bestLc.source}, confidence=${bestLc.confidence}")
            return bestLc.toDetection()
        }
        val confidence = maxOf(bestSa?.confidence ?: 0f, bestLc?.confidence ?: 0f)
        LogUtil.i(TAG, "未命中有效文档: bestConfidence=$confidence")
        return fullFrameDetection(confidence, "未识别到清晰文档，已保留整幅画面")
    }

    private suspend fun evaluate(
        model: DocAlignerModel,
        variant: AlignerModel,
        variantName: String,
        pixels: IntArray
    ): ScoredCandidate? {
        val heatmap = model.run(variant, pixels)
        val candidate = DocAlignerPostprocessor.decode(heatmap) ?: return null
        return ScoredCandidate(
            corners = candidate.flat,
            confidence = candidate.confidence,
            source = "${variant.name}/$variantName"
        )
    }

    private fun bestConfidence(candidates: List<ScoredCandidate?>): Float {
        return candidates.filterNotNull().maxOfOrNull { it.confidence } ?: 0f
    }

    private data class ScoredCandidate(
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

    private class VariantCache(private val mBase: IntArray) {

        private var mEqualized: IntArray? = null
        private var mLocalNormalized: IntArray? = null
        private var mAutoContrasted: IntArray? = null

        fun equalized(): IntArray {
            return mEqualized ?: AlignerPreprocess.lumaEqualize(mBase).also { mEqualized = it }
        }

        fun localNormalized(): IntArray {
            return mLocalNormalized ?: AlignerPreprocess.localNormalize(mBase).also { mLocalNormalized = it }
        }

        fun autoContrasted(): IntArray {
            return mAutoContrasted ?: AlignerPreprocess.autoContrast(mBase).also { mAutoContrasted = it }
        }
    }
}
