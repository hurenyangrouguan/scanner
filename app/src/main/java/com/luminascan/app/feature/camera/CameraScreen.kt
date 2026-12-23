package com.luminascan.app.feature.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfoUnavailableException
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.luminascan.app.R
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.PoseSnapshot
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentBlueBright
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.CameraBlack
import com.luminascan.app.ui.theme.Danger
import com.luminascan.app.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 拍摄页，全屏预览 + 液态玻璃控制层。
 *
 * @author AI-Generated
 */
@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onClose: () -> Unit,
    onCaptured: (String) -> Unit,
    onBatchCaptured: (List<String>) -> Unit,
    onOpenLastPage: (String) -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }
    UseCameraSystemBars()

    if (hasPermission) {
        CameraContent(
            viewModel = viewModel,
            onClose = onClose,
            onCaptured = onCaptured,
            onBatchCaptured = onBatchCaptured,
            onOpenLastPage = onOpenLastPage
        )
    } else {
        CameraPermissionContent(
            onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { openAppSettings(context) },
            onClose = onClose
        )
    }
}

@Composable
private fun UseCameraSystemBars() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }
}

@Composable
private fun CameraPermissionContent(
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF060C1C), Color(0xFF0E1B40), Color(0xFF091124))
                )
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 8.dp)
        ) {
            CameraCircleButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.camera_close),
                onClick = onClose
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.05f))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f))
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .shadow(28.dp, CircleShape, clip = false, ambientColor = Color(0x88246BFD))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(AccentBlue, AccentBlueBright, AccentCyan))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.camera_permission_desc),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.72f),
                        lineHeight = 21.sp
                    )
                )
                Spacer(Modifier.height(24.dp))
                GradientButton(
                    text = stringResource(R.string.camera_permission_grant),
                    icon = Icons.Rounded.CameraAlt,
                    onClick = onRequest,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onOpenSettings)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.camera_permission_go_settings),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraContent(
    viewModel: CameraViewModel,
    onClose: () -> Unit,
    onCaptured: (String) -> Unit,
    onBatchCaptured: (List<String>) -> Unit,
    onOpenLastPage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val latestOnCaptured by rememberUpdatedState(onCaptured)
    val latestOnBatchCaptured by rememberUpdatedState(onBatchCaptured)
    val latestOnClose by rememberUpdatedState(onClose)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var isCameraReady by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var captureSize by remember { mutableStateOf<Size?>(null) }
    var sensorMaxSize by remember { mutableStateOf<Size?>(null) }
    var focalLengthPx by remember { mutableStateOf(0f) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    val liveState = remember { mutableStateOf<LiveDocumentFrame?>(null) }
    var boundAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }
    var boundAnalysisExecutor by remember { mutableStateOf<ExecutorService?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }
    var isTorchAvailable by remember { mutableStateOf(true) }
    var isGridVisible by rememberSaveable { mutableStateOf(true) }
    var bindAttempt by remember { mutableIntStateOf(0) }
    val flashOverlay = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val analyzer = remember(context) {
        PreviewDocumentAnalyzer(context.applicationContext) { frame -> liveState.value = frame }
    }
    val poseTracker = remember(context) { PoseSensorTracker(context.applicationContext) }

    BackHandler(onBack = { latestOnClose() })

    DisposableEffect(lifecycleOwner, poseTracker) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> poseTracker.start()
                Lifecycle.Event.ON_STOP -> poseTracker.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            poseTracker.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            poseTracker.stop()
        }
    }
    DisposableEffect(analyzer) {
        onDispose { analyzer.release() }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CameraEvent.OnCaptured -> latestOnCaptured(event.pageId)
                is CameraEvent.OnBatchCaptured -> latestOnBatchCaptured(event.pageIds)
            }
        }
    }
    LaunchedEffect(state.errorMessage) {
        if (state.errorMessage != null) {
            delay(2600)
            viewModel.clearError()
        }
    }

    DisposableEffect(lifecycleOwner, bindAttempt, analyzer) {
        val future = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null
        isCameraReady = false
        cameraError = null
        liveState.value = null
        analyzer.reset()
        future.addListener({
            try {
                val cameraProvider = future.get()
                provider = cameraProvider
                val selector = pickCameraSelector(cameraProvider)
                if (selector == null) {
                    cameraError = context.getString(R.string.camera_no_camera)
                    return@addListener
                }
                val bound = CameraBinder.bind(cameraProvider, lifecycleOwner, selector, previewView, analyzer)
                cameraRef = bound.camera
                imageCapture = bound.imageCapture
                captureSize = bound.captureSize
                sensorMaxSize = bound.sensorMaxJpegSize
                focalLengthPx = bound.focalPx
                boundAnalysis = bound.analysis
                boundAnalysisExecutor = bound.analysisExecutor
                isTorchAvailable = bound.camera.cameraInfo.hasFlashUnit()
                isCameraReady = true
                cameraError = null
            } catch (e: ExecutionException) {
                LogUtil.e(TAG, "获取相机提供者失败", e)
                cameraError = context.getString(R.string.camera_no_camera)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                LogUtil.w(TAG, "获取相机提供者被中断")
                cameraError = context.getString(R.string.camera_no_camera)
            } catch (e: CameraInfoUnavailableException) {
                LogUtil.e(TAG, "读取相机信息失败", e)
                cameraError = context.getString(R.string.camera_no_camera)
            } catch (e: IllegalArgumentException) {
                LogUtil.e(TAG, "相机用例组合不受支持", e)
                cameraError = context.getString(R.string.camera_no_camera)
            } catch (e: SecurityException) {
                LogUtil.e(TAG, "相机权限异常", e)
                cameraError = context.getString(R.string.camera_no_camera)
            } catch (e: IllegalStateException) {
                LogUtil.e(TAG, "相机生命周期状态异常", e)
                cameraError = context.getString(R.string.camera_no_camera)
            }
        }, mainExecutor)
        onDispose {
            try {
                provider?.unbindAll()
            } catch (e: IllegalStateException) {
                LogUtil.w(TAG, "解绑相机失败: ${e.message}")
            }
            try {
                boundAnalysis?.clearAnalyzer()
            } catch (e: IllegalStateException) {
                LogUtil.w(TAG, "清理预览分析器失败: ${e.message}")
            }
            boundAnalysisExecutor?.shutdown()
            boundAnalysis = null
            boundAnalysisExecutor = null
            liveState.value = null
        }
    }

    val onToggleTorch: () -> Unit = {
        val camera = cameraRef
        val capture = imageCapture
        if (camera != null && capture != null && isTorchAvailable && isCameraReady) {
            val nextState = !isTorchOn
            try {
                val torchFuture = camera.cameraControl.enableTorch(nextState)
                torchFuture.addListener({
                    try {
                        torchFuture.get()
                        capture.flashMode = if (nextState) {
                            ImageCapture.FLASH_MODE_ON
                        } else {
                            ImageCapture.FLASH_MODE_OFF
                        }
                        isTorchOn = nextState
                    } catch (e: ExecutionException) {
                        LogUtil.w(TAG, "闪光灯切换失败: ${e.message}")
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                    }
                }, ContextCompat.getMainExecutor(context))
            } catch (e: IllegalStateException) {
                LogUtil.w(TAG, "闪光灯不可用: ${e.message}")
            }
        }
    }

    val onShutter: () -> Unit = {
        val capture = imageCapture
        if (capture != null && isCameraReady && !state.isCapturing) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                flashOverlay.snapTo(0.82f)
                flashOverlay.animateTo(0f, animationSpec = tween(durationMillis = 380))
            }
            viewModel.capture(capture, poseTracker.currentPose(), focalLengthPx)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraBlack)
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xD904070F),
                        0.18f to Color(0x4D04070F),
                        0.32f to Color.Transparent,
                        0.66f to Color.Transparent,
                        0.86f to Color(0x9904070F),
                        1.0f to Color(0xEB04070F)
                    )
                )
        )
        DocumentGuideOverlay(
            isGridVisible = isGridVisible,
            liveState = liveState,
            modifier = Modifier.fillMaxSize()
        )
        LiveDocumentRingLayer(liveState = liveState, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.camera_close),
                    onClick = { latestOnClose() }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.camera_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(5.dp))
                    val size = captureSize
                    val isMax = size != null && sensorMaxSize != null &&
                        size.width == sensorMaxSize?.width && size.height == sensorMaxSize?.height
                    val resolutionLabel = if (size == null) {
                        stringResource(R.string.camera_resolution_unknown)
                    } else if (isMax || sensorMaxSize == null) {
                        stringResource(R.string.camera_resolution_fmt, size.width, size.height)
                    } else {
                        stringResource(R.string.camera_resolution_plain, size.width, size.height)
                    }
                    Text(
                        text = resolutionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 11.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                CameraCircleButton(
                    icon = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = stringResource(
                        if (isTorchOn) R.string.camera_flash_on else R.string.camera_flash_off
                    ),
                    onClick = onToggleTorch,
                    enabled = isCameraReady && isTorchAvailable,
                    isActive = isTorchOn
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x6604070F))
                        .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AiStatusDot(
                        liveState = liveState,
                        isAutoCropEnabled = state.isAutoCropEnabled,
                        modifier = Modifier.size(6.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (state.isAutoCropEnabled) R.string.camera_ai_on else R.string.camera_ai_off
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 10.5.sp
                        ),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(8.dp))
                CameraModeSwitch(
                    isBatchMode = state.isBatchMode,
                    enabled = isCameraReady && !state.isCapturing && state.batchPageIds.isEmpty(),
                    onSelect = viewModel::setBatchMode
                )
            }
            Spacer(Modifier.height(8.dp))
            SensorPoseChip(tracker = poseTracker)
            AnimatedVisibility(
                visible = state.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Danger.copy(alpha = 0.82f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                        maxLines = 1
                    )
                }
            }
        }

        if (!isCameraReady && cameraError == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.camera_initializing),
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.8f))
                )
            }
        }
        val currentError = cameraError
        if (currentError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xCC0A1226))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentError,
                    style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                    maxLines = 2
                )
                Spacer(Modifier.height(14.dp))
                GradientButton(
                    text = stringResource(R.string.common_retry),
                    icon = Icons.Rounded.CameraAlt,
                    onClick = {
                        isCameraReady = false
                        cameraError = null
                        bindAttempt++
                    }
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.isBatchMode) {
                if (state.batchPageIds.isNotEmpty()) {
                    GradientButton(
                        text = stringResource(R.string.camera_batch_done, state.batchPageIds.size),
                        icon = Icons.Rounded.Check,
                        onClick = { viewModel.finishBatch() },
                        enabled = isCameraReady && !state.isCapturing,
                        height = 46.dp,
                        contentPadding = PaddingValues(horizontal = 22.dp)
                    )
                } else {
                    CameraHintPill(text = stringResource(R.string.camera_batch_hint))
                }
            } else {
                CameraHintPill(text = stringResource(R.string.camera_hint))
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LastScanThumbnail(state = state, onOpenLastPage = onOpenLastPage)
                }
                Spacer(Modifier.weight(1f))
                ShutterButton(
                    isBusy = state.isCapturing,
                    enabled = isCameraReady && !state.isCapturing,
                    contentDescription = stringResource(R.string.camera_capture),
                    onClick = onShutter
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CameraCircleButton(
                        icon = Icons.Rounded.GridOn,
                        contentDescription = stringResource(
                            if (isGridVisible) R.string.camera_grid_on else R.string.camera_grid_off
                        ),
                        onClick = { isGridVisible = !isGridVisible },
                        isActive = isGridVisible
                    )
                }
            }
        }

        if (state.isCapturing) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (state.isBatchMode && state.batchPageIds.isNotEmpty()) 196.dp else 152.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xD90A1226))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    color = Color(0xFF7CF2FF),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.camera_saving),
                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = flashOverlay.value.coerceIn(0f, 1f)))
        )
    }
}

