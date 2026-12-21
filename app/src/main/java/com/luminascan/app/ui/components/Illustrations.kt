package com.luminascan.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentGold
import com.luminascan.app.ui.theme.Ink

/**
 * 首页主视觉：叠放的纸张与流动扫描光束。
 *
 * @author AI-Generated
 */
@Composable
fun HeroDocumentIllustration(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "hero_scan")
    val beam = transition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_beam"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sheetRadius = CornerRadius(w * 0.11f, w * 0.11f)

        drawOval(
            color = Color(0x26344C96),
            topLeft = Offset(w * 0.10f, h * 0.87f),
            size = Size(w * 0.80f, h * 0.075f)
        )

        rotate(degrees = -14f, pivot = Offset(w * 0.27f, h * 0.50f)) {
            val sheetW = w * 0.50f
            val sheetH = h * 0.62f
            val left = w * 0.27f - sheetW / 2f
            val top = h * 0.50f - sheetH / 2f
            drawRoundRect(
                color = Color(0x1F2E4B94),
                topLeft = Offset(left + w * 0.025f, top + h * 0.025f),
                size = Size(sheetW, sheetH),
                cornerRadius = sheetRadius
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.74f), Color(0xFFDCE8FF).copy(alpha = 0.58f)),
                    start = Offset(left, top),
                    end = Offset(left + sheetW, top + sheetH)
                ),
                topLeft = Offset(left, top),
                size = Size(sheetW, sheetH),
                cornerRadius = sheetRadius
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.72f),
                topLeft = Offset(left, top),
                size = Size(sheetW, sheetH),
                cornerRadius = sheetRadius,
                style = Stroke(width = w * 0.009f)
            )
            drawFakeLines(
                centerX = w * 0.27f,
                centerY = h * 0.50f,
                sheetW = sheetW,
                sheetH = sheetH,
                radius = sheetRadius,
                lineColor = AccentBlue.copy(alpha = 0.22f),
                alpha = 0.62f
            )
        }

        rotate(degrees = 12f, pivot = Offset(w * 0.73f, h * 0.45f)) {
            val sheetW = w * 0.48f
            val sheetH = h * 0.58f
            val left = w * 0.73f - sheetW / 2f
            val top = h * 0.45f - sheetH / 2f
            drawRoundRect(
                color = Color(0x1F2E4B94),
                topLeft = Offset(left + w * 0.022f, top + h * 0.022f),
                size = Size(sheetW, sheetH),
                cornerRadius = sheetRadius
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFD5E4FF), Color(0xFFF1F6FF)),
                    start = Offset(left, top),
                    end = Offset(left + sheetW, top + sheetH)
                ),
                topLeft = Offset(left, top),
                size = Size(sheetW, sheetH),
                cornerRadius = sheetRadius
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.78f),
                topLeft = Offset(left, top),
                size = Size(sheetW, sheetH),
                cornerRadius = sheetRadius,
                style = Stroke(width = w * 0.009f)
            )
            drawFakeLines(
                centerX = w * 0.73f,
                centerY = h * 0.45f,
                sheetW = sheetW,
                sheetH = sheetH,
                radius = sheetRadius,
                lineColor = AccentBlue.copy(alpha = 0.30f),
                alpha = 0.66f
            )
        }

        val frontCx = w * 0.44f
        val frontCy = h * 0.54f
        val frontW = w * 0.60f
        val frontH = h * 0.68f
        val frontRotation = -4f
        rotate(degrees = frontRotation, pivot = Offset(frontCx, frontCy)) {
            val left = frontCx - frontW / 2f
            val top = frontCy - frontH / 2f
            drawRoundRect(
                color = Color(0x30234AA8),
                topLeft = Offset(left + w * 0.028f, top + h * 0.03f),
                size = Size(frontW, frontH),
                cornerRadius = sheetRadius
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.98f), Color(0xFFEFF6FF).copy(alpha = 0.95f)),
                    start = Offset(left, top),
                    end = Offset(left + frontW, top + frontH)
                ),
                topLeft = Offset(left, top),
                size = Size(frontW, frontH),
                cornerRadius = sheetRadius
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, AccentCyan.copy(alpha = 0.35f)),
                    start = Offset(left, top),
                    end = Offset(left + frontW, top + frontH)
                ),
                topLeft = Offset(left, top),
                size = Size(frontW, frontH),
                cornerRadius = sheetRadius,
                style = Stroke(width = w * 0.011f)
            )

            val padX = frontW * 0.13f
            // 标题条
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(AccentBlue, Color(0xFF5A8DFF)),
                    startX = left + padX,
                    endX = left + padX + frontW * 0.46f
                ),
                topLeft = Offset(left + padX, top + frontH * 0.12f),
                size = Size(frontW * 0.46f, frontH * 0.035f),
                cornerRadius = CornerRadius(frontH * 0.018f, frontH * 0.018f)
            )
            // 正文行
            val lineTop = top + frontH * 0.22f
            val lineHeights = frontH * 0.018f
            val lineGap = frontH * 0.06f
            val lineWidths = listOf(0.72f, 0.55f, 0.66f, 0.36f)
            lineWidths.forEachIndexed { index, ratio ->
                drawRoundRect(
                    color = Ink.copy(alpha = if (index == 3) 0.10f else 0.15f),
                    topLeft = Offset(left + padX, lineTop + index * lineGap),
                    size = Size(frontW * ratio, lineHeights),
                    cornerRadius = CornerRadius(lineHeights / 2f, lineHeights / 2f)
                )
            }
            // 图片占位块
            val blockTop = top + frontH * 0.52f
            val blockH = frontH * 0.25f
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(AccentBlue.copy(alpha = 0.16f), AccentCyan.copy(alpha = 0.22f)),
                    start = Offset(left + padX, blockTop),
                    end = Offset(left + padX + frontW * 0.42f, blockTop + blockH)
                ),
                topLeft = Offset(left + padX, blockTop),
                size = Size(frontW * 0.42f, blockH),
                cornerRadius = CornerRadius(frontW * 0.05f, frontW * 0.05f)
            )
            drawCircle(
                color = AccentCyan.copy(alpha = 0.75f),
                radius = frontW * 0.045f,
                center = Offset(left + padX + frontW * 0.29f, blockTop + blockH * 0.30f)
            )
            drawRoundRect(
                color = AccentBlue.copy(alpha = 0.18f),
                topLeft = Offset(left + padX + frontW * 0.08f, blockTop + blockH * 0.62f),
                size = Size(frontW * 0.23f, blockH * 0.14f),
                cornerRadius = CornerRadius(blockH * 0.07f, blockH * 0.07f)
            )
            // 图片块右侧文字
            val rightX = left + padX + frontW * 0.50f
            val rightWidths = listOf(0.32f, 0.24f, 0.28f)
            rightWidths.forEachIndexed { index, ratio ->
                if (ratio > 0f) {
                    drawRoundRect(
                        color = Ink.copy(alpha = 0.13f),
                        topLeft = Offset(rightX, blockTop + frontH * 0.035f + index * frontH * 0.062f),
                        size = Size(frontW * ratio, lineHeights),
                        cornerRadius = CornerRadius(lineHeights / 2f, lineHeights / 2f)
                    )
                }
            }

            // 扫描光束
            val beamY = top + frontH * beam.value
            val beamLeft = left - frontW * 0.04f
            val beamWidth = frontW * 1.08f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, AccentCyan.copy(alpha = 0.26f), Color.Transparent),
                    startY = beamY - frontH * 0.075f,
                    endY = beamY + frontH * 0.075f
                ),
                topLeft = Offset(beamLeft, beamY - frontH * 0.075f),
                size = Size(beamWidth, frontH * 0.15f)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AccentCyan.copy(alpha = 0.85f),
                        Color.White,
                        AccentCyan.copy(alpha = 0.85f),
                        Color.Transparent
                    ),
                    startX = beamLeft,
                    endX = beamLeft + beamWidth
                ),
                topLeft = Offset(beamLeft, beamY - h * 0.003f),
                size = Size(beamWidth, h * 0.007f)
            )
        }

        // 顶部玻璃气泡
        val bubbleCenter = Offset(w * 0.90f, h * 0.12f)
        val bubbleRadius = w * 0.115f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color(0xFFBFEFFF).copy(alpha = 0.50f),
                    AccentCyan.copy(alpha = 0.10f)
                ),
                center = Offset(bubbleCenter.x - bubbleRadius * 0.25f, bubbleCenter.y - bubbleRadius * 0.3f),
                radius = bubbleRadius * 1.5f
            ),
            radius = bubbleRadius,
            center = bubbleCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.70f),
            radius = bubbleRadius * 0.18f,
            center = Offset(bubbleCenter.x - bubbleRadius * 0.35f, bubbleCenter.y - bubbleRadius * 0.38f)
        )

        drawSparkle(center = Offset(w * 0.10f, h * 0.17f), radius = w * 0.055f, color = AccentGold)
        drawSparkle(center = Offset(w * 0.90f, h * 0.42f), radius = w * 0.040f, color = Color.White.copy(alpha = 0.95f))
        drawSparkle(center = Offset(w * 0.16f, h * 0.80f), radius = w * 0.030f, color = AccentCyan.copy(alpha = 0.75f))
    }
}

private fun DrawScope.drawFakeLines(
    centerX: Float,
    centerY: Float,
    sheetW: Float,
    sheetH: Float,
    radius: CornerRadius,
    lineColor: Color,
    alpha: Float
) {
    val lineHeight = sheetH * 0.022f
    val startY = centerY - sheetH * 0.20f
    val widths = listOf(0.62f, 0.46f, 0.56f)
    widths.forEachIndexed { index, ratio ->
        drawRoundRect(
            color = lineColor.copy(alpha = alpha * 0.56f),
            topLeft = Offset(centerX - sheetW * 0.30f, startY + index * sheetH * 0.085f),
            size = Size(sheetW * ratio, lineHeight),
            cornerRadius = CornerRadius(radius.x, radius.x)
        )
    }
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + radius * 0.16f, center.y - radius * 0.16f, center.x + radius, center.y)
        quadraticTo(center.x + radius * 0.16f, center.y + radius * 0.16f, center.x, center.y + radius)
        quadraticTo(center.x - radius * 0.16f, center.y + radius * 0.16f, center.x - radius, center.y)
        quadraticTo(center.x - radius * 0.16f, center.y - radius * 0.16f, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}
