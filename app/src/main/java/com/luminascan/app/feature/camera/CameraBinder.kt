package com.luminascan.app.feature.camera

import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.util.Size
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import com.luminascan.app.base.LogUtil
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 相机绑定结果。
 *
 * @author AI-Generated
 */
data class BoundCamera(
    val camera: Camera,
    val imageCapture: ImageCapture,
    val captureSize: Size?,
    val sensorMaxJpegSize: Size?,
    val focalPx: Float,
    val analysis: ImageAnalysis?,
    val analysisExecutor: ExecutorService?
)

/**
 * CameraX 绑定助手，优先为拍照用例选择传感器支持的最大 JPEG 分辨率。
 *
 * @author AI-Generated
 */
object CameraBinder {

    private const val TAG = "CameraBinder"
    private const val MAX_BOUND = 16384
    private const val PREVIEW_WIDTH = 1280
    private const val PREVIEW_HEIGHT = 960
    private const val ANALYSIS_WIDTH = 640
    private const val ANALYSIS_HEIGHT = 480

    fun maxJpegSize(provider: ProcessCameraProvider, selector: CameraSelector): Size? {
        return try {
            val cameraInfo = provider.getCameraInfo(selector)
            val map = Camera2CameraInfo.from(cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            map?.getOutputSizes(ImageFormat.JPEG)
                ?.maxByOrNull { it.width.toLong() * it.height.toLong() }
        } catch (e: IllegalArgumentException) {
            LogUtil.w(TAG, "读取传感器 JPEG 分辨率失败: ${e.message}")
            null
        } catch (e: SecurityException) {
            LogUtil.w(TAG, "读取相机参数被拒绝: ${e.message}")
            null
        }
    }

    fun bind(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        previewView: PreviewView,
        analyzer: ImageAnalysis.Analyzer? = null
    ): BoundCamera {
        val maxJpeg = maxJpegSize(provider, selector)
        val candidates = ArrayList<Size>()
        if (maxJpeg != null) {
            candidates.add(maxJpeg)
        }
        if (maxJpeg == null || maxJpeg.width < MAX_BOUND || maxJpeg.height < MAX_BOUND) {
            candidates.add(Size(MAX_BOUND, MAX_BOUND))
        }
        var lastError: IllegalArgumentException? = null
        for (target in candidates) {
            if (analyzer != null) {
                val attempt = tryBindWithAnalysis(
                    provider, lifecycleOwner, selector, previewView, target, maxJpeg, analyzer
                )
                val boundWithAnalysis = attempt.camera
                if (boundWithAnalysis != null) {
                    return boundWithAnalysis
                }
                attempt.error?.let { lastError = it }
            }
            val preview = buildPreview(previewView)
            val imageCapture = buildImageCapture(target)
            try {
                provider.unbindAll()
                val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                val actual = imageCapture.resolutionInfo?.resolution ?: maxJpeg
                val focal = focalLengthPx(provider, selector, actual ?: target)
                LogUtil.i(
                    TAG,
                    "相机绑定成功(双用例): 目标=${target.width}x${target.height}, " +
                        "拍照=${actual?.width}x${actual?.height}, " +
                        "传感器最大=${maxJpeg?.width}x${maxJpeg?.height}, 焦距=${focal}px"
                )
                return BoundCamera(camera, imageCapture, actual, maxJpeg, focal, null, null)
            } catch (e: IllegalArgumentException) {
                lastError = e
                LogUtil.w(TAG, "分辨率组合绑定失败: target=${target.width}x${target.height}, ${e.message}")
            }
        }
        throw lastError ?: IllegalArgumentException("无法绑定相机用例")
    }

    private data class AnalysisAttempt(
        val camera: BoundCamera?,
        val error: IllegalArgumentException?
    )

    private fun tryBindWithAnalysis(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        selector: CameraSelector,
        previewView: PreviewView,
        target: Size,
        maxJpeg: Size?,
        analyzer: ImageAnalysis.Analyzer
    ): AnalysisAttempt {
        val preview = buildPreview(previewView)
        val imageCapture = buildImageCapture(target)
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "lumina-preview-ml").apply { isDaemon = true }
        }
        val analysis = buildAnalysis(executor, analyzer)
        return try {
            provider.unbindAll()
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, analysis)
            val actual = imageCapture.resolutionInfo?.resolution ?: maxJpeg
            if (maxJpeg != null && actual != null &&
                actual.width.toLong() * actual.height.toLong() <
                maxJpeg.width.toLong() * maxJpeg.height.toLong()
            ) {
                LogUtil.w(
                    TAG,
                    "三用例降低了拍照分辨率，回退双用例: 实际=${actual.width}x${actual.height}, " +
                        "最大=${maxJpeg.width}x${maxJpeg.height}"
                )
                provider.unbindAll()
                try {
                    analysis.clearAnalyzer()
                } catch (clearError: IllegalStateException) {
                    LogUtil.w(TAG, "清理预览分析器失败: ${clearError.message}")
                }
                executor.shutdown()
                return AnalysisAttempt(null, null)
            }
            val focal = focalLengthPx(provider, selector, actual ?: target)
            LogUtil.i(
                TAG,
                "相机绑定成功(三用例): 目标=${target.width}x${target.height}, " +
                    "拍照=${actual?.width}x${actual?.height}, 分析=640x480, 焦距=${focal}px"
            )
            AnalysisAttempt(BoundCamera(camera, imageCapture, actual, maxJpeg, focal, analysis, executor), null)
        } catch (e: IllegalArgumentException) {
            LogUtil.w(TAG, "三用例绑定失败，回退双用例: target=${target.width}x${target.height}, ${e.message}")
            try {
                analysis.clearAnalyzer()
            } catch (clearError: IllegalStateException) {
                LogUtil.w(TAG, "清理预览分析器失败: ${clearError.message}")
            }
            executor.shutdown()
            AnalysisAttempt(null, e)
        }
    }

    private fun focalLengthPx(
        provider: ProcessCameraProvider,
        selector: CameraSelector,
        captureSize: Size
    ): Float {
        return try {
            val info = Camera2CameraInfo.from(provider.getCameraInfo(selector))
            val focal = info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                ?.firstOrNull() ?: 0f
            val physical = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                ?: return 0f
            val sensorLong = maxOf(physical.width, physical.height)
            val imageLong = maxOf(captureSize.width, captureSize.height).toFloat()
            if (focal <= 0f || sensorLong <= 0f || imageLong <= 0f) {
                0f
            } else {
                focal / sensorLong * imageLong
            }
        } catch (e: IllegalArgumentException) {
            LogUtil.w(TAG, "读取镜头焦距失败: ${e.message}")
            0f
        } catch (e: SecurityException) {
            LogUtil.w(TAG, "读取镜头参数被拒绝: ${e.message}")
            0f
        }
    }

    private fun buildPreview(previewView: PreviewView): Preview {
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(PREVIEW_WIDTH, PREVIEW_HEIGHT),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                )
            )
            .build()
        return Preview.Builder()
            .setResolutionSelector(selector)
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
    }

    private fun buildAnalysis(executor: ExecutorService, analyzer: ImageAnalysis.Analyzer): ImageAnalysis {
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(ANALYSIS_WIDTH, ANALYSIS_HEIGHT),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                )
            )
            .build()
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(selector)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .setTargetRotation(Surface.ROTATION_0)
            .build()
        analysis.setAnalyzer(executor, analyzer)
        return analysis
    }

    private fun buildImageCapture(target: Size): ImageCapture {
        val builder = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(100)
            .setTargetRotation(Surface.ROTATION_0)
        val selector = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(target, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
            )
            .build()
        builder.setResolutionSelector(selector)
        return builder.build()
    }
}
