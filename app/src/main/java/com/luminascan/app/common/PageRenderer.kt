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
        return render(context, page, page.corners, FilterType.fromKey(page.filterKey))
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
        var cropped: Bitmap? = null
        return try {
            val cropResult = ImageProcessor.cropPerspectiveWithPose(
                decoded, cornersFlat, page.toScanPose(), page.focalPx, maxDim
            )
            cropped = cropResult.bitmap
            if (cropped !== decoded) {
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
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }
}
