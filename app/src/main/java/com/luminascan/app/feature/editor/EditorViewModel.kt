package com.luminascan.app.feature.editor

import android.app.Application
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
import com.luminascan.app.common.ScanPose
import com.luminascan.app.database.ScanPage
import com.luminascan.app.database.ScanRepository
import com.luminascan.app.database.toScanPose
import com.luminascan.app.ml.DocumentDetection
import com.luminascan.app.ml.DocumentDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 编辑页处理阶段。
 *
 * @author AI-Generated
 */
enum class PrepareStage {
    IDLE,
    LOADING_MODEL,
    DETECTING,
    WARPING,
    FINISHING
}

/**
 * 编辑页状态。
 *
 * @author AI-Generated
 */
data class EditorUiState(
    val page: ScanPage? = null,
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val fatalError: String? = null,
    val isPreparing: Boolean = false,
    val stage: PrepareStage = PrepareStage.IDLE,
    val isRendering: Boolean = false,
    val isCropPreviewLoading: Boolean = false,
    val isPreviewMode: Boolean = true,
    val selectedFilter: FilterType = FilterType.ENHANCE,
    val corners: List<Float> = QuadGeometry.toFlat(QuadGeometry.fullFrame()),
    val confidence: Float = 0f,
    val isAiUsed: Boolean = false,
    val isFallback: Boolean = false,
    val processedWidth: Int = 0,
    val processedHeight: Int = 0,
    val transientMessage: String? = null,
    val isTransientError: Boolean = false
)

/**
 * 编辑页状态管理：AI 识别、边框拖动、滤镜渲染与成片自动保存。
 *
 * @author AI-Generated
 */
