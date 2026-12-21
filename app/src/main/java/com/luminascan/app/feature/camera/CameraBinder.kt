package com.luminascan.app.feature.camera

import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.util.Size
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import com.luminascan.app.base.LogUtil

/**
 * 相机绑定结果。
 *
 * @author AI-Generated
 */
data class BoundCamera(
    val camera: Camera,
    val imageCapture: ImageCapture,
    val captureSize: Size?,
    val sensorMaxJpegSize: Size?
)

/**
 * CameraX 绑定助手，优先为拍照用例选择传感器支持的最大 JPEG 分辨率。
 *
 * @author AI-Generated
 */
object CameraBinder {

    private const val TAG = "CameraBinder"
    private const val MAX_BOUND = 16384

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
        previewView: PreviewView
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
            val preview = buildPreview(previewView)
            val imageCapture = buildImageCapture(target)
            try {
                provider.unbindAll()
                val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                val actual = imageCapture.resolutionInfo?.resolution ?: maxJpeg
                LogUtil.i(
                    TAG,
                    "相机绑定成功: 目标=${target.width}x${target.height}, " +
                        "拍照=${actual?.width}x${actual?.height}, " +
                        "传感器最大=${maxJpeg?.width}x${maxJpeg?.height}"
                )
                return BoundCamera(camera, imageCapture, actual, maxJpeg)
            } catch (e: IllegalArgumentException) {
                lastError = e
                LogUtil.w(TAG, "分辨率组合绑定失败: target=${target.width}x${target.height}, ${e.message}")
            }
        }
        throw lastError ?: IllegalArgumentException("无法绑定相机用例")
    }

    private fun buildPreview(previewView: PreviewView): Preview {
        val selector = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(1280, 960),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                )
            )
            .build()
        return Preview.Builder()
            .setResolutionSelector(selector)
            .build()
            .also { it.setSurfaceProvider(previewView.surfaceProvider) }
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
