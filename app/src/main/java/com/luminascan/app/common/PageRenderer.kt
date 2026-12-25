package com.luminascan.app.common

import android.content.Context
import android.graphics.Bitmap
import com.luminascan.app.base.LogUtil
import com.luminascan.app.database.ScanPage
import com.luminascan.app.database.toScanPose

/**
 * 按原始照片与裁切参数生成成片并写回应用缓存目录。
 *
 * @author AI-Generated
 */
object PageRenderer {

    private const val TAG = "PageRenderer"

    fun render(context: Context, page: ScanPage): ScanPage? {
        val original = ImageStore.originalFile(context, page.originalName)
        val maxDim = ImageProcessor.maxProcessDim()
        val decoded = ImageStore.decodeOriented(original, maxDim)
        if (decoded == null) {
            LogUtil.e(TAG, "成片渲染失败，原图不可读: ${page.originalName}")
            return null
        }
        var corners = page.corners
        if (page.isUsedAi && page.renderVersion < ScanPage.CURRENT_RENDER_VERSION) {
            val snapped = EdgeSnapRefiner.refineBitmap(decoded, corners)
            if (snapped.isRefined) {
                corners = snapped.cornersFlat
                LogUtil.i(TAG, "旧页面补做边界吸附: id=${page.id}")
            }
        }
        val filter = FilterType.fromKey(page.filterKey)
        return try {
            renderDecoded(context, page, decoded, corners, filter, maxDim)
        } finally {
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }

    fun render(
        context: Context,
        page: ScanPage,
        cornersFlat: List<Float>,
        filter: FilterType
    ): ScanPage? {
        val original = ImageStore.originalFile(context, page.originalName)
        val maxDim = ImageProcessor.maxProcessDim()
        val decoded = ImageStore.decodeOriented(original, maxDim)
        if (decoded == null) {
            LogUtil.e(TAG, "成片渲染失败，原图不可读: ${page.originalName}")
            return null
        }
        return try {
            renderDecoded(context, page, decoded, cornersFlat, filter, maxDim)
        } finally {
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }

    private fun renderDecoded(
        context: Context,
        page: ScanPage,
        decoded: Bitmap,
        cornersFlat: List<Float>,
        filter: FilterType,
        maxDim: Int
    ): ScanPage? {
        var cropped: Bitmap? = null
        return try {
            val cropResult = ImageProcessor.cropPerspectiveWithPose(
                decoded, cornersFlat, page.toScanPose(), page.focalPx, maxDim
            )
            cropped = cropResult.bitmap
            if (cropped !== decoded && !decoded.isRecycled) {
                decoded.recycle()
            }
            ImageProcessor.applyFilterInPlace(cropped, filter)
            val processedName = page.processedName ?: ImageStore.processedNameFor(page.id)
            val target = ImageStore.processedFile(context, processedName)
            if (!ImageStore.saveJpeg(cropped, target, ImageProcessor.JPEG_QUALITY)) {
                return null
            }
            val canonicalCorners = QuadGeometry.toFlat(
                QuadGeometry.clampToUnit(QuadGeometry.canonicalize(QuadGeometry.fromFlat(cornersFlat)))
            )
            val now = System.currentTimeMillis()
            page.copy(
                processedName = processedName,
                processedWidth = cropped.width,
                processedHeight = cropped.height,
                corners = canonicalCorners,
                filterKey = filter.key,
                updatedAt = now,
                isPrepared = true,
                isPoseCorrected = cropResult.isPoseCorrected,
                renderVersion = ScanPage.CURRENT_RENDER_VERSION
            )
        } catch (e: OutOfMemoryError) {
            LogUtil.e(TAG, "成片渲染内存不足", e)
            null
        } catch (e: IllegalArgumentException) {
            LogUtil.e(TAG, "成片渲染参数异常", e)
            null
        } finally {
            if (cropped != null && !cropped.isRecycled) {
                cropped.recycle()
            }
        }
    }
}
