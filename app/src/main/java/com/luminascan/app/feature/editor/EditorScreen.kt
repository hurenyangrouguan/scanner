package com.luminascan.app.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotationAlt
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminascan.app.R
import com.luminascan.app.common.FilterType
import com.luminascan.app.common.ImageStore
import com.luminascan.app.database.ScanPage
import com.luminascan.app.feature.export.ExportSheet
import com.luminascan.app.ui.components.AuroraBackground
import com.luminascan.app.ui.components.FilterGlassChip
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.components.GlassIconButton
import com.luminascan.app.ui.components.GlassPillButton
import com.luminascan.app.ui.components.GlassTag
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.components.SegmentedGlass
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentBlueBright
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentViolet
import com.luminascan.app.ui.theme.Danger
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary
import com.luminascan.app.ui.theme.InkTertiary
import com.luminascan.app.ui.theme.StageDark
import com.luminascan.app.ui.theme.StageDarkEnd
import kotlin.math.roundToInt

/**
 * 编辑页：展示 AI 自动裁切结果，支持拖角微调、滤镜切换与导出。
 *
 * @author AI-Generated
 */
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cropBitmap by viewModel.cropPreview.collectAsStateWithLifecycle()
    val cropImageBitmap = remember(cropBitmap) { cropBitmap?.asImageBitmap() }
    var exportPages by remember { mutableStateOf<List<ScanPage>?>(null) }
    var isLeaving by remember { mutableStateOf(false) }

    val leave: () -> Unit = {
        if (!isLeaving) {
            isLeaving = true
            viewModel.finish {
                isLeaving = false
                onBack()
            }
        }
    }

    BackHandler(onBack = leave)

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()
        val fatal = state.fatalError
        when {
            state.isLoading -> EditorMessagePage(
                icon = Icons.Rounded.AutoAwesome,
                message = stringResource(R.string.editor_preparing),
                isBusy = true,
                onBack = leave
            )
            state.isMissing -> EditorMessagePage(
                icon = Icons.Rounded.PhotoLibrary,
                message = stringResource(R.string.editor_missing),
                isBusy = false,
                onBack = leave
            )
            fatal != null -> EditorMessagePage(
                icon = Icons.Rounded.ErrorOutline,
                message = fatal,
                isBusy = false,
                onBack = leave
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                EditorTopBar(
                    state = state,
                    isLeaving = isLeaving,
                    onBack = leave,
                    onRedetect = viewModel::redetect
                )
                Spacer(Modifier.height(10.dp))
                SegmentedGlass(
                    options = listOf(
                        stringResource(R.string.editor_mode_preview),
                        stringResource(R.string.editor_mode_crop)
                    ),
                    selectedIndex = if (state.isPreviewMode) 0 else 1,
                    onSelect = { index -> viewModel.setPreviewMode(index == 0) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                EditorStage(
                    state = state,
                    cropBitmap = cropImageBitmap,
                    onCornersChanged = viewModel::onCornersChanged,
                    onDragEnd = viewModel::commitCrop,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                EditorBottomPanel(
                    state = state,
                    isLeaving = isLeaving,
                    onSelectFilter = viewModel::selectFilter,
                    onSaveBack = leave,
                    onExport = { exportPages = listOfNotNull(state.page) }
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    ExportSheet(pages = exportPages, onDismiss = { exportPages = null })
}

@Composable
private fun EditorTopBar(
    state: EditorUiState,
    isLeaving: Boolean,
    onBack: () -> Unit,
    onRedetect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.common_back),
            onClick = onBack,
            enabled = !isLeaving
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.editor_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = Ink,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            val subtitle = when {
                state.isPreparing -> stringResource(R.string.editor_preparing)
                state.isAiUsed && !state.isFallback -> stringResource(
                    R.string.editor_ai_subtitle,
                    (state.confidence.coerceIn(0f, 1f) * 100f).roundToInt()
                )
                else -> stringResource(R.string.editor_manual_subtitle)
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        GlassPillButton(
            text = stringResource(R.string.editor_redetect),
            icon = Icons.Rounded.Refresh,
            onClick = onRedetect,
            enabled = !state.isPreparing && !state.isRendering && !isLeaving,
            height = 42.dp,
            contentPadding = PaddingValues(horizontal = 12.dp)
        )
    }
}

@Composable
private fun EditorStage(
    state: EditorUiState,
    cropBitmap: ImageBitmap?,
    onCornersChanged: (List<Float>) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(30.dp),
        tintAlpha = 0.60f,
        contentPadding = PaddingValues(9.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(StageDark, StageDarkEnd))),
            contentAlignment = Alignment.Center
        ) {
            when {
                state.isPreparing -> PreparingStage(state.stage)
                state.isPreviewMode -> PreviewStage(state)
                else -> CropStage(
                    state = state,
                    cropBitmap = cropBitmap,
                    onCornersChanged = onCornersChanged,
                    onDragEnd = onDragEnd
                )
            }
            val page = state.page
            if (!state.isPreparing && state.isPreviewMode && page != null && page.isPoseCorrected && page.poseTiltDeg >= 0f) {
                PoseCorrectedBadge(
                    tiltDeg = page.poseTiltDeg,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                )
            }
            TransientMessageOverlay(state = state, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun PoseCorrectedBadge(tiltDeg: Float, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xC20A1226))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.ScreenRotationAlt,
            contentDescription = null,
            tint = Color(0xFF7CF2FF),
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = stringResource(R.string.editor_pose_badge, tiltDeg.roundToInt()),
            style = MaterialTheme.typography.labelMedium.copy(
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 10.5.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun PreviewStage(state: EditorUiState) {
    val context = LocalContext.current
    val page = state.page
    val processedFile = remember(page?.processedName, page?.updatedAt) {
        page?.processedName?.let { ImageStore.processedFile(context, it) }
    }
    val request = remember(processedFile, page?.updatedAt) {
        processedFile?.let { file ->
            ImageRequest.Builder(context)
                .data(file)
                .memoryCacheKey("${file.absolutePath}:${file.lastModified()}:${page?.updatedAt}")
                .crossfade(false)
                .build()
        }
    }
    if (processedFile != null && processedFile.exists() && request != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            AsyncImage(
                model = request,
                contentDescription = stringResource(R.string.editor_mode_preview),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.07f),
                                Color.Transparent,
                                Color.Transparent,
                                AccentBlue.copy(alpha = 0.05f)
                            )
                        )
                    )
            )
        }
    } else {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Photo,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.42f),
                modifier = Modifier.size(46.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.editor_preparing),
                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.7f))
            )
        }
    }
    if (state.isRendering) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x73050B18)),
            contentAlignment = Alignment.Center
        ) {
            RenderingPill()
        }
    }
}