@Composable
private fun LastScanThumbnail(state: CameraUiState, onOpenLastPage: (String) -> Unit) {
    val pageId = state.lastPageId
    val path = state.lastOriginalPath
    val batchCount = state.batchPageIds.size
    if (pageId != null && path != null) {
        Box(modifier = Modifier.size(56.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(14.dp, CircleShape, clip = false, ambientColor = Color(0x6604070F))
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.80f), AccentCyan.copy(alpha = 0.45f))
                        ),
                        shape = CircleShape
                    )
                    .clickable(
                        enabled = batchCount == 0,
                        role = Role.Button,
                        onClick = { onOpenLastPage(pageId) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = File(path),
                    contentDescription = stringResource(R.string.camera_last_scan),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                )
            }
            if (batchCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .shadow(5.dp, CircleShape, clip = false, ambientColor = Color(0x88246BFD))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(AccentBlue, AccentBlueBright)))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (batchCount > 99) "99+" else batchCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontSize = 9.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = stringResource(R.string.camera_last_scan),
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun CameraModeSwitch(
    isBatchMode: Boolean,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.55f)
            .clip(shape)
            .background(Color(0x6604070F))
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraModeSegment(
            text = stringResource(R.string.camera_mode_single),
            isSelected = !isBatchMode,
            enabled = enabled,
            onClick = { onSelect(false) }
        )
        CameraModeSegment(
            text = stringResource(R.string.camera_mode_batch),
            isSelected = isBatchMode,
            enabled = enabled,
            onClick = { onSelect(true) }
        )
    }
}

