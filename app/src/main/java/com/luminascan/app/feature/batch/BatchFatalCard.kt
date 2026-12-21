package com.luminascan.app.feature.batch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luminascan.app.R
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary

/**
 * 多页批次无有效页面时的提示卡片。
 *
 * @author AI-Generated
 */
@Composable
fun BatchFatalCard(message: String, onHome: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            tintAlpha = 0.72f,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(AccentBlue.copy(alpha = 0.16f), AccentCyan.copy(alpha = 0.14f)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = AccentBlue, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(message, style = MaterialTheme.typography.titleMedium.copy(color = Ink), textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.batch_empty_hint),
                    style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                GradientButton(
                    text = stringResource(R.string.batch_home),
                    icon = Icons.Rounded.ArrowBack,
                    onClick = onHome,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
