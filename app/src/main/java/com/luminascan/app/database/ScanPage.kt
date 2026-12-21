package com.luminascan.app.database

/**
 * 单页扫描记录。
 *
 * @param corners 归一化四角坐标 [x0, y0, x1, y1, x2, y2, x3, y3]，顺序为左上、右上、右下、左下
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
    val isUsedAi: Boolean
)
