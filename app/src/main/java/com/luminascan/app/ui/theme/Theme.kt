package com.luminascan.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * 屏幕尺寸与间距令牌。
 *
 * @author AI-Generated
 */
object UiTokens {

    val screenPadding = 20.dp
    val cardRadius = 28.dp
    val heroRadius = 32.dp
    val tileRadius = 24.dp
    val innerRadius = 18.dp
    val buttonHeight = 54.dp
}

private val LuminaColors = lightColorScheme(
    primary = AccentBlue,
    onPrimary = GlassFillTop,
    primaryContainer = GlassTintBlue,
    onPrimaryContainer = Ink,
    secondary = AccentCyan,
    onSecondary = Ink,
    background = AuroraTop,
    onBackground = Ink,
    surface = GlassFillTop,
    onSurface = Ink,
    surfaceVariant = GlassTintBlue,
    onSurfaceVariant = InkSecondary,
    outline = InkTertiary,
    error = Danger,
    onError = GlassFillTop
)

private val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Lumina 应用主题。
 *
 * @author AI-Generated
 */
@Composable
fun LuminaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LuminaColors,
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content
    )
}
