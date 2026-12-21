package com.luminascan.app.feature.batch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminascan.app.R

/**
 * 多页卡片顶部的页码徽标。
 *
 * @author AI-Generated
 */
@Composable
fun PageNumberBadge(pageNumber: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC0A1124))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = stringResource(R.string.batch_page_label, pageNumber),
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White, fontSize = 10.sp, letterSpacing = 0.2.sp, fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

/**
 * AI 裁切标识徽标。
 *
 * @author AI-Generated
 */
@Composable
fun AiBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x660A1124))
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = Color(0xFF8FE8FF),
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = "AI",
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White, fontSize = 9.sp, letterSpacing = 0.5.sp
            ),
            maxLines = 1
        )
    }
}