@Composable
private fun BoxScope.CropStage(
    state: EditorUiState,
    cropBitmap: ImageBitmap?,
    onCornersChanged: (List<Float>) -> Unit,
    onDragEnd: () -> Unit
) {
    if (cropBitmap == null || cropBitmap.width <= 0 || cropBitmap.height <= 0) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = Color(0xFF7CF2FF),
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.editor_crop_loading),
                style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.78f))
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        Image(
            bitmap = cropBitmap,
            contentDescription = stringResource(R.string.editor_title),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
        )
        CropOverlay(
            corners = state.corners,
            imageWidth = cropBitmap.width,
            imageHeight = cropBitmap.height,
            contentDescription = stringResource(R.string.editor_crop_tip),
            onCornersChanged = onCornersChanged,
            onDragEnd = onDragEnd,
            modifier = Modifier.fillMaxSize()
        )
    }
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 16.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xC20A1226))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Crop,
            contentDescription = null,
            tint = Color(0xFF7CF2FF),
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.editor_crop_tip),
            style = MaterialTheme.typography.labelMedium.copy(
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 11.sp
            ),
            maxLines = 1
        )
    }
    if (state.isRendering) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 58.dp)
        ) {
            RenderingPill()
        }
    }
}

@Composable
private fun RenderingPill() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xD90A1226))
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            color = Color(0xFF7CF2FF),
            strokeWidth = 2.dp,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.editor_rendering),
            style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
            maxLines = 1
        )
    }
}

