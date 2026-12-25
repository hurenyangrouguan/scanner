package com.luminascan.app.feature.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.AppPrefs
import com.luminascan.app.common.FilterType
import com.luminascan.app.common.ImageProcessor
import com.luminascan.app.common.ImageStore
import com.luminascan.app.common.PageRenderer
import com.luminascan.app.database.ScanPage
import com.luminascan.app.database.ScanRepository
import com.luminascan.app.ml.DocumentDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * 导出格式。
 *
 * @author AI-Generated
 */
enum class ExportFormat(val key: String, val extension: String, val mimeType: String) {

    PDF("pdf", "pdf", "application/pdf"),
    IMAGES("images", "jpg", "image/jpeg")
}

/**
 * 导出结果。
 *
 * @author AI-Generated
 */
sealed interface ExportOutcome {

    data class Success(val paths: List<String>) : ExportOutcome

    data class Failure(val message: String) : ExportOutcome
}

/**
 * 将扫描页导出为 A4 PDF 或逐页 JPG，统一写入 Download/scanner。
 *
 * @author AI-Generated
 */
object ExportManager {

    const val EXPORT_FOLDER_LABEL = "Download/scanner"
    private const val TAG = "ExportManager"
    private const val PDF_PAGE_WIDTH = 595
    private const val PDF_PAGE_HEIGHT = 842
    private const val PDF_MARGIN = 18f
    private const val JPEG_COPY_BUFFER = 32 * 1024
    private const val IMAGE_FORMAT = "图片导出失败"