@Composable
private fun CameraModeSegment(
    text: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (isSelected) {
                    Modifier.background(Color.White.copy(alpha = 0.92f))
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (isSelected) Ink else Color.White.copy(alpha = 0.78f),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CameraHintPill(text: String) {
    Row(
        modifier = Modifier
            .padding(horizontal = 26.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0x6604070F))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = Color(0xFF7CF2FF),
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CameraCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isActive: Boolean = false,
    size: Dp = 46.dp
) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isActive) 14.dp else 8.dp,
                shape = shape,
                clip = false,
                ambientColor = if (isActive) Color(0x8811B8D4) else Color(0x6604070F)
            )
            .clip(shape)
            .background(
                if (isActive) {
                    Brush.linearGradient(listOf(AccentBlue, AccentCyan))
                } else {
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.07f))
                    )
                }
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isActive) 0.85f else 0.55f),
                        Color.White.copy(alpha = if (isActive) 0.35f else 0.12f)
                    )
                ),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (enabled) 0.96f else 0.35f),
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

@Composable
private fun ShutterButton(
    isBusy: Boolean,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "shutter_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shutter_scale"
    )
    val disabledAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = tween(durationMillis = 180),
        label = "shutter_alpha"
    )
    Box(
        modifier = Modifier.size(96.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(90.dp)
                .graphicsLayer {
                    val scale = if (isBusy) 0.94f else pulse.value
                    scaleX = scale
                    scaleY = scale
                    alpha = disabledAlpha
                }
                .shadow(
                    elevation = 24.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color(0x9911B8D4),
                    spotColor = Color(0x77246BFD)
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.32f),
                            Color.White.copy(alpha = 0.10f),
                            Color(0xFF9FE8FF).copy(alpha = 0.20f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.96f),
                            Color.White.copy(alpha = 0.28f),
                            AccentCyan.copy(alpha = 0.78f)
                        )
                    ),
                    shape = CircleShape
                )
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = contentDescription,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White, Color(0xFFEAF4FF), Color(0xFFAACDFF))
                        )
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.92f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = AccentBlue,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(AccentBlue.copy(alpha = 0.24f), AccentBlue.copy(alpha = 0.06f))
                                )
                            )
                            .border(1.5.dp, AccentBlue.copy(alpha = 0.38f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = contentDescription,
                            tint = AccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentGuideOverlay(
    isGridVisible: Boolean,
    liveState: State<LiveDocumentFrame?>,
    modifier: Modifier = Modifier
) {
    val isDocumentLocked = liveState.value?.isFresh == true
    val transition = rememberInfiniteTransition(label = "doc_scan")
    val scanProgress = transition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_progress"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val frameHeight = minOf(w * 1.15f, h * 0.43f)
        val frameWidth = frameHeight * 0.72f
        val centerX = w / 2f
        val centerY = h * 0.45f
        val left = centerX - frameWidth / 2f
        val top = centerY - frameHeight / 2f
        val right = centerX + frameWidth / 2f
        val bottom = centerY + frameHeight / 2f
        val frameAlpha = if (isDocumentLocked) 0.28f else 1f

        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f * frameAlpha),
            topLeft = Offset(left, top),
            size = ComposeSize(frameWidth, frameHeight),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(9.dp.toPx(), 8.dp.toPx()),
                    0f
                )
            )
        )

        if (isGridVisible) {
            val gridColor = Color.White.copy(alpha = 0.14f * frameAlpha)
            for (i in 1..2) {
                val x = left + frameWidth * i / 3f
                drawLine(
                    color = gridColor,
                    start = Offset(x, top + 22.dp.toPx()),
                    end = Offset(x, bottom - 22.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                val y = top + frameHeight * i / 3f
                drawLine(
                    color = gridColor,
                    start = Offset(left + 22.dp.toPx(), y),
                    end = Offset(right - 22.dp.toPx(), y),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        if (!isDocumentLocked) {
            val arm = frameWidth * 0.14f
            val glowWidth = 9.dp.toPx()
            val mainWidth = 3.2.dp.toPx()
            val corners = listOf(
                Triple(Offset(left, top), 1f, 1f),
                Triple(Offset(right, top), -1f, 1f),
                Triple(Offset(right, bottom), -1f, -1f),
                Triple(Offset(left, bottom), 1f, -1f)
            )
            for ((corner, sx, sy) in corners) {
                val horizontalEnd = Offset(corner.x + sx * arm, corner.y)
                val verticalEnd = Offset(corner.x, corner.y + sy * arm)
                drawLine(
                    color = AccentCyan.copy(alpha = 0.24f),
                    start = corner,
                    end = horizontalEnd,
                    strokeWidth = glowWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = AccentCyan.copy(alpha = 0.24f),
                    start = corner,
                    end = verticalEnd,
                    strokeWidth = glowWidth,
                    cap = StrokeCap.Round
                )
            }
            val cornerBrush = Brush.linearGradient(
                colors = listOf(Color.White, Color(0xFF9BF3FF), Color.White),
                start = Offset(left, top),
                end = Offset(right, bottom)
            )
            for ((corner, sx, sy) in corners) {
                drawLine(
                    brush = cornerBrush,
                    start = corner,
                    end = Offset(corner.x + sx * arm, corner.y),
                    strokeWidth = mainWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    brush = cornerBrush,
                    start = corner,
                    end = Offset(corner.x, corner.y + sy * arm),
                    strokeWidth = mainWidth,
                    cap = StrokeCap.Round
                )
            }

            val beamY = top + frameHeight * scanProgress.value
            val bandHalf = 18.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AccentCyan.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    startY = beamY - bandHalf,
                    endY = beamY + bandHalf
                ),
                topLeft = Offset(left + 2.dp.toPx(), beamY - bandHalf),
                size = ComposeSize(frameWidth - 4.dp.toPx(), bandHalf * 2f)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AccentCyan.copy(alpha = 0.85f),
                        Color.White,
                        AccentCyan.copy(alpha = 0.85f),
                        Color.Transparent
                    ),
                    startX = left + 8.dp.toPx(),
                    endX = right - 8.dp.toPx()
                ),
                topLeft = Offset(left + 8.dp.toPx(), beamY - 1.2.dp.toPx()),
                size = ComposeSize(frameWidth - 16.dp.toPx(), 2.4.dp.toPx())
            )
        }
    }
}

