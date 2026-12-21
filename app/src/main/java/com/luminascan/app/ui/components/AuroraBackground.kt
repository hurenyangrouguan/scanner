package com.luminascan.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.luminascan.app.ui.theme.AuroraBottom
import com.luminascan.app.ui.theme.AuroraMid
import com.luminascan.app.ui.theme.AuroraTop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 流动极光背景，为液态玻璃提供柔和的折射底色。
 *
 * @author AI-Generated
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_phase"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(AuroraTop, AuroraMid, AuroraBottom)
                    )
                )
                val t = phase.value * 2f * PI.toFloat()
                val w = size.width
                val h = size.height
                val driftA = sin(t)
                val driftB = cos(t)
                drawOrb(
                    center = Offset(w * 0.02f + w * 0.10f * driftA, h * 0.06f + h * 0.025f * driftB),
                    radius = w * 0.82f,
                    color = Color(0xFF6BA6FF),
                    alpha = 0.55f
                )
                drawOrb(
                    center = Offset(w * 0.98f - w * 0.09f * driftB, h * 0.28f + h * 0.05f * driftA),
                    radius = w * 0.72f,
                    color = Color(0xFFB99BFF),
                    alpha = 0.48f
                )
                drawOrb(
                    center = Offset(w * 0.10f + w * 0.12f * driftB, h * 0.72f - h * 0.04f * driftA),
                    radius = w * 0.82f,
                    color = Color(0xFF6FE7DF),
                    alpha = 0.40f
                )
                drawOrb(
                    center = Offset(w * 0.96f + w * 0.04f * driftA, h * 0.94f - h * 0.03f * driftB),
                    radius = w * 0.66f,
                    color = Color(0xFFFFB79C),
                    alpha = 0.46f
                )
                drawOrb(
                    center = Offset(w * 0.48f, h * 0.42f + h * 0.04f * driftA),
                    radius = w * 0.62f,
                    color = Color.White,
                    alpha = 0.30f
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.20f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.12f)
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
            },
        content = content
    )
}

private fun DrawScope.drawOrb(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = alpha),
                color.copy(alpha = alpha * 0.45f),
                color.copy(alpha = 0f)
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}
