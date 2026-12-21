package com.luminascan.app.feature.batch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminascan.app.R
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.components.GlassPillButton
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary

/**
 * 多页扫描底部操作面板。
 *
 * @author AI-Generated
 */
@Composable
fun BatchBottomPanel(
    state: BatchUiState,
    readyCount: Int,
    onHome: () -> Unit,
    onExport: () -> Unit
) {
    val isBusy = state.isProcessing
    val canExport = !isBusy && readyCount > 0
    val total = state.totalCount.coerceAtLeast(1)
    val index = (state.currentIndex.coerceAtLeast(0) + 1).coerceAtMost(total)
    val titleRes = when {
        isBusy -> R.string.batch_generating
        readyCount > 0 -> R.string.batch_ready_title
        else -> R.string.batch_no_export
    }
    val descText = if (isBusy) {
        stringResource(R.string.batch_subtitle_processing, index, total)
    } else {
        stringResource(R.string.batch_ready_desc)
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        shape = RoundedCornerShape(30.dp),
        tintAlpha = 0.68f,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(AccentBlue, AccentCyan))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleSmall.copy(color = Ink, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = descText,
                    style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPillButton(
                text = stringResource(R.string.batch_home),
                icon = Icons.Rounded.ArrowBack,
                onClick = onHome,
                modifier = Modifier.weight(1f).height(52.dp),
                tintAlpha = 0.72f,
                contentPadding = PaddingValues(horizontal = 8.dp)
            )
            GradientButton(
                text = stringResource(R.string.batch_export, readyCount),
                icon = Icons.Rounded.FileDownload,
                onClick = onExport,
                enabled = canExport,
                modifier = Modifier.weight(1f),
                height = 52.dp,
                contentPadding = PaddingValues(horizontal = 8.dp)
            )
        }
    }
}