@Composable
private fun LiveDocumentRingLayer(
    liveState: State<LiveDocumentFrame?>,
    modifier: Modifier = Modifier
) {
    val live = liveState.value ?: return
    LiveDocumentRingOverlay(
        corners = live.corners,
        sourceWidth = live.sourceWidth,
        sourceHeight = live.sourceHeight,
        alpha = if (live.isFresh) 1f else 0.55f,
        modifier = modifier
    )
}

@Composable
private fun AiStatusDot(
    liveState: State<LiveDocumentFrame?>,
    isAutoCropEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val isLocked = liveState.value?.isFresh == true
    val color = when {
        isLocked && isAutoCropEnabled -> Color(0xFF6EF2C0)
        isAutoCropEnabled -> Color(0xFF7CF2FF)
        else -> Color(0xFFFFC27A)
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun LiveDocumentRingOverlay(
    corners: List<Float>,
    sourceWidth: Int,
    sourceHeight: Int,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    if (corners.size != 8 || sourceWidth <= 0 || sourceHeight <= 0) {
        return
    }
    val qx0 by animateFloatAsState(corners[0], tween(240, easing = LinearEasing), label = "ring_x0")
    val qy0 by animateFloatAsState(corners[1], tween(240, easing = LinearEasing), label = "ring_y0")
    val qx1 by animateFloatAsState(corners[2], tween(240, easing = LinearEasing), label = "ring_x1")
    val qy1 by animateFloatAsState(corners[3], tween(240, easing = LinearEasing), label = "ring_y1")
    val qx2 by animateFloatAsState(corners[4], tween(240, easing = LinearEasing), label = "ring_x2")
    val qy2 by animateFloatAsState(corners[5], tween(240, easing = LinearEasing), label = "ring_y2")
    val qx3 by animateFloatAsState(corners[6], tween(240, easing = LinearEasing), label = "ring_x3")
    val qy3 by animateFloatAsState(corners[7], tween(240, easing = LinearEasing), label = "ring_y3")
    val breathing = rememberInfiniteTransition(label = "doc_ring").animateFloat(
        initialValue = 0.84f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_breath"
    )
    Canvas(modifier = modifier) {
        val sw = sourceWidth.toFloat()
        val sh = sourceHeight.toFloat()
        val scale = max(size.width / sw, size.height / sh)
        val dispW = sw * scale
        val dispH = sh * scale
        val ox = (size.width - dispW) * 0.5f
        val oy = (size.height - dispH) * 0.5f
        val pts = listOf(
            Offset(ox + qx0 * dispW, oy + qy0 * dispH),
            Offset(ox + qx1 * dispW, oy + qy1 * dispH),
            Offset(ox + qx2 * dispW, oy + qy2 * dispH),
            Offset(ox + qx3 * dispW, oy + qy3 * dispH)
        )
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            lineTo(pts[1].x, pts[1].y)
            lineTo(pts[2].x, pts[2].y)
            lineTo(pts[3].x, pts[3].y)
            close()
        }
        val glowAlpha = alpha * breathing.value
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    AccentCyan.copy(alpha = 0.10f * glowAlpha),
                    AccentBlue.copy(alpha = 0.03f * glowAlpha)
                ),
                start = pts[0],
                end = pts[2]
            )
        )
        drawPath(
            path = path,
            color = AccentCyan.copy(alpha = 0.07f * glowAlpha),
            style = Stroke(width = 26.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = AccentCyan.copy(alpha = 0.14f * glowAlpha),
            style = Stroke(width = 15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = Color(0xFF7CF2FF).copy(alpha = 0.28f * glowAlpha),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color.White, Color(0xFFA6F6FF), Color(0xFF7FD8FF), Color.White),
                start = pts[0],
                end = pts[2]
            ),
            alpha = alpha,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        pts.forEach { point ->
            drawCircle(color = Color(0xFFBDF7FF).copy(alpha = 0.30f * glowAlpha), radius = 7.dp.toPx(), center = point)
            drawCircle(color = Color.White.copy(alpha = 0.95f * alpha), radius = 2.6.dp.toPx(), center = point)
        }
    }
}

