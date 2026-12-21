package com.luminascan.app.feature.batch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminascan.app.R
import com.luminascan.app.feature.editor.PrepareStage
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentViolet
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary

/**
 * 多页批次 AI 处理进度卡片。
 *
 * @author AI-Generated
 */
@Composable
fun BatchProgressCard(state: BatchUiState, modifier: Modifier = Modifier) {
    val total = state.totalCount.coerceAtLeast(1)
    val index = (state.currentIndex.coerceAtLeast(0) + 1).coerceAtMost(total)
    val fraction = ((state.currentIndex.coerceAtLeast(0) + 1).toFloat() / total).coerceIn(0.06f, 1f)
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tintAlpha = 0.62f,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .shadow(12.dp, RoundedCornerShape(14.dp), clip = false, ambientColor = Color(0x66246BFD))
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(AccentBlue, AccentViolet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.batch_processing_title),
                        style = MaterialTheme.typography.titleSmall.copy(color = Ink, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(R.string.batch_processing_count, index, total),
                        style = MaterialTheme.typography.labelMedium.copy(color = AccentBlue, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Ink.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(AccentBlue, AccentCyan)))
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(stageTextRes(state.stage)),
                    style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal fun stageTextRes(stage: PrepareStage): Int {
    return when (stage) {
        PrepareStage.LOADING_MODEL -> R.string.editor_preparing_model
        PrepareStage.DETECTING -> R.string.editor_preparing_detect
        PrepareStage.WARPING -> R.string.editor_preparing_warp
        PrepareStage.FINISHING -> R.string.editor_preparing_done
        PrepareStage.IDLE -> R.string.editor_preparing
    }
}