class EditorViewModel(
    application: Application,
    private val mPageId: String
) : AndroidViewModel(application) {

    private val mRepository = ScanRepository.getInstance(application)
    private val mPrefs = AppPrefs(application)
    private val mUiState = MutableStateFlow(EditorUiState())
    private val mCropPreview = MutableStateFlow<Bitmap?>(null)
    private val mRenderMutex = Mutex()
    private var mRenderJob: Job? = null
    private var mDebounceJob: Job? = null
    private var mCropLoadJob: Job? = null
    private var mMessageJob: Job? = null
    private var mRenderGeneration = 0
    private var mHasPendingChanges = false

    val uiState: StateFlow<EditorUiState> = mUiState.asStateFlow()
    val cropPreview: StateFlow<Bitmap?> = mCropPreview.asStateFlow()

    init {
        loadPage()
    }

    fun setPreviewMode(isPreview: Boolean) {
        if (mUiState.value.isPreviewMode == isPreview) {
            return
        }
        mUiState.update { it.copy(isPreviewMode = isPreview) }
        if (!isPreview) {
            loadCropPreview()
        }
    }

    fun selectFilter(filter: FilterType) {
        val state = mUiState.value
        if (filter == state.selectedFilter || state.isLoading || state.isPreparing ||
            state.isMissing || state.fatalError != null
        ) {
            return
        }
        mDebounceJob?.cancel()
        mHasPendingChanges = false
        mUiState.update { it.copy(selectedFilter = filter) }
        requestRender(state.corners, filter, notifyAdjustment = false)
    }

    fun onCornersChanged(corners: List<Float>) {
        val state = mUiState.value
        if (state.isPreparing || state.isMissing || state.fatalError != null) {
            return
        }
        mHasPendingChanges = true
        mUiState.update { it.copy(corners = corners) }
        mDebounceJob?.cancel()
        mDebounceJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            if (mHasPendingChanges) {
                val current = mUiState.value
                requestRender(current.corners, current.selectedFilter, notifyAdjustment = false)
            }
        }
    }

    fun commitCrop() {
        val state = mUiState.value
        if (state.isPreparing || !mHasPendingChanges) {
            return
        }
        mDebounceJob?.cancel()
        requestRender(state.corners, state.selectedFilter, notifyAdjustment = true)
    }

    fun redetect() {
        val state = mUiState.value
        val page = state.page
        if (state.isPreparing || state.isRendering || state.isMissing || state.fatalError != null || page == null) {
            return
        }
        viewModelScope.launch {
            mUiState.update { it.copy(isRendering = true) }
            val app = getApplication<Application>()
            val cached = mCropPreview.value
            val bitmap = cached ?: withContext(Dispatchers.IO) {
                ImageStore.decodeOriented(
                    ImageStore.originalFile(app, page.originalName),
                    CROP_PREVIEW_DIM
                )
            }
            if (bitmap == null) {
                mUiState.update { it.copy(isRendering = false) }
                showMessage(str(R.string.editor_render_failed), isError = true)
                return@launch
            }
            val detection = DocumentDetector.detect(app, bitmap)
            if (cached == null && bitmap !== mCropPreview.value) {
                bitmap.recycle()
            }
            mUiState.update {
                it.copy(
                    corners = detection.corners,
                    confidence = detection.confidence,
                    isAiUsed = detection.isAiUsed,
                    isFallback = detection.isFallback,
                    isRendering = false
                )
            }
            requestRender(detection.corners, mUiState.value.selectedFilter, notifyAdjustment = false)
            if (detection.isFallback) {
                showMessage(str(R.string.editor_ai_fallback), isError = true)
            } else {
                showMessage(str(R.string.editor_redetected), isError = false)
            }
        }
    }

    /**
     * 等待最新一次成片保存完成后回调，用于返回首页前的收尾。
     */
    fun finish(onDone: () -> Unit) {
        mDebounceJob?.cancel()
        viewModelScope.launch {
            val state = mUiState.value
            if (!state.isPreparing && !state.isMissing && state.fatalError == null) {
                var safety = 0
                while (safety < 4) {
                    safety++
                    if (mHasPendingChanges) {
                        val current = mUiState.value
                        requestRender(current.corners, current.selectedFilter, notifyAdjustment = false)
                    }
                    val job = mRenderJob
                    if (job == null || !job.isActive) {
                        if (!mHasPendingChanges && mRenderJob === job) {
                            break
                        }
                        continue
                    }
                    job.join()
                    if (mRenderJob === job && !mHasPendingChanges) {
                        break
                    }
                }
            }
            onDone()
        }
    }

    private fun loadPage() {
        viewModelScope.launch {
            val page = mRepository.getPage(mPageId)
            if (page == null) {
                mUiState.update { it.copy(isLoading = false, isMissing = true) }
                return@launch
            }
            val corners = page.corners.takeIf { it.size == 8 } ?: QuadGeometry.toFlat(QuadGeometry.fullFrame())
            mUiState.update {
                it.copy(
                    page = page,
                    isLoading = false,
                    selectedFilter = FilterType.fromKey(page.filterKey),
                    corners = corners,
                    confidence = page.aiConfidence,
                    isAiUsed = page.isUsedAi,
                    isFallback = !page.isUsedAi,
                    processedWidth = page.processedWidth,
                    processedHeight = page.processedHeight
                )
            }
            if (!page.isPrepared) {
                prepareNewPage(page)
            } else {
                val processed = page.processedName?.let { ImageStore.processedFile(getApplication(), it) }
                if (processed == null || !processed.exists() || processed.length() <= 0L) {
                    requestRender(corners, FilterType.fromKey(page.filterKey), notifyAdjustment = false)
                }
            }
        }
    }

    private fun prepareNewPage(page: ScanPage) {
        mUiState.update {
            it.copy(
                isPreparing = true,
                stage = PrepareStage.LOADING_MODEL,
                isPreviewMode = true,
                selectedFilter = FilterType.ENHANCE,
                corners = QuadGeometry.toFlat(QuadGeometry.fullFrame()),
                confidence = 0f,
                isAiUsed = false,
                isFallback = false
            )
        }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val maxDim = ImageProcessor.maxProcessDim()
            val decoded = withContext(Dispatchers.IO) {
                ImageStore.decodeOriented(
                    ImageStore.originalFile(app, page.originalName),
                    maxDim
                )
            }
            if (decoded == null) {
                mUiState.update {
                    it.copy(
                        isPreparing = false,
                        stage = PrepareStage.IDLE,
                        fatalError = str(R.string.editor_missing)
                    )
                }
                return@launch
            }
            val detection: DocumentDetection
            if (mPrefs.isAutoCropEnabled()) {
                mUiState.update { it.copy(stage = PrepareStage.DETECTING) }
                detection = DocumentDetector.detect(app, decoded)
            } else {
                detection = DocumentDetector.fullFrameDetection(0f)
            }
            mUiState.update {
                it.copy(
                    stage = PrepareStage.WARPING,
                    corners = detection.corners,
                    confidence = detection.confidence,
                    isAiUsed = detection.isAiUsed,
                    isFallback = detection.isFallback
                )
            }
            val processedName = page.processedName ?: ImageStore.processedNameFor(page.id)
            val outcome = renderAndSave(
                decoded, detection.corners, FilterType.ENHANCE, processedName,
                page.toScanPose(), page.focalPx, maxDim
            )
            if (outcome == null) {
                mUiState.update {
                    it.copy(
                        isPreparing = false,
                        stage = PrepareStage.IDLE,
                        fatalError = str(R.string.editor_render_failed)
                    )
                }
                return@launch
            }
            mUiState.update { it.copy(stage = PrepareStage.FINISHING) }
            val canonical = canonicalCorners(detection.corners)
            val now = System.currentTimeMillis()
            val updated = page.copy(
                processedName = processedName,
                processedWidth = outcome.width,
                processedHeight = outcome.height,
                corners = canonical,
                filterKey = FilterType.ENHANCE.key,
                updatedAt = now,
                isPrepared = true,
                aiConfidence = detection.confidence,
                isUsedAi = detection.isAiUsed && !detection.isFallback,
                isPoseCorrected = outcome.isPoseCorrected,
                renderVersion = ScanPage.CURRENT_RENDER_VERSION
            )
            withContext(Dispatchers.IO) { mRepository.updatePage(updated) }
            mUiState.update {
                it.copy(
                    page = updated,
                    isPreparing = false,
                    stage = PrepareStage.IDLE,
                    isPreviewMode = true,
                    selectedFilter = FilterType.ENHANCE,
                    corners = canonical,
                    processedWidth = outcome.width,
                    processedHeight = outcome.height
                )
            }
            LogUtil.i(
                TAG,
                "成片已生成: ${outcome.width}x${outcome.height}, ai=${updated.isUsedAi}, source=${detection.source}"
            )
            if (detection.isFallback) {
                val message = if (mPrefs.isAutoCropEnabled()) {
                    str(R.string.editor_ai_fallback)
                } else {
                    str(R.string.editor_ai_disabled_tip)
                }
                showMessage(message, isError = false)
            } else {
                showMessage(str(R.string.editor_auto_done), isError = false)
            }
        }
    }

    private fun requestRender(
        corners: List<Float>,
        filter: FilterType,
        notifyAdjustment: Boolean
    ) {
        val snapshot = mUiState.value
        val page = snapshot.page ?: return
        if (snapshot.isPreparing || snapshot.isMissing || snapshot.fatalError != null) {
            return
        }
        val generation = ++mRenderGeneration
        mHasPendingChanges = false
        mRenderJob?.cancel()
        mUiState.update { it.copy(isRendering = true) }
        val app = getApplication<Application>()
        val maxDim = ImageProcessor.maxProcessDim()
        mRenderJob = viewModelScope.launch {
            try {
                val processedName = page.processedName ?: ImageStore.processedNameFor(page.id)
                val outcome = mRenderMutex.withLock {
                    val source = withContext(Dispatchers.IO) {
                        ImageStore.decodeOriented(
                            ImageStore.originalFile(app, page.originalName),
                            maxDim
                        )
                    } ?: throw IOException("原图读取失败: ${page.originalName}")
                    renderAndSave(source, corners, filter, processedName, page.toScanPose(), page.focalPx, maxDim)
                } ?: throw IOException("成片保存失败: $processedName")
                if (generation != mRenderGeneration) {
                    return@launch
                }
                val canonical = canonicalCorners(corners)
                val updated = page.copy(
                    processedName = processedName,
                    processedWidth = outcome.width,
                    processedHeight = outcome.height,
                    corners = canonical,
                    filterKey = filter.key,
                    updatedAt = System.currentTimeMillis(),
                    isPrepared = true,
                    isPoseCorrected = outcome.isPoseCorrected,
                    renderVersion = ScanPage.CURRENT_RENDER_VERSION
                )
                withContext(Dispatchers.IO) { mRepository.updatePage(updated) }
                if (generation == mRenderGeneration) {
                    mUiState.update {
                        it.copy(
                            page = updated,
                            corners = canonical,
                            processedWidth = outcome.width,
                            processedHeight = outcome.height,
                            isRendering = false
                        )
                    }
                    if (notifyAdjustment) {
                        showMessage(str(R.string.editor_crop_adjusted), isError = false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                handleRenderFailure(generation, e)
            } catch (e: SecurityException) {
                handleRenderFailure(generation, e)
            }
        }
    }

    private fun handleRenderFailure(generation: Int, throwable: Throwable) {
        LogUtil.e(TAG, "成片渲染失败", throwable)
        if (generation != mRenderGeneration) {
            return
        }
        mUiState.update { it.copy(isRendering = false) }
        showMessage(str(R.string.editor_render_failed), isError = true)
    }

    private suspend fun renderAndSave(
        source: Bitmap,
        cornersFlat: List<Float>,
        filter: FilterType,
        processedName: String,
        pose: ScanPose?,
        focalPx: Float,
        maxDim: Int
    ): RenderOutcome? {
        return withContext(Dispatchers.IO) {
            val app = getApplication<Application>()
            var cropped: Bitmap? = null
            try {
                val cropResult = ImageProcessor.cropPerspectiveWithPose(
                    source, cornersFlat, pose, focalPx, maxDim
                )
                cropped = cropResult.bitmap
                if (!source.isRecycled && source !== cropped) {
                    source.recycle()
                }
                ImageProcessor.applyFilterInPlace(cropped, filter)
                val target = ImageStore.processedFile(app, processedName)
                if (!ImageStore.saveJpeg(cropped, target, ImageProcessor.JPEG_QUALITY)) {
                    null
                } else {
                    RenderOutcome(cropped.width, cropped.height, cropResult.isPoseCorrected)
                }
            } catch (e: OutOfMemoryError) {
                LogUtil.e(TAG, "成片渲染内存不足", e)
                null
            } catch (e: IllegalArgumentException) {
                LogUtil.e(TAG, "成片渲染参数异常", e)
                null
            } catch (e: SecurityException) {
                LogUtil.e(TAG, "成片写入被拒绝", e)
                null
            } finally {
                if (cropped != null && !cropped.isRecycled) {
                    cropped.recycle()
                }
                if (!source.isRecycled) {
                    source.recycle()
                }
            }
        }
    }

    private fun loadCropPreview() {
        if (mCropPreview.value != null || mCropLoadJob?.isActive == true) {
            return
        }
        val page = mUiState.value.page ?: return
        mUiState.update { it.copy(isCropPreviewLoading = true) }
        mCropLoadJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val bitmap = withContext(Dispatchers.IO) {
                ImageStore.decodeOriented(
                    ImageStore.originalFile(app, page.originalName),
                    CROP_PREVIEW_DIM
                )
            }
            if (bitmap != null) {
                mCropPreview.value = bitmap
            }
            mUiState.update { it.copy(isCropPreviewLoading = false) }
        }
    }

    private fun showMessage(message: String, isError: Boolean) {
        mMessageJob?.cancel()
        mUiState.update { it.copy(transientMessage = message, isTransientError = isError) }
        mMessageJob = viewModelScope.launch {
            delay(MESSAGE_DURATION_MS)
            mUiState.update { it.copy(transientMessage = null, isTransientError = false) }
        }
    }

    private fun canonicalCorners(cornersFlat: List<Float>): List<Float> {
        return QuadGeometry.toFlat(
            QuadGeometry.clampToUnit(QuadGeometry.canonicalize(QuadGeometry.fromFlat(cornersFlat)))
        )
    }

    private fun str(resId: Int, vararg args: Any): String {
        return getApplication<Application>().getString(resId, *args)
    }

    private data class RenderOutcome(val width: Int, val height: Int, val isPoseCorrected: Boolean)

    override fun onCleared() {
        mDebounceJob?.cancel()
        mMessageJob?.cancel()
        mCropLoadJob?.cancel()
        super.onCleared()
    }

    companion object {

        private const val TAG = "EditorViewModel"
        private const val DEBOUNCE_MS = 480L
        private const val MESSAGE_DURATION_MS = 2400L
        private const val CROP_PREVIEW_DIM = 1440

        fun factory(application: Application, pageId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return EditorViewModel(application, pageId) as T
                }
            }
        }
    }
}
