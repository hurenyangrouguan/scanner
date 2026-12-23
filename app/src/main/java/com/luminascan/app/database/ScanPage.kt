package com.luminascan.app.database

import com.luminascan.app.common.ScanPose

/**
 * 单页扫描记录。
 *
 * @param corners 归一化四角坐标 [x0, y0, x1, y1, x2, y2, x3, y3]，顺序为左上、右上、右下、左下
 * @param poseTiltDeg 拍摄倾角，-1 表示无姿态数据
 * @param focalPx 拍摄时相机焦距（像素）
 * @param isPoseCorrected 成片是否应用了姿态校正
 * @author AI-Generated
 */
data class ScanPage(
    val id: String,
    val originalName: String,
    val processedName: String?,
    val originalWidth: Int,
    val originalHeight: Int,
    val processedWidth: Int,
    val processedHeight: Int,
    val corners: List<Float>,
    val filterKey: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPrepared: Boolean,
    val aiConfidence: Float,
    val isUsedAi: Boolean,
    val poseTiltDeg: Float = -1f,
    val poseRollDeg: Float = 0f,
    val poseUpX: Float = 0f,
    val poseUpY: Float = -1f,
    val focalPx: Float = 0f,
    val isPoseCorrected: Boolean = false,
    val renderVersion: Int = LEGACY_RENDER_VERSION
) {

    companion object {

        const val CURRENT_RENDER_VERSION = 2
        const val LEGACY_RENDER_VERSION = 1
    }
}

/**
 * 提取页面记录的拍摄姿态，无有效姿态时返回 null。
 */
fun ScanPage.toScanPose(): ScanPose? {
    if (poseTiltDeg < 0f || poseTiltDeg > 180f) {
        return null
    }
    return ScanPose(poseTiltDeg, poseRollDeg, poseUpX, poseUpY)
}
