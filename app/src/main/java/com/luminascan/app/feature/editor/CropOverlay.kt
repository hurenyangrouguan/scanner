package com.luminascan.app.feature.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentCyan
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 可拖动四角的裁切蒙层，始终与 Fit 显示的图片区域对齐。
 *
 * @author AI-Generated
 */
@Composable
fun CropOverlay(
    corners: List<Float>,
    imageWidth: Int,
    imageHeight: Int,
    contentDescription: String,
    onCornersChanged: (List<Float>) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestCorners by rememberUpdatedState(corners)
    val latestOnChanged by rememberUpdatedState(onCornersChanged)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val touchSlopPx = with(LocalDensity.current) { 46.dp.toPx() }
    var dragIndex by remember { mutableStateOf(-1) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(imageWidth, imageHeight, touchSlopPx) {
                detectDragGestures(
                    onDragStart = { position ->
                        val imageRect = fitImageRect(IntSize(size.width, size.height), imageWidth, imageHeight)
                        if (imageRect.width > 0f && imageRect.height > 0f) {
                            val current = latestCorners
                            val touchX = (position.x - imageRect.left) / imageRect.width
                            val touchY = (position.y - imageRect.top) / imageRect.height
                            var bestIndex = -1
                            var bestDistance = touchSlopPx
                            for (i in 0 until 4) {
                                val cx = current[i * 2] * imageRect.width + imageRect.left
                                val cy = current[i * 2 + 1] * imageRect.height + imageRect.top
                                val distance = hypot(position.x - cx, position.y - cy)
                                if (distance < bestDistance) {
                                    bestDistance = distance
                                    bestIndex = i
                                }
                            }
                            if (bestIndex >= 0) {
                                dragIndex = bestIndex
                                grabOffset = Offset(
                                    current[bestIndex * 2] - touchX,
                                    current[bestIndex * 2 + 1] - touchY
                                )
                            }
                        }
                    },
                    onDrag = { change, _ ->
                        val index = dragIndex
                        if (index >= 0) {
                            change.consume()
                            val imageRect = fitImageRect(IntSize(size.width, size.height), imageWidth, imageHeight)
                            if (imageRect.width > 0f && imageRect.height > 0f) {
                                val nx = (change.position.x - imageRect.left) / imageRect.width + grabOffset.x
                                val ny = (change.position.y - imageRect.top) / imageRect.height + grabOffset.y
                                val updated = latestCorners.toMutableList()
                                updated[index * 2] = nx.coerceIn(0f, 1f)
                                updated[index * 2 + 1] = ny.coerceIn(0f, 1f)
                                latestOnChanged(updated)
                            }
                        }
                    },
                    onDragEnd = {
                        if (dragIndex >= 0) {
                            dragIndex = -1
                            latestOnDragEnd()
                        }
                    },
                    onDragCancel = {
                        if (dragIndex >= 0) {
                            dragIndex = -1
                            latestOnDragEnd()
                        }
                    }
                )
            }
    ) {
        val imageRect = fitImageRect(IntSize(size.width.roundToInt(), size.height.roundToInt()), imageWidth, imageHeight)
        if (imageRect.width <= 0f || imageRect.height <= 0f) {
            return@Canvas
        }
        val current = corners
        if (current.size != 8) {
            return@Canvas
        }
        val points = List(4) { i ->
            Offset(
                imageRect.left + current[i * 2] * imageRect.width,
                imageRect.top + current[i * 2 + 1] * imageRect.height
            )
        }
        val polygon = Path().apply {
            moveTo(points[0].x, points[0].y)
            lineTo(points[1].x, points[1].y)
            lineTo(points[2].x, points[2].y)
            lineTo(points[3].x, points[3].y)
            close()
        }
        val dimPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addPath(polygon)
        }
        drawPath(dimPath, Color(0x99050B18))
        drawPath(polygon, Color.White.copy(alpha = 0.05f))

        val borderBrush = Brush.linearGradient(
            colors = listOf(Color.White, Color(0xFF93F3FF), Color.White),
            start = points[0],
            end = points[2]
        )
        drawPath(
            path = polygon,
            color = AccentCyan.copy(alpha = 0.35f),
            style = Stroke(
                width = 7.dp.toPx(),
                join = StrokeJoin.Round,
                cap = StrokeCap.Round
            )
        )
        drawPath(
            path = polygon,
            brush = borderBrush,
            style = Stroke(
                width = 2.4.dp.toPx(),
                join = StrokeJoin.Round,
                cap = StrokeCap.Round
            )
        )

        val activeIndex = dragIndex
        points.forEachIndexed { index, point ->
            val isActive = index == activeIndex
            val glowRadius = if (isActive) 27.dp.toPx() else 21.dp.toPx()
            drawCircle(
                color = AccentBlue.copy(alpha = if (isActive) 0.34f else 0.22f),
                radius = glowRadius,
                center = point
            )
            drawCircle(
                color = Color(0x40050B18),
                radius = 14.5.dp.toPx(),
                center = Offset(point.x, point.y + 2.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 13.5.dp.toPx(),
                center = point
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFBEE2FF)),
                    center = Offset(point.x - 3.dp.toPx(), point.y - 3.dp.toPx()),
                    radius = 12.dp.toPx()
                ),
                radius = 10.5.dp.toPx(),
                center = point
            )
            drawCircle(
                color = Color.White,
                radius = 11.5.dp.toPx(),
                center = point,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = if (isActive) AccentCyan else AccentBlue,
                radius = if (isActive) 5.dp.toPx() else 4.5.dp.toPx(),
                center = point
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 1.6.dp.toPx(),
                center = Offset(point.x - 1.6.dp.toPx(), point.y - 1.6.dp.toPx())
            )
        }
    }
}

private fun fitImageRect(container: IntSize, imageWidth: Int, imageHeight: Int): Rect {
    if (container.width <= 0 || container.height <= 0 || imageWidth <= 0 || imageHeight <= 0) {
        return Rect.Zero
    }
    val scale = min(
        container.width.toFloat() / imageWidth.toFloat(),
        container.height.toFloat() / imageHeight.toFloat()
    )
    val drawWidth = imageWidth * scale
    val drawHeight = imageHeight * scale
    val left = (container.width - drawWidth) / 2f
    val top = (container.height - drawHeight) / 2f
    return Rect(left, top, left + drawWidth, top + drawHeight)
}