    suspend fun export(context: Context, pages: List<ScanPage>, format: ExportFormat): ExportOutcome {
        if (pages.isEmpty()) {
            return ExportOutcome.Failure("没有可导出的扫描件")
        }
        return withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val prepared = ArrayList<ScanPage>(pages.size)
            for (page in pages.sortedBy { it.createdAt }) {
                val processed = page.processedName?.let { ImageStore.processedFile(appContext, it) }
                val isReady = page.isPrepared &&
                    page.renderVersion >= ScanPage.CURRENT_RENDER_VERSION &&
                    processed != null && processed.exists() && processed.length() > 0
                if (isReady) {
                    prepared.add(page)
                } else {
                    val rendered = preparePage(appContext, page)
                    if (rendered == null) {
                        return@withContext ExportOutcome.Failure("第 ${prepared.size + 1} 页成片生成失败")
                    }
                    ScanRepository.getInstance(appContext).updatePage(rendered)
                    prepared.add(rendered)
                }
            }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            when (format) {
                ExportFormat.PDF -> exportPdf(appContext, prepared, timestamp)
                ExportFormat.IMAGES -> exportImages(appContext, prepared, timestamp)
            }
        }
    }

    private suspend fun preparePage(context: Context, page: ScanPage): ScanPage? {
        if (page.renderVersion >= ScanPage.CURRENT_RENDER_VERSION) {
            return PageRenderer.render(context, page)
        }
        if (!AppPrefs(context).isAutoCropEnabled()) {
            return PageRenderer.render(context, page)
        }
        val original = ImageStore.originalFile(context, page.originalName)
        val decoded = ImageStore.decodeOriented(original, ImageProcessor.maxProcessDim())
            ?: return PageRenderer.render(context, page)
        val detection = try {
            DocumentDetector.detect(context, decoded)
        } finally {
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
        val base = page.copy(
            corners = detection.corners,
            aiConfidence = detection.confidence,
            isUsedAi = detection.isAiUsed && !detection.isFallback
        )
        return PageRenderer.render(
            context,
            base,
            detection.corners,
            FilterType.fromKey(page.filterKey)
        )
    }

    private fun exportPdf(context: Context, pages: List<ScanPage>, timestamp: String): ExportOutcome {
        val name = "LuminaScan_$timestamp.pdf"
        var destination: Destination? = null
        var document: PdfDocument? = null
        return try {
            destination = openDestination(context, name, ExportFormat.PDF.mimeType)
            document = PdfDocument()
            pages.forEachIndexed { index, page ->
                val bitmap = decodeProcessed(context, page)
                    ?: throw IOException("第 ${index + 1} 页成片读取失败")
                try {
                    drawPdfPage(document, bitmap, index + 1)
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            }
            document.writeTo(destination.stream)
            destination.stream.flush()
            finishDestination(context, destination)
            ExportOutcome.Success(listOf(destination.displayPath))
        } catch (e: IOException) {
            LogUtil.e(TAG, "PDF 导出失败", e)
            abortDestination(context, destination)
            ExportOutcome.Failure(e.message ?: "PDF 写入失败")
        } catch (e: SecurityException) {
            LogUtil.e(TAG, "PDF 导出无权限", e)
            abortDestination(context, destination)
            ExportOutcome.Failure(e.message ?: "没有写入 Download/scanner 的权限")
        } catch (e: IllegalStateException) {
            LogUtil.e(TAG, "PDF 生成状态异常", e)
            abortDestination(context, destination)
            ExportOutcome.Failure(e.message ?: "PDF 生成失败")
        } catch (e: OutOfMemoryError) {
            LogUtil.e(TAG, "PDF 导出内存不足", e)
            abortDestination(context, destination)
            ExportOutcome.Failure("内存不足，请减少单次导出的页数")
        } finally {
            document?.close()
        }
    }

    private fun drawPdfPage(document: PdfDocument, bitmap: Bitmap, pageNumber: Int) {
        val pageInfo = PdfDocument.PageInfo.Builder(PDF_PAGE_WIDTH, PDF_PAGE_HEIGHT, pageNumber).create()
        val pdfPage = document.startPage(pageInfo)
        try {
            val canvas = pdfPage.canvas
            canvas.drawColor(Color.WHITE)
            val availableWidth = PDF_PAGE_WIDTH - PDF_MARGIN * 2
            val availableHeight = PDF_PAGE_HEIGHT - PDF_MARGIN * 2
            val scale = min(availableWidth / bitmap.width, availableHeight / bitmap.height)
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = (PDF_PAGE_WIDTH - drawWidth) / 2f
            val top = (PDF_PAGE_HEIGHT - drawHeight) / 2f
            val destination = RectF(left, top, left + drawWidth, top + drawHeight)
            canvas.drawBitmap(bitmap, null, destination, Paint(Paint.FILTER_BITMAP_FLAG))
        } finally {
            document.finishPage(pdfPage)
        }
    }

    private fun exportImages(context: Context, pages: List<ScanPage>, timestamp: String): ExportOutcome {
        val paths = ArrayList<String>(pages.size)
        for ((index, page) in pages.withIndex()) {
            val suffix = if (pages.size > 1) "_${(index + 1).toString().padStart(2, '0')}" else ""
            val name = "LuminaScan_${timestamp}${suffix}.jpg"
            val processed = page.processedName?.let { ImageStore.processedFile(context, it) }
            if (processed == null || !processed.exists()) {
                return ExportOutcome.Failure("第 ${index + 1} 页成片文件不存在")
            }
            var destination: Destination? = null
            try {
                destination = openDestination(context, name, ExportFormat.IMAGES.mimeType)
                processed.inputStream().use { input ->
                    val output = destination.stream
                    val buffer = ByteArray(JPEG_COPY_BUFFER)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) {
                            break
                        }
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
                finishDestination(context, destination)
                paths.add(destination.displayPath)
            } catch (e: IOException) {
                LogUtil.e(TAG, "图片导出失败: $name", e)
                abortDestination(context, destination)
                return ExportOutcome.Failure("${IMAGE_FORMAT}：${e.message ?: "IO 错误"}")
            } catch (e: SecurityException) {
                LogUtil.e(TAG, "图片导出无权限", e)
                abortDestination(context, destination)
                return ExportOutcome.Failure(e.message ?: "没有写入 Download/scanner 的权限")
            } catch (e: IllegalStateException) {
                LogUtil.e(TAG, "图片导出状态异常", e)
                abortDestination(context, destination)
                return ExportOutcome.Failure(e.message ?: IMAGE_FORMAT)
            }
        }
        return ExportOutcome.Success(paths)
    }

    private fun decodeProcessed(context: Context, page: ScanPage): Bitmap? {
        val file = page.processedName?.let { ImageStore.processedFile(context, it) } ?: return null
        if (!file.exists()) {
            return null
        }
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    private fun openDestination(context: Context, name: String, mimeType: String): Destination {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + File.separator + "scanner")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法在 Download/scanner 创建文件")
            val stream = resolver.openOutputStream(uri)
                ?: throw IOException("无法打开导出文件输出流")
            return Destination(
                displayPath = "$EXPORT_FOLDER_LABEL/$name",
                uri = uri,
                file = null,
                stream = stream
            )
        }
        if (Environment.getExternalStorageState() != Environment.MEDIA_MOUNTED) {
            throw IOException("外部存储不可用")
        }
        @Suppress("DEPRECATION")
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val folder = File(downloads, "scanner")
        if (!folder.exists() && !folder.mkdirs() && !folder.isDirectory) {
            throw IOException("无法创建 Download/scanner 文件夹")
        }
        val baseName = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.', "bin")
        var target = File(folder, name)
        var suffix = 1
        while (target.exists()) {
            target = File(folder, "${baseName}_$suffix.$extension")
            suffix++
        }
        return Destination(
            displayPath = target.absolutePath,
            uri = null,
            file = target,
            stream = FileOutputStream(target)
        )
    }

    private fun finishDestination(context: Context, destination: Destination) {
        try {
            destination.stream.close()
        } catch (e: IOException) {
            LogUtil.w(TAG, "关闭导出流失败: ${e.message}")
        }
        if (destination.uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            try {
                context.contentResolver.update(destination.uri, values, null, null)
            } catch (e: SecurityException) {
                LogUtil.e(TAG, "发布导出文件失败", e)
            }
        }
    }

    private fun abortDestination(context: Context, destination: Destination?) {
        if (destination == null) {
            return
        }
        try {
            destination.stream.close()
        } catch (e: IOException) {
            LogUtil.w(TAG, "关闭失败导出流异常: ${e.message}")
        }
        if (destination.uri != null) {
            try {
                context.contentResolver.delete(destination.uri, null, null)
            } catch (e: SecurityException) {
                LogUtil.w(TAG, "清理失败导出记录被拒绝: ${e.message}")
            }
        } else if (destination.file != null && destination.file.exists()) {
            ImageStore.deleteQuietly(destination.file)
        }
    }

    private class Destination(
        val displayPath: String,
        val uri: Uri?,
        val file: File?,
        val stream: OutputStream
    )
}
