package com.luminascan.app.feature.export

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.luminascan.app.R
import com.luminascan.app.database.ScanPage
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.components.consumeTaps
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentBlueBright
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentIndigo
import com.luminascan.app.ui.theme.AccentViolet
import com.luminascan.app.ui.theme.Danger
import com.luminascan.app.ui.theme.ExportScrim
import com.luminascan.app.ui.theme.GlassFillTop
import com.luminascan.app.ui.theme.GlassTintBlue
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary
import com.luminascan.app.ui.theme.InkTertiary
import com.luminascan.app.ui.theme.Success
import kotlinx.coroutines.launch

/**
 * 导出底部浮层，支持 PDF 与逐页 JPG，并处理旧系统存储权限。
 *
 * @param pages 为 null 时隐藏浮层
 * @author AI-Generated
 */
@Composable
fun ExportSheet(pages: List<ScanPage>?, onDismiss: () -> Unit) {
    if (pages == null) {
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedFormatKey by remember(pages) { mutableStateOf(ExportFormat.PDF.key) }
    var isExporting by remember(pages) { mutableStateOf(false) }
    var exportResult by remember(pages) { mutableStateOf<ExportOutcome.Success?>(null) }
    var errorText by remember(pages) { mutableStateOf<String?>(null) }

    val startExport: () -> Unit = {
        if (!isExporting) {
            isExporting = true
            errorText = null
            val format = ExportFormat.entries.firstOrNull { it.key == selectedFormatKey } ?: ExportFormat.PDF
            scope.launch {
                when (val outcome = ExportManager.export(context, pages, format)) {
                    is ExportOutcome.Success -> exportResult = outcome
                    is ExportOutcome.Failure -> errorText = context.getString(R.string.export_failed, outcome.message)
                }
                isExporting = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startExport()
        } else {
            errorText = context.getString(R.string.export_permission_denied)
        }
    }

    val onConfirm: () -> Unit = {
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startExport()
        }
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ExportScrim)
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = { if (!isExporting) onDismiss() }
                    )
            )
            GlassCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .fillMaxWidth()
                    .consumeTaps(),
                shape = RoundedCornerShape(32.dp),
                tintAlpha = 0.86f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 42.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Ink.copy(alpha = 0.16f))
                    )
                    Spacer(Modifier.height(16.dp))
                    val success = exportResult
                    if (success != null) {
                        ExportSuccessContent(
                            paths = success.paths,
                            onDone = onDismiss
                        )
                    } else {
                        ExportFormContent(
                            pageCount = pages.size,
                            selectedFormatKey = selectedFormatKey,
                            onSelectFormat = { selectedFormatKey = it },
                            isExporting = isExporting,
                            errorText = errorText,
                            onConfirm = onConfirm
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportFormContent(
    pageCount: Int,
    selectedFormatKey: String,
    onSelectFormat: (String) -> Unit,
    isExporting: Boolean,
    errorText: String?,
    onConfirm: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .shadow(14.dp, RoundedCornerShape(17.dp), clip = false, ambientColor = Color(0x66246BFD))
                .clip(RoundedCornerShape(17.dp))
                .background(Brush.linearGradient(listOf(AccentBlue, AccentBlueBright, AccentIndigo))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FileDownload,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(25.dp)
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.export_title),
                style = MaterialTheme.typography.headlineMedium.copy(color = Ink),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.export_subtitle, pageCount),
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                maxLines = 2
            )
        }
    }
    Spacer(Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FormatOptionCard(
            title = stringResource(R.string.export_format_pdf),
            description = stringResource(R.string.export_format_pdf_desc),
            icon = Icons.Rounded.PictureAsPdf,
            isSelected = selectedFormatKey == ExportFormat.PDF.key,
            enabled = !isExporting,
            onClick = { onSelectFormat(ExportFormat.PDF.key) },
            modifier = Modifier.weight(1f)
        )
        FormatOptionCard(
            title = stringResource(R.string.export_format_image),
            description = stringResource(R.string.export_format_image_desc),
            icon = Icons.Rounded.PhotoLibrary,
            isSelected = selectedFormatKey == ExportFormat.IMAGES.key,
            enabled = !isExporting,
            onClick = { onSelectFormat(ExportFormat.IMAGES.key) },
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(14.dp))
    DestinationCard()
    if (errorText != null) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Danger.copy(alpha = 0.10f))
                .border(1.dp, Danger.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = Danger,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall.copy(color = Danger),
                modifier = Modifier.weight(1f)
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    if (isExporting) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(AccentBlue, AccentBlueBright, AccentIndigo))),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.export_exporting),
                style = MaterialTheme.typography.labelLarge.copy(color = Color.White)
            )
        }
    } else {
        GradientButton(
            text = stringResource(R.string.export_confirm, pageCount),
            icon = Icons.Rounded.FileDownload,
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(Modifier.height(13.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = InkTertiary,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = stringResource(R.string.export_privacy_note),
            style = MaterialTheme.typography.bodySmall.copy(color = InkTertiary),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FormatOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(118.dp)
            .clip(shape)
            .background(
                if (isSelected) {
                    Brush.linearGradient(listOf(GlassTintBlue, GlassFillTop.copy(alpha = 0.82f)))
                } else {
                    Brush.linearGradient(
                        listOf(GlassFillTop.copy(alpha = 0.66f), GlassFillTop.copy(alpha = 0.34f))
                    )
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                brush = if (isSelected) {
                    Brush.linearGradient(listOf(AccentBlue.copy(alpha = 0.75f), AccentCyan.copy(alpha = 0.55f)))
                } else {
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.35f))
                    )
                },
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (isSelected) {
                                Brush.linearGradient(listOf(AccentBlue, AccentBlueBright))
                            } else {
                                Brush.linearGradient(
                                    listOf(AccentBlue.copy(alpha = 0.12f), AccentCyan.copy(alpha = 0.14f))
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(AccentBlue, AccentBlueBright))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Ink,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DestinationCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GlassFillTop.copy(alpha = 0.46f))
            .border(1.dp, GlassFillTop.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AccentCyan.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = AccentCyan,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.export_destination_label),
                style = MaterialTheme.typography.labelSmall.copy(color = InkTertiary),
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.export_destination),
                style = MaterialTheme.typography.titleSmall.copy(color = Ink),
                maxLines = 1
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.export_auto_create),
                style = MaterialTheme.typography.labelMedium.copy(color = Success),
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.export_destination_hint),
                style = MaterialTheme.typography.bodySmall.copy(color = InkTertiary),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ExportSuccessContent(paths: List<String>, onDone: () -> Unit) {
    Spacer(Modifier.height(4.dp))
    Box(
        modifier = Modifier
            .size(82.dp)
            .shadow(24.dp, CircleShape, clip = false, ambientColor = Color(0x6611B8D4), spotColor = Color(0x6613A67B))
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(AccentCyan, Success, AccentBlue)))
            .padding(5.dp)
            .clip(CircleShape)
            .background(GlassFillTop.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(AccentCyan, Success))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.export_success),
        style = MaterialTheme.typography.headlineMedium.copy(color = Ink)
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = stringResource(R.string.export_success_desc),
        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
    )
    Spacer(Modifier.height(16.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GlassFillTop.copy(alpha = 0.48f))
            .border(1.dp, GlassFillTop.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        paths.take(4).forEach { path ->
            Text(
                text = path,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = Ink,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
        }
        if (paths.size > 4) {
            Text(
                text = stringResource(R.string.export_more_files, paths.size - 4),
                style = MaterialTheme.typography.bodySmall.copy(color = InkTertiary)
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    GradientButton(
        text = stringResource(R.string.common_done),
        icon = Icons.Rounded.Check,
        onClick = onDone,
        modifier = Modifier.fillMaxWidth()
    )
}
