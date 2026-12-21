package com.luminascan.app.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.luminascan.app.base.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min

/**
 * DocQuadNet-256 的 ONNX Runtime 端侧推理封装。
 *
 * @author AI-Generated
 */
class DocQuadModel private constructor(context: Context) {

    private val mAppContext = context.applicationContext
    private val mMutex = Mutex()
    private val mSession: OrtSession by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { createSession() }

    /**
     * 对已按 EXIF 校正的位图执行一次推理，返回模型原始输出。
     */
    suspend fun detect(bitmap: Bitmap): ModelOutput = withContext(Dispatchers.Default) {
        mMutex.withLock {
            val env = OrtEnvironment.getEnvironment()
            val letterbox = DocQuadPostprocessor.letterbox(bitmap.width, bitmap.height)
            val inputBitmap = buildLetterboxBitmap(bitmap)
            var inputBuffer: FloatBuffer? = null
            var inputTensor: OnnxTensor? = null
            var result: OrtSession.Result? = null
            try {
                inputBuffer = fillInputBuffer(inputBitmap)
                inputTensor = OnnxTensor.createTensor(env, inputBuffer, longArrayOf(1, 3, 256, 256))
                result = mSession.run(mapOf(INPUT_NAME to inputTensor))
                val heatmapsTensor = result.get(CORNER_OUTPUT).orElse(null) as? OnnxTensor
                    ?: throw IllegalStateException("模型缺少角点热图输出")
                val maskTensor = result.get(MASK_OUTPUT).orElse(null) as? OnnxTensor
                    ?: throw IllegalStateException("模型缺少掩码输出")
                val heatmaps = readFloats(heatmapsTensor, 4 * DocQuadPostprocessor.GRID_CELLS)
                val mask = readFloats(maskTensor, DocQuadPostprocessor.GRID_CELLS)
                ModelOutput(
                    cornerHeatmaps = Array(4) { channel ->
                        heatmaps.copyOfRange(
                            channel * DocQuadPostprocessor.GRID_CELLS,
                            (channel + 1) * DocQuadPostprocessor.GRID_CELLS
                        )
                    },
                    maskLogits = mask,
                    scale = letterbox[0],
                    offsetX = letterbox[1],
                    offsetY = letterbox[2]
                )
            } finally {
                result?.close()
                inputTensor?.close()
                if (!inputBitmap.isRecycled) {
                    inputBitmap.recycle()
                }
            }
        }
    }

    private fun createSession(): OrtSession {
        val startAt = System.currentTimeMillis()
        val env = OrtEnvironment.getEnvironment()
        val modelBytes = readAsset(MODEL_ASSET)
        val options = OrtSession.SessionOptions()
        return try {
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            options.setIntraOpNumThreads(2)
            options.setInterOpNumThreads(1)
            val session = env.createSession(modelBytes, options)
            LogUtil.i(TAG, "DocQuadNet-256 已加载，耗时 ${System.currentTimeMillis() - startAt}ms，模型 ${modelBytes.size} 字节")
            session
        } finally {
            options.close()
        }
    }

    private fun readAsset(path: String): ByteArray {
        return mAppContext.assets.open(path).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) {
                    break
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }

    private fun buildLetterboxBitmap(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(
            DocQuadPostprocessor.MODEL_SIZE,
            DocQuadPostprocessor.MODEL_SIZE,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        val scale = min(
            DocQuadPostprocessor.MODEL_SIZE.toFloat() / src.width,
            DocQuadPostprocessor.MODEL_SIZE.toFloat() / src.height
        )
        val width = src.width * scale
        val height = src.height * scale
        val left = (DocQuadPostprocessor.MODEL_SIZE - width) / 2f
        val top = (DocQuadPostprocessor.MODEL_SIZE - height) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(src, null, RectF(left, top, left + width, top + height), paint)
        return out
    }

    private fun fillInputBuffer(bitmap: Bitmap): FloatBuffer {
        val size = DocQuadPostprocessor.MODEL_SIZE
        val plane = size * size
        val pixels = IntArray(plane)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        val buffer = ByteBuffer.allocateDirect(3 * plane * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        for (i in 0 until plane) {
            val color = pixels[i]
            buffer.put(i, ((color shr 16) and 0xFF) / 255f)
            buffer.put(plane + i, ((color shr 8) and 0xFF) / 255f)
            buffer.put(2 * plane + i, (color and 0xFF) / 255f)
        }
        return buffer
    }

    private fun readFloats(tensor: OnnxTensor, expectedSize: Int): FloatArray {
        val buffer = tensor.floatBuffer
        if (buffer.remaining() < expectedSize) {
            throw IllegalStateException("模型输出尺寸异常: ${buffer.remaining()} < $expectedSize")
        }
        val data = FloatArray(expectedSize)
        buffer.get(data)
        return data
    }

    /**
     * 模型原始输出与 letterbox 参数。
     */
    data class ModelOutput(
        val cornerHeatmaps: Array<FloatArray>,
        val maskLogits: FloatArray,
        val scale: Double,
        val offsetX: Double,
        val offsetY: Double
    )

    companion object {

        private const val TAG = "DocQuadModel"
        private const val MODEL_ASSET = "docquadnet256.onnx"
        private const val INPUT_NAME = "input"
        private const val CORNER_OUTPUT = "corner_heatmaps"
        private const val MASK_OUTPUT = "mask_logits"

        @Volatile
        private var sInstance: DocQuadModel? = null

        fun getInstance(context: Context): DocQuadModel {
            return sInstance ?: synchronized(this) {
                sInstance ?: DocQuadModel(context.applicationContext).also { sInstance = it }
            }
        }
    }
}
