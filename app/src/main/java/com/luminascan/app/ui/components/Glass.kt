package com.luminascan.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentBlueBright
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentIndigo
import com.luminascan.app.ui.theme.GlassFillBottom
import com.luminascan.app.ui.theme.GlassFillTop
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary

/**
 * 液态玻璃表面容器。
 *
 * @author AI-Generated
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintAlpha: Float = 0.56f,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    var surfaceModifier = modifier.luminaGlass(shape, tintAlpha)
    if (onClick != null) {
        surfaceModifier = if (onLongClick != null) {
            surfaceModifier.combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                role = Role.Button
            )
        } else {
            surfaceModifier.clickable(role = Role.Button, onClick = onClick)
        }
    }
    Box(modifier = surfaceModifier, content = content)
}

/**
 * 液态玻璃卡片，内容纵向排列。
 *
 * @author AI-Generated
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tintAlpha: Float = 0.58f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var cardModifier = modifier.luminaGlass(shape, tintAlpha)
    if (onClick != null) {
        cardModifier = if (onLongClick != null) {
            cardModifier.combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                role = Role.Button
            )
        } else {
            cardModifier.clickable(role = Role.Button, onClick = onClick)
        }
    }
    Column(modifier = cardModifier.padding(contentPadding), content = content)
}

/**
 * 玻璃圆形图标按钮。
 *
 * @author AI-Generated
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Ink,
    size: Dp = 46.dp,
    tintAlpha: Float = 0.54f
) {
    GlassSurface(
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.42f),
        shape = CircleShape,
        tintAlpha = tintAlpha,
        onClick = if (enabled) onClick else null
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .align(Alignment.Center)
                .size(size * 0.45f)
        )
    }
}

/**
 * 玻璃胶囊按钮。
 *
 * @author AI-Generated
 */
@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color = Ink,
    tintAlpha: Float = 0.54f,
    height: Dp = 42.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    GlassSurface(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.42f),
        shape = RoundedCornerShape(50),
        tintAlpha = tintAlpha,
        onClick = if (enabled) onClick else null
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 品牌渐变主按钮。
 *
 * @author AI-Generated
 */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp)
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.46f)
            .shadow(
                elevation = if (enabled) 16.dp else 0.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x66246BFD),
                spotColor = Color(0x55246BFD)
            )
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(AccentBlue, AccentBlueBright, AccentIndigo)))
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                        endY = size.height * 0.6f
                    )
                )
            }
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 玻璃分段切换器。
 *
 * @author AI-Generated
 */
@Composable
fun SegmentedGlass(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(50),
        tintAlpha = 0.46f
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .then(
                            if (isSelected) {
                                Modifier.background(
                                    Brush.horizontalGradient(listOf(AccentBlue, AccentBlueBright))
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(role = Role.Tab) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isSelected) Color.White else InkSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * 玻璃滤镜选择卡片。
 *
 * @author AI-Generated
 */
@Composable
fun FilterGlassChip(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val titleStyle = MaterialTheme.typography.labelMedium.copy(
        color = if (isSelected) Color.White else InkSecondary,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
    )
    Box(
        modifier = modifier
            .height(68.dp)
            .shadow(
                elevation = if (isSelected) 12.dp else 0.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x66246BFD),
                spotColor = Color(0x55246BFD)
            )
            .clip(shape)
            .background(
                brush = if (isSelected) {
                    Brush.linearGradient(listOf(AccentBlue, AccentBlueBright))
                } else {
                    Brush.linearGradient(
                        listOf(
                            GlassFillTop.copy(alpha = 0.74f),
                            GlassFillTop.copy(alpha = 0.42f)
                        )
                    )
                }
            )
            .border(
                width = 1.dp,
                brush = if (isSelected) {
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.9f), AccentCyan.copy(alpha = 0.55f))
                    )
                } else {
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.30f))
                    )
                },
                shape = shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.72f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else Ink,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(text = label, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * 详情/统计小标签。
 *
 * @author AI-Generated
 */
@Composable
fun GlassTag(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = Ink,
    tintAlpha: Float = 0.42f
) {
    GlassSurface(
        modifier = modifier.height(30.dp),
        shape = RoundedCornerShape(50),
        tintAlpha = tintAlpha
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(color = tint),
                maxLines = 1
            )
        }
    }
}

/**
 * 列表中的操作行。
 *
 * @author AI-Generated
 */
@Composable
fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    iconTint: Color = AccentBlue,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(iconTint.copy(alpha = 0.16f), AccentCyan.copy(alpha = 0.12f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(color = Ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * 拦截弹窗卡片区域的点击，避免穿透到遮罩层。
 *
 * @author AI-Generated
 */
@Composable
fun Modifier.consumeTaps(): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return clickable(interactionSource = interactionSource, indication = null, onClick = {})
}

private fun Modifier.luminaGlass(shape: Shape, tintAlpha: Float): Modifier {
    return this
        .shadow(
            elevation = 22.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(0x2E4A7BFF),
            spotColor = Color(0x263B63E8)
        )
        .clip(shape)
        .drawBehind { drawGlassFill(tintAlpha) }
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.72f),
                    AccentCyan.copy(alpha = 0.24f)
                ),
                start = Offset.Zero,
                end = Offset.Infinite
            ),
            shape = shape
        )
}

private fun DrawScope.drawGlassFill(tintAlpha: Float) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                GlassFillTop.copy(alpha = (tintAlpha + 0.18f).coerceAtMost(0.96f)),
                GlassFillTop.copy(alpha = tintAlpha),
                GlassFillBottom.copy(alpha = tintAlpha * 0.80f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.56f),
                Color.White.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.10f, 0f),
            radius = size.width * 0.92f
        )
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(AccentBlue.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.96f, size.height * 0.96f),
            radius = size.width * 0.85f
        )
    )
    val lineY = 1.dp.toPx()
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.22f),
                Color.Transparent
            ),
            startX = size.width * 0.05f,
            endX = size.width * 0.72f
        ),
        start = Offset(size.width * 0.05f, lineY),
        end = Offset(size.width * 0.72f, lineY),
        strokeWidth = 1.dp.toPx()
    )
}
