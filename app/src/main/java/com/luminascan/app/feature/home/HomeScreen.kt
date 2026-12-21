package com.luminascan.app.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminascan.app.R
import com.luminascan.app.common.FilterType
import com.luminascan.app.common.ImageStore
import com.luminascan.app.database.ScanPage
import com.luminascan.app.feature.export.ExportSheet
import com.luminascan.app.feature.settings.SettingsDialog
import com.luminascan.app.ui.components.AuroraBackground
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.components.GlassIconButton
import com.luminascan.app.ui.components.GlassPillButton
import com.luminascan.app.ui.components.GlassTag
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.components.HeroDocumentIllustration
import com.luminascan.app.ui.components.consumeTaps
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentBlueBright
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentIndigo
import com.luminascan.app.ui.theme.AccentViolet
import com.luminascan.app.ui.theme.CardPreviewBg
import com.luminascan.app.ui.theme.CardPreviewBgEnd
import com.luminascan.app.ui.theme.Danger
import com.luminascan.app.ui.theme.DialogScrim
import com.luminascan.app.ui.theme.GlassFillTop
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary
import com.luminascan.app.ui.theme.InkTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 首页：品牌区、主视觉扫描入口与扫描图库。
 *
 * @author AI-Generated
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStartScan: () -> Unit,
    onOpenPage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var isSettingsVisible by rememberSaveable { mutableStateOf(false) }
    var pendingExportPages by remember { mutableStateOf<List<ScanPage>?>(null) }
    var isDeleteConfirmVisible by remember { mutableStateOf(false) }

    BackHandler(enabled = state.isSelectionMode) {
        viewModel.exitSelection()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 172.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeHeader(onSettings = { isSettingsVisible = true })
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HeroCard(onStartScan = onStartScan)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                GalleryHeader(
                    pageCount = state.pages.size,
                    selectedCount = state.selectedIds.size,
                    isSelectionMode = state.isSelectionMode,
                    onSelect = { viewModel.enterSelection() },
                    onSelectAll = { viewModel.selectAll() },
                    onCancel = { viewModel.exitSelection() }
                )
            }
            if (state.pages.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyGalleryCard()
                }
            } else {
                items(items = state.pages, key = { it.id }) { page ->
                    val isSelected = page.id in state.selectedIds
                    ScanTile(
                        page = page,
                        isSelectionMode = state.isSelectionMode,
                        isSelected = isSelected,
                        onClick = {
                            if (state.isSelectionMode) {
                                viewModel.toggleSelection(page.id)
                            } else {
                                onOpenPage(page.id)
                            }
                        },
                        onLongClick = {
                            if (!state.isSelectionMode) {
                                viewModel.enterSelection(page.id)
                            }
                        }
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = state.isSelectionMode,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            SelectionBar(
                selectedCount = state.selectedIds.size,
                onExport = {
                    pendingExportPages = state.pages
                        .filter { it.id in state.selectedIds }
                        .sortedBy { it.createdAt }
                },
                onDelete = { isDeleteConfirmVisible = true }
            )
        }
    }

    if (isSettingsVisible) {
        SettingsDialog(onDismiss = { isSettingsVisible = false })
    }
    ExportSheet(pages = pendingExportPages, onDismiss = { pendingExportPages = null })
    if (isDeleteConfirmVisible) {
        DeleteConfirmDialog(
            onConfirm = {
                isDeleteConfirmVisible = false
                viewModel.deleteSelected()
            },
            onDismiss = { isDeleteConfirmVisible = false }
        )
    }
}

@Composable
private fun HomeHeader(onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand_mark),
            contentDescription = null,
            modifier = Modifier
                .size(46.dp)
                .shadow(14.dp, RoundedCornerShape(15.dp), clip = false, ambientColor = Color(0x55246BFD))
                .clip(RoundedCornerShape(15.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.brand),
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = Ink,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp
                ),
                maxLines = 1
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = stringResource(R.string.brand_tagline),
                style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary),
                maxLines = 1
            )
        }
        GlassIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.home_settings),
            onClick = onSettings
        )
    }
}

@Composable
private fun HeroCard(onStartScan: () -> Unit) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .height(246.dp),
        shape = RoundedCornerShape(32.dp),
        tintAlpha = 0.60f
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .padding(start = 22.dp, top = 20.dp, bottom = 20.dp, end = 122.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    GlassTag(
                        text = stringResource(R.string.home_badge),
                        icon = Icons.Rounded.AutoAwesome,
                        tint = AccentBlue,
                        tintAlpha = 0.62f
                    )
                    Spacer(Modifier.height(13.dp))
                    Text(
                        text = stringResource(R.string.home_title),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = Ink,
                            fontSize = 26.sp,
                            lineHeight = 33.sp
                        ),
                        maxLines = 2
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = stringResource(R.string.home_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = InkSecondary,
                            lineHeight = 17.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GradientButton(
                    text = stringResource(R.string.home_scan),
                    icon = Icons.Rounded.CameraAlt,
                    onClick = onStartScan,
                    height = 48.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp)
                )
            }
            HeroDocumentIllustration(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(width = 116.dp, height = 198.dp)
            )
        }
    }
}

