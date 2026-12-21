package com.luminascan.app.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Environment
import androidx.exifinterface.media.ExifInterface
import com.luminascan.app.base.LogUtil
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 应用专属目录与位图编解码工具。
 *
 * @author AI-Generated
 */
object ImageStore {

    private const val TAG = "ImageStore"
    private const val APP_DIR = "LuminaScan"
    private const val ORIGINALS_DIR = "originals"
    private const val SCANS_DIR = "scans"
    private const val JPEG_EXT = ".jpg"

    fun originalsDir(context: Context): File {
        return ensureDir(File(ensurePictureBase(context), "$APP_DIR/$ORIGINALS_DIR"))
    }

    fun processedDir(context: Context): File {
        return ensureDir(File(ensurePictureBase(context), "$APP_DIR/$SCANS_DIR"))
    }

    fun originalFile(context: Context, name: String): File = File(originalsDir(context), name)

    fun processedFile(context: Context, name: String): File = File(processedDir(context), name)

    fun originalNameFor(id: String): String = "$id$JPEG_EXT"

    fun processedNameFor(id: String): String = "$id$JPEG_EXT"

    fun originalsDirLabel(context: Context): String = originalsDir(context).absolutePath

    fun processedDirLabel(context: Context): String = processedDir(context).absolutePath

    fun externalBaseLabel(context: Context): String {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        return if (base != null) {
            "Android/data/${context.packageName}/files/Pictures/$APP_DIR"
        } else {
            "files/pictures/$APP_DIR"
        }
    }

    fun deleteQuietly(file: File?) {
        if (file == null || !file.exists()) {
            return
        }
        try {
            if (!file.delete()) {
                LogUtil.w(TAG, "文件删除失败: ${file.name}")
            }
        } catch (e: SecurityException) {
            LogUtil.w(TAG, "文件删除被拒绝: ${e.message}")
        }
    }

    fun orientedDimensions(file: File): ImageSize? {
        if (!file.exists()) {
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }
        val orientation = readOrientation(file)
        return if (swapsSides(orientation)) {
            ImageSize(bounds.outHeight, bounds.outWidth)
        } else {
            ImageSize(bounds.outWidth, bounds.outHeight)
        }
    }

    /**
     * 解码并按 EXIF 方向校正，长边不超过 maxDim。
     */
    fun decodeOriented(file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) {
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawWidth = bounds.outWidth
        val rawHeight = bounds.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            return null
        }
        val orientation = readOrientation(file)
        var sample = 1
        while (maxOf(rawWidth, rawHeight) / sample > maxDim) {
            sample *= 2
        }
        var attempt = 0
        while (attempt < 3) {
            try {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeFile(file.absolutePath, options)
                if (decoded == null) {
                    LogUtil.e(TAG, "位图解码失败: ${file.name}")
                    return null
                }
                return applyExifOrientation(decoded, orientation)
            } catch (e: OutOfMemoryError) {
                LogUtil.w(TAG, "解码内存不足，降低采样: sample=$sample")
                sample *= 2
                attempt++
            }
        }
        return null
    }

    fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) {
            return src
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return src
        }
        return try {
            val transformed = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (transformed !== src) {
                src.recycle()
            }
            transformed
        } catch (e: IllegalArgumentException) {
            LogUtil.e(TAG, "应用 EXIF 方向失败", e)
            src
        } catch (e: OutOfMemoryError) {
            LogUtil.e(TAG, "应用 EXIF 方向时内存不足", e)
            src
        }
    }

    fun saveJpeg(bitmap: Bitmap, target: File, quality: Int): Boolean {
        val parent = target.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            LogUtil.e(TAG, "创建目录失败: ${parent.absolutePath}")
            return false
        }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        return try {
            FileOutputStream(tmp).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    LogUtil.e(TAG, "JPEG 压缩失败: ${target.name}")
                    return false
                }
                output.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                FileOutputStream(target).use { output -> output.write(tmp.readBytes()) }
                if (!tmp.delete()) {
                    LogUtil.w(TAG, "临时图片清理失败: ${tmp.name}")
                }
            }
            true
        } catch (e: IOException) {
            LogUtil.e(TAG, "保存 JPEG 失败: ${target.name}", e)
            if (tmp.exists()) {
                tmp.delete()
            }
            false
        }
    }

    private fun ensurePictureBase(context: Context): File {
        val external = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        return external ?: File(context.filesDir, "pictures")
    }

    private fun ensureDir(dir: File): File {
        if (!dir.exists()) {
            if (!dir.mkdirs() && !dir.isDirectory) {
                LogUtil.e(TAG, "创建应用目录失败: ${dir.absolutePath}")
            }
        }
        return dir
    }

    private fun readOrientation(file: File): Int {
        return try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: IOException) {
            LogUtil.w(TAG, "读取 EXIF 失败: ${e.message}")
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun swapsSides(orientation: Int): Boolean {
        return orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE
    }
}
