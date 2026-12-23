package com.luminascan.app.feature.camera

import android.app.Application
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.luminascan.app.R
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.AppPrefs
import com.luminascan.app.common.FilterType
import com.luminascan.app.common.ImageStore
import com.luminascan.app.common.PoseSnapshot
import com.luminascan.app.common.QuadGeometry
import com.luminascan.app.database.ScanPage
import com.luminascan.app.database.ScanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * 拍摄页事件。
 *
 * @author AI-Generated
 */
sealed interface CameraEvent {

    data class OnCaptured(val pageId: String) : CameraEvent

    data class OnBatchCaptured(val pageIds: List<String>) : CameraEvent
}

/**
 * 拍摄页状态。
 *
 * @author AI-Generated
 */
data class CameraUiState(
    val isCapturing: Boolean = false,
    val lastPageId: String? = null,
    val lastOriginalPath: String? = null,
    val errorMessage: String? = null,
    val isAutoCropEnabled: Boolean = true,
    val isBatchMode: Boolean = false,
    val batchPageIds: List<String> = emptyList()
)

/**
 * 拍摄流程状态管理，负责原图落盘与扫描记录创建。
 *
 * @author AI-Generated
 */
class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val mRepository = ScanRepository.getInstance(application)
    private val mPrefs = AppPrefs(application)
    private val mUiState = MutableStateFlow(
        CameraUiState(isAutoCropEnabled = mPrefs.isAutoCropEnabled())
    )
    private val mEvents = MutableSharedFlow<CameraEvent>(extraBufferCapacity = 2)
    private var mPendingPose: PoseSnapshot? = null
    private var mPendingFocalPx = 0f

    val uiState: StateFlow<CameraUiState> = mUiState.asStateFlow()
    val events: SharedFlow<CameraEvent> = mEvents.asSharedFlow()

    fun capture(imageCapture: ImageCapture, pose: PoseSnapshot? = null, focalPx: Float = 0f) {
        if (mUiState.value.isCapturing) {
            return
        }
        val app = getApplication<Application>()
        val pageId = UUID.randomUUID().toString()
        val target = ImageStore.originalFile(app, ImageStore.originalNameFor(pageId))
        mPendingPose = pose
        mPendingFocalPx = focalPx
        mUiState.update { it.copy(isCapturing = true, errorMessage = null) }
        val options = ImageCapture.OutputFileOptions.Builder(target).build()
        val executor = ContextCompat.getMainExecutor(app)
        imageCapture.takePicture(
            options,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val capturedPose = mPendingPose
                    val capturedFocal = mPendingFocalPx
                    mPendingPose = null
                    mPendingFocalPx = 0f
                    handleImageSaved(pageId, target, capturedPose, capturedFocal)
                }

                override fun onError(exception: ImageCaptureException) {
                    LogUtil.e(TAG, "拍摄失败: imageCaptureError=${exception.imageCaptureError}", exception)
                    mPendingPose = null
                    mPendingFocalPx = 0f
                    ImageStore.deleteQuietly(target)
                    viewModelScope.launch {
                        failCapture(app.getString(R.string.camera_capture_failed))
                    }
                }
            }
        )
    }

    fun clearError() {
        mUiState.update { it.copy(errorMessage = null) }
    }

    fun setBatchMode(isBatchMode: Boolean) {
        val current = mUiState.value
        if (current.isCapturing || current.batchPageIds.isNotEmpty() || current.isBatchMode == isBatchMode) {
            return
        }
        mUiState.update { it.copy(isBatchMode = isBatchMode) }
    }

    fun finishBatch() {
        val current = mUiState.value
        if (current.isCapturing || current.batchPageIds.isEmpty()) {
            return
        }
        viewModelScope.launch {
            mEvents.emit(CameraEvent.OnBatchCaptured(current.batchPageIds.toList()))
        }
    }

    private fun handleImageSaved(pageId: String, target: File, pose: PoseSnapshot?, focalPx: Float) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    val size = ImageStore.orientedDimensions(target)
                        ?: throw IOException("原图尺寸读取失败: ${target.name}")
                    if (target.length() <= 0L) {
                        throw IOException("原图文件为空: ${target.name}")
                    }
                    val now = System.currentTimeMillis()
                    val created = ScanPage(
                        id = pageId,
                        originalName = target.name,
                        processedName = null,
                        originalWidth = size.width,
                        originalHeight = size.height,
                        processedWidth = 0,
                        processedHeight = 0,
                        corners = QuadGeometry.toFlat(QuadGeometry.fullFrame()),
                        filterKey = FilterType.ORIGINAL.key,
                        createdAt = now,
                        updatedAt = now,
                        isPrepared = false,
                        aiConfidence = 0f,
                        isUsedAi = false,
                        poseTiltDeg = pose?.tiltDeg ?: PoseSnapshot.INVALID_TILT,
                        poseRollDeg = pose?.rollDeg ?: 0f,
                        poseUpX = pose?.upX ?: 0f,
                        poseUpY = pose?.upY ?: -1f,
                        focalPx = focalPx,
                        isPoseCorrected = false
                    )
                    mRepository.addPage(created)
                    created
                }
                LogUtil.i(
                    TAG,
                    "原图已保存: ${page.originalWidth}x${page.originalHeight}, 文件=${target.name}"
                )
                val isBatch = mUiState.value.isBatchMode
                mUiState.update { current ->
                    val updated = current.copy(
                        isCapturing = false,
                        lastPageId = page.id,
                        lastOriginalPath = target.absolutePath,
                        errorMessage = null
                    )
                    if (isBatch) {
                        updated.copy(batchPageIds = current.batchPageIds + page.id)
                    } else {
                        updated
                    }
                }
                if (!isBatch) {
                    mEvents.emit(CameraEvent.OnCaptured(page.id))
                }
            } catch (e: IOException) {
                LogUtil.e(TAG, "原图入库失败", e)
                ImageStore.deleteQuietly(target)
                failCapture(app.getString(R.string.camera_capture_failed))
            } catch (e: SecurityException) {
                LogUtil.e(TAG, "原图保存权限异常", e)
                ImageStore.deleteQuietly(target)
                failCapture(app.getString(R.string.camera_capture_failed))
            }
        }
    }

    private suspend fun failCapture(message: String) {
        mUiState.update { it.copy(isCapturing = false, errorMessage = message) }
    }

    companion object {

        private const val TAG = "CameraViewModel"

        fun factory(application: Application): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CameraViewModel(application) as T
                }
            }
        }
    }
}
