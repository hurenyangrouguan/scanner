package com.luminascan.app.feature.batch

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminascan.app.R
import com.luminascan.app.ui.components.GlassIconButton
import com.luminascan.app.ui.components.GlassTag
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary

/**
 * 多页扫描页顶部栏。
 *
 * @author AI-Generated
 */
@Composable
fun BatchTopBar(state: BatchUiState, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            icon = Icons.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.common_back),
            onClick = onBack
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.batch_title),
                style = MaterialTheme.typography.titleLarge.copy(color = Ink, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = batchSubtitle(state),
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        GlassTag(
            text = stringResource(R.string.camera_mode_batch),
            icon = Icons.Rounded.AutoAwesome,
            tint = AccentBlue,
            tintAlpha = 0.60f
        )
    }
}

@Composable
private fun batchSubtitle(state: BatchUiState): String {
    if (state.isProcessing) {
        if (state.totalCount <= 0) {
            return stringResource(R.string.editor_preparing)
        }
        val index = (state.currentIndex.coerceAtLeast(0) + 1).coerceAtMost(state.totalCount)
        return stringResource(R.string.batch_subtitle_processing, index, state.totalCount)
    }
    return stringResource(R.string.batch_subtitle_ready, state.pages.size)
}