@Composable
private fun PreparingStage(stage: PrepareStage) {
    val transition = rememberInfiniteTransition(label = "ai_prepare")
    val rotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ai_rotation"
    )
    val pulse = transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ai_pulse"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(112.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension * 0.40f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AccentBlue.copy(alpha = 0.32f),
                            AccentCyan.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    ),
                    radius = size.minDimension * 0.5f * pulse.value,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                rotate(degrees = rotation.value, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                AccentCyan.copy(alpha = 0.85f),
                                AccentBlueBright,
                                AccentViolet,
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 300f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                drawCircle(
                    color = AccentCyan.copy(alpha = 0.28f),
                    radius = radius * 0.78f,
                    center = center,
                    style = Stroke(width = 6.dp.toPx())
                )
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(18.dp, CircleShape, clip = false, ambientColor = Color(0x88246BFD))
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AccentBlue, AccentViolet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(27.dp)
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.editor_preparing),
            style = MaterialTheme.typography.titleLarge.copy(
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        val stageText = when (stage) {
            PrepareStage.LOADING_MODEL -> stringResource(R.string.editor_preparing_model)
            PrepareStage.DETECTING -> stringResource(R.string.editor_preparing_detect)
            PrepareStage.WARPING -> stringResource(R.string.editor_preparing_warp)
            PrepareStage.FINISHING -> stringResource(R.string.editor_preparing_done)
            PrepareStage.IDLE -> stringResource(R.string.editor_preparing)
        }
        Text(
            text = stageText,
            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.72f)),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        val activeStep = when (stage) {
            PrepareStage.LOADING_MODEL -> 0
            PrepareStage.DETECTING -> 1
            PrepareStage.WARPING -> 2
            PrepareStage.FINISHING -> 3
            PrepareStage.IDLE -> 0
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for (index in 0 until 4) {
                Box(
                    modifier = Modifier
                        .size(width = if (index == activeStep) 26.dp else 16.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            when {
                                index < activeStep -> Brush.horizontalGradient(
                                    listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.72f))
                                )
                                index == activeStep -> Brush.horizontalGradient(
                                    listOf(AccentCyan, AccentBlueBright)
                                )
                                else -> Brush.horizontalGradient(
                                    listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.18f))
                                )
                            }
                        )
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF7CF2FF))
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.settings_model_name) + " · " +
                    stringResource(R.string.settings_model_badge),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 10.5.sp
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TransientMessageOverlay(state: EditorUiState, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = state.transientMessage != null,
        modifier = modifier.padding(bottom = 12.dp),
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val message = state.transientMessage.orEmpty()
        Row(
            modifier = Modifier
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (state.isTransientError) Danger.copy(alpha = 0.90f) else Color(0xD90A1226)
                )
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (state.isTransientError) Icons.Rounded.ErrorOutline else Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EditorBottomPanel(
    state: EditorUiState,
    isLeaving: Boolean,
    onSelectFilter: (FilterType) -> Unit,
    onSaveBack: () -> Unit,
    onExport: () -> Unit
) {
    val isBusy = state.isPreparing || state.isRendering
    val canExport = !isBusy && !isLeaving && state.page?.isPrepared == true
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(30.dp),
        tintAlpha = 0.66f,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.editor_filter_title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = Ink,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = stringResource(
                        if (state.isPreviewMode) R.string.editor_mode_preview else R.string.editor_crop_tip
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(color = InkTertiary, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.isRendering) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = AccentBlue,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.editor_processing),
                        style = MaterialTheme.typography.labelMedium.copy(color = AccentBlue),
                        maxLines = 1
                    )
                }
            } else {
                GlassTag(
                    text = stringResource(
                        if (state.isPreviewMode) R.string.editor_mode_preview else R.string.editor_mode_crop
                    ),
                    icon = if (state.isPreviewMode) Icons.Rounded.Visibility else Icons.Rounded.Crop,
                    tint = AccentBlue,
                    tintAlpha = 0.60f
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (filter in FilterType.entries) {
                FilterGlassChip(
                    label = stringResource(filter.labelRes()),
                    icon = filter.icon(),
                    isSelected = state.selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    modifier = Modifier.weight(1f)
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
                text = stringResource(
                    if (isLeaving) R.string.editor_processing else R.string.editor_save_back
                ),
                icon = if (isLeaving) null else Icons.Rounded.Check,
                onClick = onSaveBack,
                enabled = !isLeaving,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                tintAlpha = 0.72f,
                contentPadding = PaddingValues(horizontal = 10.dp)
            )
            GradientButton(
                text = stringResource(
                    if (state.isRendering) R.string.editor_processing else R.string.editor_export
                ),
                icon = if (state.isRendering) null else Icons.Rounded.FileDownload,
                onClick = onExport,
                enabled = canExport,
                modifier = Modifier.weight(1f),
                height = 52.dp,
                contentPadding = PaddingValues(horizontal = 10.dp)
            )
        }
    }
}

@Composable
private fun EditorMessagePage(
    icon: ImageVector,
    message: String,
    isBusy: Boolean,
    onBack: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 20.dp, top = 8.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                onClick = onBack
            )
        }
        GlassCard(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            shape = RoundedCornerShape(30.dp),
            tintAlpha = 0.72f,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 28.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(AccentBlue.copy(alpha = 0.16f), AccentCyan.copy(alpha = 0.14f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = AccentBlue,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleMedium.copy(color = Ink),
                    textAlign = TextAlign.Center
                )
                if (!isBusy) {
                    Spacer(Modifier.height(18.dp))
                    GradientButton(
                        text = stringResource(R.string.common_back),
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun FilterType.labelRes(): Int {
    return when (this) {
        FilterType.ORIGINAL -> R.string.filter_original
        FilterType.ENHANCE -> R.string.filter_enhance
        FilterType.BW -> R.string.filter_bw
        FilterType.GRAY -> R.string.filter_gray
    }
}

private fun FilterType.icon(): ImageVector {
    return when (this) {
        FilterType.ORIGINAL -> Icons.Rounded.Photo
        FilterType.ENHANCE -> Icons.Rounded.AutoAwesome
        FilterType.BW -> Icons.Rounded.Contrast
        FilterType.GRAY -> Icons.Rounded.Tonality
    }
}
