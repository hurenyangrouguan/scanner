package com.luminascan.app.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import com.luminascan.app.base.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * DocAligner 系列模型。
 *
 * @author AI-Generated
 */
enum class AlignerModel(val assetName: String, val inputName: String, val outputName: String) {

    SA24("docaligner_sa24.onnx", "img", "heatmap"),
    LC100("docaligner_lc100.onnx", "img", "heatmap")
}

/**
 * DocAligner ONNX Runtime 推理封装，模型文件首次使用时从 assets 释放到应用私有目录。
 *
 * @author AI-Generated
 */
class DocAlignerModel private constructor(context: Context) {

    private val mAppContext = context.applicationContext
    private val mMutex = Mutex()
    private val mSessions = arrayOfNulls<OrtSession>(AlignerModel.entries.size)

    suspend fun run(model: AlignerModel, pixels: IntArray): FloatArray {
        require(pixels.size == AlignerPreprocess.PIXELS) { "pixels must contain ${AlignerPreprocess.PIXELS} pixels" }
        return withContext(Dispatchers.Default) {
            mMutex.withLock {
                val session = ensureSession(model)
                runOnce(session, model, pixels)
            }
        }
    }

    private fun ensureSession(model: AlignerModel): OrtSession {
        mSessions[model.ordinal]?.let { return it }
        val startAt = System.currentTimeMillis()
        val env = OrtEnvironment.getEnvironment()
        val modelFile = prepareModelFile(model)
        val options = OrtSession.SessionOptions()
        return try {
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            options.setIntraOpNumThreads(INTRA_THREADS)
            options.setInterOpNumThreads(1)
            val session = env.createSession(modelFile.absolutePath, options)
            mSessions[model.ordinal] = session
            LogUtil.i(TAG, "${model.name} 模型已加载，耗时 ${System.currentTimeMillis() - startAt}ms")
            session
        } finally {
            options.close()
        }
    }

    private fun prepareModelFile(model: AlignerModel): File {
        val dir = File(mAppContext.filesDir, MODEL_DIR)
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory) {
            throw IOException("创建模型目录失败: ${dir.absolutePath}")
        }
        val target = File(dir, model.assetName)
        if (target.exists() && target.length() > 0L) {
            return target
        }
        val tmp = File(dir, "${model.assetName}.tmp")
        val startAt = System.currentTimeMillis()
        mAppContext.assets.open(model.assetName).use { input ->
            FileOutputStream(tmp).use { output ->
                val buffer = ByteArray(COPY_BUFFER)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) {
                        break
                    }
                    output.write(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        if (!tmp.renameTo(target)) {
            if (!tmp.delete()) {
                LogUtil.w(TAG, "模型临时文件清理失败: ${tmp.name}")
            }
            throw IOException("模型文件落盘失败: ${model.assetName}")
        }
        LogUtil.i(TAG, "模型已释放: ${model.assetName}, ${target.length()} 字节, 耗时 ${System.currentTimeMillis() - startAt}ms")
        return target
    }

    private fun runOnce(session: OrtSession, model: AlignerModel, pixels: IntArray): FloatArray {
        val env = OrtEnvironment.getEnvironment()
        val buffer = ByteBuffer.allocateDirect(3 * AlignerPreprocess.PIXELS * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        AlignerPreprocess.fillInput(pixels, buffer)
        var inputTensor: OnnxTensor? = null
        var result: OrtSession.Result? = null
        return try {
            val side = AlignerPreprocess.SIZE.toLong()
            inputTensor = OnnxTensor.createTensor(env, buffer, longArrayOf(1L, 3L, side, side))
            result = session.run(mapOf(model.inputName to inputTensor))
            val output = result.get(model.outputName).orElse(null) as? OnnxTensor
                ?: throw IllegalStateException("模型缺少输出: ${model.outputName}")
            val floatBuffer = output.floatBuffer
            if (floatBuffer.remaining() < DocAlignerPostprocessor.HEATMAP_SIZE) {
                throw IllegalStateException("模型输出尺寸异常: ${floatBuffer.remaining()}")
            }
            FloatArray(DocAlignerPostprocessor.HEATMAP_SIZE).also { floatBuffer.get(it) }
        } finally {
            result?.close()
            inputTensor?.close()
        }
    }

    companion object {

        private const val TAG = "DocAlignerModel"
        private const val MODEL_DIR = "models"
        private const val COPY_BUFFER = 128 * 1024
        private const val INTRA_THREADS = 2

        @Volatile
        private var sInstance: DocAlignerModel? = null

        fun getInstance(context: Context): DocAlignerModel {
            return sInstance ?: synchronized(this) {
                sInstance ?: DocAlignerModel(context.applicationContext).also { sInstance = it }
            }
        }
    }
}