@Composable
private fun SensorPoseChip(tracker: PoseSensorTracker, modifier: Modifier = Modifier) {
    val pose: PoseSnapshot? by tracker.pose.collectAsStateWithLifecycle()
    val isSupported = tracker.isAvailable
    val isAvailable = pose?.isValid == true
    val tilt = if (isAvailable) pose?.tiltDeg ?: 0f else 0f
    val upX = if (isAvailable) pose?.upX ?: 0f else 0f
    val upY = if (isAvailable) pose?.upY ?: -1f else -1f
    val isAligned = isAvailable && tilt <= POSE_ALIGNED_DEG
    val isFar = isAvailable && tilt > POSE_FAR_DEG
    val accent = when {
        !isAvailable -> Color.White.copy(alpha = 0.55f)
        isAligned -> Color(0xFF7CF2C8)
        isFar -> Color(0xFFFF9E9E)
        else -> Color(0xFFFFD27A)
    }
    val label = when {
        !isAvailable && isSupported -> stringResource(R.string.camera_pose_reading)
        !isAvailable -> stringResource(R.string.camera_pose_unavailable)
        isAligned -> stringResource(R.string.camera_pose_aligned, tilt.roundToInt())
        isFar -> stringResource(R.string.camera_pose_far, tilt.coerceAtMost(180f).roundToInt())
        else -> stringResource(R.string.camera_pose_tilted, tilt.roundToInt())
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x6604070F))
            .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(15.dp)) {
            val radius = size.minDimension / 2f
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.1.dp.toPx())
            )
            if (isAvailable) {
                val factor = (tilt / 28f).coerceIn(0f, 1f)
                val len = hypot(upX, upY).coerceAtLeast(0.01f)
                val dx = (upX / len) * radius * 0.48f * factor
                val dy = (upY / len) * radius * 0.48f * factor
                drawCircle(
                    color = accent,
                    radius = radius * 0.34f,
                    center = Offset(center.x + dx, center.y + dy)
                )
            } else {
                drawLine(
                    color = accent,
                    start = Offset(center.x - radius * 0.4f, center.y),
                    end = Offset(center.x + radius * 0.4f, center.y),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 10.5.sp
            ),
            maxLines = 1
        )
    }
}

private fun pickCameraSelector(provider: ProcessCameraProvider): CameraSelector? {
    if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
        return CameraSelector.DEFAULT_BACK_CAMERA
    }
    if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
        return CameraSelector.DEFAULT_FRONT_CAMERA
    }
    return null
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: SecurityException) {
        LogUtil.w(TAG, "无法打开系统设置: ${e.message}")
    }
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

private const val TAG = "CameraScreen"
private const val POSE_ALIGNED_DEG = 20f
private const val POSE_FAR_DEG = 110f