@Composable
private fun GalleryHeader(
    pageCount: Int,
    selectedCount: Int,
    isSelectionMode: Boolean,
    onSelect: () -> Unit,
    onSelectAll: () -> Unit,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_gallery),
                style = MaterialTheme.typography.titleLarge.copy(color = Ink),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            val subtitle = when {
                isSelectionMode -> stringResource(R.string.home_selected_count, selectedCount)
                pageCount > 0 -> stringResource(R.string.home_scanned_count, pageCount)
                else -> stringResource(R.string.home_private)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                maxLines = 1
            )
        }
        if (pageCount > 0) {
            if (isSelectionMode) {
                GlassPillButton(
                    text = stringResource(R.string.home_select_all),
                    icon = if (selectedCount == pageCount && pageCount > 0) {
                        Icons.Rounded.Check
                    } else {
                        Icons.Rounded.SelectAll
                    },
                    onClick = onSelectAll,
                    height = 38.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp)
                )
                Spacer(Modifier.width(8.dp))
                GlassPillButton(
                    text = stringResource(R.string.home_cancel),
                    icon = Icons.Rounded.Close,
                    onClick = onCancel,
                    height = 38.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp)
                )
            } else {
                GlassPillButton(
                    text = stringResource(R.string.home_select),
                    onClick = onSelect,
                    height = 38.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyGalleryCard() {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        tintAlpha = 0.54f,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HeroDocumentIllustration(modifier = Modifier.size(width = 128.dp, height = 150.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.titleLarge.copy(color = Ink, fontSize = 18.sp),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.home_empty_desc),
                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ScanTile(
    page: ScanPage,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val imageFile = remember(page.id, page.processedName, page.updatedAt) {
        val processed = page.processedName?.let { ImageStore.processedFile(context, it) }
            ?.takeIf { it.exists() && it.length() > 0 }
        processed ?: ImageStore.originalFile(context, page.originalName)
    }
    val imageRequest = remember(imageFile, page.updatedAt) {
        ImageRequest.Builder(context)
            .data(imageFile)
            .memoryCacheKey("${imageFile.absolutePath}:${imageFile.lastModified()}:${page.updatedAt}")
            .crossfade(220)
            .build()
    }
    val dateLabel = remember(page.createdAt) {
        SimpleDateFormat("MM月dd日 · HH:mm", Locale.CHINA).format(Date(page.createdAt))
    }
    val filterLabel = when (FilterType.fromKey(page.filterKey)) {
        FilterType.ORIGINAL -> stringResource(R.string.filter_original)
        FilterType.ENHANCE -> stringResource(R.string.filter_enhance)
        FilterType.BW -> stringResource(R.string.filter_bw)
        FilterType.GRAY -> stringResource(R.string.filter_gray)
    }
    val badgeLabel = when {
        !page.isPrepared -> stringResource(R.string.home_unprepared)
        page.isUsedAi -> stringResource(R.string.home_ai_crop)
        else -> stringResource(R.string.home_full_frame)
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f),
        shape = RoundedCornerShape(24.dp),
        tintAlpha = 0.52f,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(CardPreviewBg, CardPreviewBgEnd)))
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = stringResource(R.string.home_gallery),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x0F0A1124),
                                    Color.Transparent,
                                    Color(0xCC0A1124)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, end = 10.dp, bottom = 11.dp)
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF78F0FF))
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "$filterLabel · $badgeLabel",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White.copy(alpha = 0.80f),
                                fontSize = 10.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (page.isUsedAi) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(9.dp)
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
                                color = Color.White,
                                letterSpacing = 0.5.sp
                            )
                        )
                    }
                }
            }
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(27.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) {
                                Brush.linearGradient(listOf(AccentBlue, AccentBlueBright))
                            } else {
                                Brush.linearGradient(
                                    listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.68f))
                                )
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color.White,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(
    selectedCount: Int,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val hasSelection = selectedCount > 0
    GlassCard(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        tintAlpha = 0.86f,
        contentPadding = PaddingValues(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.home_delete),
                onClick = onDelete,
                enabled = hasSelection,
                tint = if (hasSelection) Danger else InkTertiary,
                size = 50.dp,
                tintAlpha = 0.68f
            )
            GradientButton(
                text = stringResource(R.string.home_export),
                icon = Icons.Rounded.FileDownload,
                onClick = onExport,
                enabled = hasSelection,
                modifier = Modifier.weight(1f),
                height = 50.dp
            )
        }
    }
}

@Composable
private fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DialogScrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .consumeTaps(),
                shape = RoundedCornerShape(30.dp),
                tintAlpha = 0.90f,
                contentPadding = PaddingValues(22.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Danger.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Danger,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.home_delete_title),
                        style = MaterialTheme.typography.headlineMedium.copy(color = Ink, fontSize = 21.sp),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.home_delete_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPillButton(
                            text = stringResource(R.string.home_delete_cancel),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            height = 52.dp,
                            tintAlpha = 0.72f
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .shadow(12.dp, RoundedCornerShape(50), clip = false, ambientColor = Color(0x55E2495B))
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(Danger, Color(0xFFFF7A86))))
                                .clickable(onClick = onConfirm),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.home_delete_confirm),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
