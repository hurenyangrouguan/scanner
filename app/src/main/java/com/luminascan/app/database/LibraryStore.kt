package com.luminascan.app.database

import android.content.Context
import com.luminascan.app.base.LogUtil
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 图库索引的本地 JSON 持久化。
 *
 * @author AI-Generated
 */
class LibraryStore(context: Context) {

    private val mAppContext = context.applicationContext

    private val mIndexFile: File
        get() = File(mAppContext.filesDir, INDEX_DIR + File.separator + INDEX_FILE)

    @Synchronized
    fun load(): List<ScanPage> {
        val file = mIndexFile
        if (!file.exists()) {
            return emptyList()
        }
        return try {
            parse(file.readText(Charsets.UTF_8))
        } catch (e: IOException) {
            LogUtil.e(TAG, "读取图库索引失败", e)
            emptyList()
        } catch (e: JSONException) {
            LogUtil.e(TAG, "解析图库索引失败", e)
            emptyList()
        }
    }

    @Synchronized
    fun save(pages: List<ScanPage>): Boolean {
        val file = mIndexFile
        val parent = file.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            LogUtil.e(TAG, "创建索引目录失败: ${parent.absolutePath}")
            return false
        }
        val tmp = File(file.parentFile, "$INDEX_FILE.tmp")
        return try {
            val bytes = encode(pages).toByteArray(Charsets.UTF_8)
            FileOutputStream(tmp).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            if (!tmp.renameTo(file)) {
                FileOutputStream(file).use { output -> output.write(bytes) }
                if (!tmp.delete()) {
                    LogUtil.w(TAG, "临时索引文件清理失败")
                }
            }
            true
        } catch (e: IOException) {
            LogUtil.e(TAG, "写入图库索引失败", e)
            if (tmp.exists()) {
                tmp.delete()
            }
            false
        }
    }

    private fun encode(pages: List<ScanPage>): String {
        val root = JSONObject()
        root.put("version", INDEX_VERSION)
        val array = JSONArray()
        pages.forEach { page ->
            val item = JSONObject()
            item.put("id", page.id)
            item.put("originalName", page.originalName)
            item.put("processedName", page.processedName ?: JSONObject.NULL)
            item.put("originalWidth", page.originalWidth)
            item.put("originalHeight", page.originalHeight)
            item.put("processedWidth", page.processedWidth)
            item.put("processedHeight", page.processedHeight)
            val corners = JSONArray()
            page.corners.forEach { corners.put(it.toDouble()) }
            item.put("corners", corners)
            item.put("filterKey", page.filterKey)
            item.put("createdAt", page.createdAt)
            item.put("updatedAt", page.updatedAt)
            item.put("isPrepared", page.isPrepared)
            item.put("aiConfidence", page.aiConfidence.toDouble())
            item.put("isUsedAi", page.isUsedAi)
            item.put("poseTiltDeg", page.poseTiltDeg.toDouble())
            item.put("poseRollDeg", page.poseRollDeg.toDouble())
            item.put("poseUpX", page.poseUpX.toDouble())
            item.put("poseUpY", page.poseUpY.toDouble())
            item.put("focalPx", page.focalPx.toDouble())
            item.put("isPoseCorrected", page.isPoseCorrected)
            item.put("renderVersion", page.renderVersion)
            array.put(item)
        }
        root.put("pages", array)
        return root.toString()
    }

    private fun parse(text: String): List<ScanPage> {
        val root = JSONObject(text)
        val array = root.optJSONArray("pages") ?: return emptyList()
        val pages = ArrayList<ScanPage>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val cornersArray = item.optJSONArray("corners")
            val corners = ArrayList<Float>(8)
            if (cornersArray != null) {
                for (j in 0 until cornersArray.length()) {
                    corners.add(cornersArray.optDouble(j, 0.0).toFloat())
                }
            }
            pages.add(
                ScanPage(
                    id = item.optString("id"),
                    originalName = item.optString("originalName"),
                    processedName = if (item.isNull("processedName")) null else item.optString("processedName"),
                    originalWidth = item.optInt("originalWidth"),
                    originalHeight = item.optInt("originalHeight"),
                    processedWidth = item.optInt("processedWidth"),
                    processedHeight = item.optInt("processedHeight"),
                    corners = corners,
                    filterKey = item.optString("filterKey", "enhance"),
                    createdAt = item.optLong("createdAt"),
                    updatedAt = item.optLong("updatedAt"),
                    isPrepared = item.optBoolean("isPrepared"),
                    aiConfidence = item.optDouble("aiConfidence", 0.0).toFloat(),
                    isUsedAi = item.optBoolean("isUsedAi"),
                    poseTiltDeg = item.optDouble("poseTiltDeg", -1.0).toFloat(),
                    poseRollDeg = item.optDouble("poseRollDeg", 0.0).toFloat(),
                    poseUpX = item.optDouble("poseUpX", 0.0).toFloat(),
                    poseUpY = item.optDouble("poseUpY", -1.0).toFloat(),
                    focalPx = item.optDouble("focalPx", 0.0).toFloat(),
                    isPoseCorrected = item.optBoolean("isPoseCorrected", false),
                    renderVersion = item.optInt("renderVersion", ScanPage.LEGACY_RENDER_VERSION)
                )
            )
        }
        return pages
    }

    companion object {

        private const val TAG = "LibraryStore"
        private const val INDEX_DIR = "library"
        private const val INDEX_FILE = "index.json"
        private const val INDEX_VERSION = 2
    }
}
