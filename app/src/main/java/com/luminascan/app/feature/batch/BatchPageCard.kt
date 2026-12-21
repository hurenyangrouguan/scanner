package com.luminascan.app.feature.batch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminascan.app.R
import com.luminascan.app.common.ImageStore
import com.luminascan.app.database.ScanPage
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.CardPreviewBg
import com.luminascan.app.ui.theme.CardPreviewBgEnd
import com.luminascan.app.ui.theme.InkSecondary
import com.luminascan.app.ui.theme.InkTertiary

/**
 * 多页批次中的单页卡片。
 *
 * @author AI-Generated
 */
@Composable
fun BatchPageCard(
    page: ScanPage,
    pageNumber: Int,
    isCurrent: Boolean,
    isPrepared: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(page.processedName, page.updatedAt) {
        page.processedName?.let { ImageStore.processedFile(context, it) }?.takeIf { it.exists() }
    }
    val request = remember(file, page.updatedAt) {
        file?.let {
            ImageRequest.Builder(context).data(it)
                .memoryCacheKey("${it.absolutePath}:${it.lastModified()}:${page.updatedAt}")
                .crossfade(false).build()
        }
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tintAlpha = 0.56f,
        contentPadding = PaddingValues(7.dp),
        onClick = if (isPrepared) onClick else null
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(0.74f)) {
            Box(
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(CardPreviewBg, CardPreviewBgEnd))),
                contentAlignment = Alignment.Center
            ) {
                if (isPrepared && request != null) {
                    AsyncImage(
                        model = request,
                        contentDescription = stringResource(R.string.batch_page_label, pageNumber),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(5.dp)
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(Color(0x0F0A1124), Color.Transparent, Color(0xB30A1124))
                            )
                        )
                    )
                    Text(
                        text = stringResource(R.string.batch_page_tap),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color.White.copy(alpha = 0.88f), fontSize = 10.5.sp
                        ),
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 11.dp, bottom = 10.dp)
                    )
                } else if (isCurrent) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AccentBlue, strokeWidth = 2.8.dp, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.batch_page_processing),
                            style = MaterialTheme.typography.labelMedium.copy(color = InkSecondary)
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Photo, null, tint = InkTertiary, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.batch_page_waiting),
                            style = MaterialTheme.typography.bodySmall.copy(color = InkTertiary)
                        )
                    }
                }
            }
            PageNumberBadge(pageNumber, Modifier.align(Alignment.TopStart).padding(9.dp))
            if (isPrepared && page.isUsedAi) {
                AiBadge(Modifier.align(Alignment.TopEnd).padding(9.dp))
            }
        }
    }
}
