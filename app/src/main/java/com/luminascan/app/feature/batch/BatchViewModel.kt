package com.luminascan.app.feature.batch

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.luminascan.app.R
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.AppPrefs
import com.luminascan.app.common.FilterType
import com.luminascan.app.common.ImageProcessor
import com.luminascan.app.common.ImageStore
import com.luminascan.app.common.QuadGeometry
import com.luminascan.app.database.ScanPage
import com.luminascan.app.database.ScanRepository
import com.luminascan.app.database.toScanPose
import com.luminascan.app.ml.DocumentDetection
import com.luminascan.app.ml.DocumentDetector
import com.luminascan.app.feature.editor.PrepareStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 多页处理状态。
 *
 * @author AI-Generated
 */
data class BatchUiState(
    val pages: List<ScanPage> = emptyList(),
    val totalCount: Int = 0,
    val currentIndex: Int = -1,
    val currentPageId: String? = null,
    val isProcessing: Boolean = true,
    val failedCount: Int = 0,
    val stage: PrepareStage = PrepareStage.IDLE,
    val fatalMessage: String? = null
)

/**
 * 连拍批次的后处理：按顺序对每一页执行 AI 自动裁切与增强，并写回图库。
 *
 * @author AI-Generated
 */
class BatchViewModel(
    application: Application,
    pageIds: List<String>
) : AndroidViewModel(application) {

    private val mRepository = ScanRepository.getInstance(application)
    private val mPrefs = AppPrefs(application)
    private val mIds: List<String> = pageIds.distinct()
    private val mProgress = MutableStateFlow(BatchProgressInfo(total = mIds.size))
    private val mPageFlow = MutableStateFlow<List<ScanPage>>(emptyList())

    val uiState: StateFlow<BatchUiState> = combine(mPageFlow, mProgress) { pages, progress ->
        BatchUiState(
            pages = pages,
            totalCount = progress.total,
            currentIndex = progress.currentIndex,
            currentPageId = progress.currentPageId,
            isProcessing = progress.isProcessing,
            failedCount = progress.failedCount,
            stage = progress.stage,
            fatalMessage = progress.fatalMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BatchUiState(totalCount = mIds.size)
    )

    init {
        viewModelScope.launch {
            mRepository.ensureLoaded()
            mRepository.pages.collect { all ->
                val byId = all.associateBy { it.id }
                mPageFlow.value = mIds.mapNotNull { byId[it] }
            }
        }
        viewModelScope.launch {
            processBatch()
        }
    }

    private suspend fun processBatch() {
        val app = getApplication<Application>()
        val existing = mIds.mapNotNull { mRepository.getPage(it) }
        if (existing.isEmpty()) {
            mProgress.update {
                it.copy(isProcessing = false, fatalMessage = app.getString(R.string.batch_empty))
            }
            return
        }
        mProgress.update {
            it.copy(total = existing.size, isProcessing = true, currentIndex = -1, failedCount = 0)
        }
        for ((index, page) in existing.withIndex()) {
            if (isReady(app, page)) {
                mProgress.update { it.copy(currentIndex = index, currentPageId = null) }
                continue
            }
            mProgress.update {
                it.copy(
                    currentIndex = index,
                    currentPageId = page.id,
                    stage = PrepareStage.LOADING_MODEL
                )
            }
            val updated = prepareOne(app, page) { stage ->
                mProgress.update { it.copy(stage = stage) }
            }
            if (updated == null) {
                LogUtil.w(TAG, "批量处理跳过失败页: id=${page.id}")
                mRepository.deletePage(page)
                mProgress.update { it.copy(failedCount = it.failedCount + 1) }
            }
        }
        mProgress.update {
            it.copy(
                isProcessing = false,
                currentPageId = null,
                stage = PrepareStage.IDLE
            )
        }
    }

    private fun isReady(context: Context, page: ScanPage): Boolean {
        if (!page.isPrepared || page.renderVersion < ScanPage.CURRENT_RENDER_VERSION) {
            return false
        }
        val file = page.processedName?.let { ImageStore.processedFile(context, it) } ?: return false
        return file.exists() && file.length() > 0L
    }

    private suspend fun prepareOne(
        context: Context,
        page: ScanPage,
        onStage: (PrepareStage) -> Unit
    ): ScanPage? {
        val original = ImageStore.originalFile(context, page.originalName)
        val maxDim = ImageProcessor.maxProcessDim()
        val decoded = withContext(Dispatchers.IO) {
            ImageStore.decodeOriented(original, maxDim)
        } ?: return null
        val detection: DocumentDetection
        if (mPrefs.isAutoCropEnabled()) {
            onStage(PrepareStage.DETECTING)
            detection = try {
                DocumentDetector.detect(context, decoded)
            } catch (e: CancellationException) {
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
                throw e
            }
        } else {
            detection = DocumentDetector.fullFrameDetection(0f)
        }
        onStage(PrepareStage.WARPING)
        val processedName = page.processedName ?: ImageStore.processedNameFor(page.id)
        val outcome = withContext(Dispatchers.IO) {
            var cropped: Bitmap? = null
            try {
                val cropResult = ImageProcessor.cropPerspectiveWithPose(
                    decoded, detection.corners, page.toScanPose(), page.focalPx, maxDim
                )
                cropped = cropResult.bitmap
                if (!decoded.isRecycled && decoded !== cropped) {
                    decoded.recycle()
                }
                ImageProcessor.applyFilterInPlace(cropped, FilterType.ENHANCE)
                val target = ImageStore.processedFile(context, processedName)
                if (ImageStore.saveJpeg(cropped, target, ImageProcessor.JPEG_QUALITY)) {
                    BatchRender(cropped.width, cropped.height, cropResult.isPoseCorrected)
                } else {
                    null
                }
            } catch (e: OutOfMemoryError) {
                LogUtil.e(TAG, "批量渲染内存不足", e)
                null
            } catch (e: IllegalArgumentException) {
                LogUtil.e(TAG, "批量渲染参数异常", e)
                null
            } catch (e: SecurityException) {
                LogUtil.e(TAG, "批量渲染写入被拒绝", e)
                null
            } finally {
                if (cropped != null && !cropped.isRecycled) {
                    cropped.recycle()
                }
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
            }
        } ?: return null
        mProgress.update { it.copy(stage = PrepareStage.FINISHING) }
        val canonical = QuadGeometry.toFlat(
            QuadGeometry.clampToUnit(QuadGeometry.canonicalize(QuadGeometry.fromFlat(detection.corners)))
        )
        val updated = page.copy(
            processedName = processedName,
            processedWidth = outcome.width,
            processedHeight = outcome.height,
            corners = canonical,
            filterKey = FilterType.ENHANCE.key,
            updatedAt = System.currentTimeMillis(),
            isPrepared = true,
            aiConfidence = detection.confidence,
            isUsedAi = detection.isAiUsed && !detection.isFallback,
            isPoseCorrected = outcome.isPoseCorrected,
            renderVersion = ScanPage.CURRENT_RENDER_VERSION
        )
        withContext(Dispatchers.IO) { mRepository.updatePage(updated) }
        return updated
    }

    private data class BatchRender(val width: Int, val height: Int, val isPoseCorrected: Boolean)

    private data class BatchProgressInfo(
        val total: Int = 0,
        val currentIndex: Int = -1,
        val currentPageId: String? = null,
        val isProcessing: Boolean = true,
        val failedCount: Int = 0,
        val stage: PrepareStage = PrepareStage.IDLE,
        val fatalMessage: String? = null
    )

    companion object {

        private const val TAG = "BatchViewModel"

        fun factory(application: Application, pageIds: List<String>): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BatchViewModel(application, pageIds) as T
                }
            }
        }
    }
}
