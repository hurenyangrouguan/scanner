package com.luminascan.app.ml

import ai.onnxruntime.OrtException
import android.content.Context
import android.graphics.Bitmap
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.ImageSize
import com.luminascan.app.common.Pt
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
    val maskCells: Int,
    val fallbackMessage: String? = null
)

/**
 * 文档角点检测入口，低置信度时回退为整幅画面。
 *
 * @author AI-Generated
 */
object DocumentDetector {

    private const val TAG = "DocumentDetector"
    private const val MIN_CONFIDENCE_CORNERS = 0.42
    private const val MIN_CONFIDENCE_MASK = 0.24
    private const val MIN_AREA = 0.06
    private const val MAX_AREA = 0.985

    fun fullFrameDetection(confidence: Float = 0f, message: String? = null): DocumentDetection {
        return DocumentDetection(
            corners = QuadGeometry.toFlat(QuadGeometry.fullFrame()),
            confidence = confidence,
            isAiUsed = false,
            isFallback = true,
            source = DocQuadPostprocessor.RESULT_SOURCE_FALLBACK,
            maskCells = 0,
            fallbackMessage = message
        )
    }

    suspend fun detect(context: Context, bitmap: Bitmap): DocumentDetection {
        val size = ImageSize(bitmap.width, bitmap.height)
        return try {
            withContext(Dispatchers.Default) {
                detectBlocking(context, bitmap, size)
            }
        } catch (e: OrtException) {
            LogUtil.e(TAG, "端侧模型推理失败", e)
            fullFrameDetection(0f, "AI 推理失败，已保留整幅画面")
        } catch (e: IOException) {
            LogUtil.e(TAG, "读取模型资源失败", e)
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

    private suspend fun detectBlocking(
        context: Context,
        bitmap: Bitmap,
        size: ImageSize
    ): DocumentDetection {
        val output = DocQuadModel.getInstance(context).detect(bitmap)
        val raw = DocQuadPostprocessor.postprocess(output.cornerHeatmaps, output.maskLogits)
        val quad256 = raw.quad256
            ?: return fallbackWithConfidence(raw.minPeakProb.toFloat(), "未识别到清晰文档，已保留整幅画面")
        val normalized = DocQuadPostprocessor.mapToNormalized(
            quad256 = quad256,
            srcWidth = size.width,
            srcHeight = size.height,
            scale = output.scale,
            offsetX = output.offsetX,
            offsetY = output.offsetY
        )
        val confidence = raw.minPeakProb.toFloat()
        val minConfidence = if (raw.source == DocQuadPostprocessor.RESULT_SOURCE_MASK) {
            MIN_CONFIDENCE_MASK
        } else {
            MIN_CONFIDENCE_CORNERS
        }
        if (confidence < minConfidence || !QuadGeometry.isPlausibleNormalized(normalized, MIN_AREA, MAX_AREA)) {
            LogUtil.i(
                TAG,
                "检测结果未通过校验: source=${raw.source}, confidence=$confidence, area=${QuadGeometry.area(normalized)}"
            )
            return fallbackWithConfidence(confidence, "未识别到清晰文档，已保留整幅画面")
        }
        LogUtil.i(
            TAG,
            "检测成功: source=${raw.source}, confidence=$confidence, area=${QuadGeometry.area(normalized)}"
        )
        return DocumentDetection(
            corners = QuadGeometry.toFlat(normalized),
            confidence = confidence,
            isAiUsed = true,
            isFallback = false,
            source = raw.source,
            maskCells = raw.maskCells
        )
    }

    private fun fallbackWithConfidence(confidence: Float, message: String): DocumentDetection {
        return fullFrameDetection(confidence, message)
    }
}
