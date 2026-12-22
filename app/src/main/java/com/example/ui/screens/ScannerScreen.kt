package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.ScanRecord
import com.example.data.UserSettings
import com.example.scanner.BarcodeDecoder
import com.example.scanner.DecodedBarcode
import com.example.ui.components.FormatBadge
import com.example.ui.components.OfflineStatusPill
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.ScannerLaserColor
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    settings: UserSettings,
    lastBatchRecord: ScanRecord?,
    isDecodingImage: Boolean,
    isScannerActive: Boolean,
    onBarcodeDetected: (DecodedBarcode) -> Unit,
    onPickImageUri: (Uri) -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenBatchRecord: (ScanRecord) -> Unit,
    onToggleBatchMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onPickImageUri(uri)
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val openGallery: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoomRatio by remember { mutableFloatStateOf(4f) }
    var hasFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var cameraInstance by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(cameraInstance, torchEnabled) {
        cameraInstance?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                runCatching { cam.cameraControl.enableTorch(torchEnabled) }
            }
        }
    }

    LaunchedEffect(cameraInstance, zoomRatio) {
        cameraInstance?.let { cam ->
            val maxZ = cam.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
            maxZoomRatio = maxZ
            val clamped = zoomRatio.coerceIn(1f, maxZ)
            runCatching { cam.cameraControl.setZoomRatio(clamped) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasCameraPermission && !cameraError) Color.Black else MaterialTheme.colorScheme.background),
    ) {
        if (hasCameraPermission && !cameraError) {
            // Live CameraX preview & analyzer
            CameraPreviewArea(
                useFrontCamera = useFrontCamera,
                isActive = isScannerActive,
                onCameraBound = { camera ->
                    cameraInstance = camera
                    hasFlash = camera.cameraInfo.hasFlashUnit()
                    maxZoomRatio = camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
                    if (!hasFlash) torchEnabled = false
                },
                onCameraError = { cameraError = true },
                onBarcodeDetected = onBarcodeDetected,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom != 1f) {
                                zoomRatio = (zoomRatio * zoom).coerceIn(1f, maxZoomRatio)
                            }
                        }
                    },
            )

            // Dark translucent scrim + optical viewfinder reticle
            ScannerViewfinderOverlay(
                isBatchMode = settings.batchMode,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Clean permission / unavailable camera fallback
            CameraFallbackView(
                cameraUnavailable = cameraError,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenAppSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(intent) }
                },
                onPickGallery = openGallery,
                onOpenManual = onOpenManualEntry,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            )
        }

        // Top translucent floating header (always shown on camera view)
        if (hasCameraPermission && !cameraError) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.scanner_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    OfflineStatusPill(darkOverlay = true)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (settings.batchMode) ScannerLaserColor.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.42f),
                        shape = CircleShape,
                    ) {
                        IconButton(
                            onClick = { onToggleBatchMode(!settings.batchMode) },
                            modifier = Modifier.testTag("scanner_batch_toggle"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_layers),
                                contentDescription = stringResource(R.string.scanner_batch_mode),
                                tint = if (settings.batchMode) ScannerLaserColor else Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    if (hasFlash && !useFrontCamera) {
                        Surface(
                            color = if (torchEnabled) ScannerLaserColor.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.42f),
                            shape = CircleShape,
                        ) {
                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.testTag("scanner_flash_button"),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (torchEnabled) R.drawable.ic_flash_on else R.drawable.ic_flash_off,
                                    ),
                                    contentDescription = stringResource(
                                        if (torchEnabled) R.string.scanner_flash_on else R.string.scanner_flash_off,
                                    ),
                                    tint = if (torchEnabled) ScannerLaserColor else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.42f),
                        shape = CircleShape,
                    ) {
                        IconButton(
                            onClick = {
                                useFrontCamera = !useFrontCamera
                                if (useFrontCamera) torchEnabled = false
                            },
                            modifier = Modifier.testTag("scanner_flip_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_flip_camera),
                                contentDescription = stringResource(R.string.scanner_flip_camera),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            // Bottom floating dock (last scanned banner + Galeri / Manual / Zoom)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                AnimatedVisibility(
                    visible = settings.batchMode && lastBatchRecord != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut(),
                ) {
                    lastBatchRecord?.let { rec ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBatchRecord(rec) }
                                .testTag("batch_last_scanned_card"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.scanner_last_scanned),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        FormatBadge(formatName = rec.format)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = rec.rawValue,
                                        style = MonoCodeStyle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Instruction caption
                Surface(
                    color = Color.Black.copy(alpha = 0.48f),
                    shape = CircleShape,
                ) {
                    Text(
                        text = stringResource(
                            if (settings.batchMode) R.string.scanner_hint_batch else R.string.scanner_hint,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                // Action control pill dock
                Surface(
                    color = Color.Black.copy(alpha = 0.56f),
                    shape = CircleShape,
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        DockActionButton(
                            label = stringResource(R.string.scanner_gallery),
                            iconRes = R.drawable.ic_photo_gallery,
                            onClick = openGallery,
                            modifier = Modifier.testTag("scanner_gallery_button"),
                        )
                        DockActionButton(
                            label = stringResource(R.string.scanner_manual),
                            iconRes = R.drawable.ic_keyboard,
                            onClick = onOpenManualEntry,
                            modifier = Modifier.testTag("scanner_manual_button"),
                        )
                        Surface(
                            color = if (zoomRatio > 1.3f) ScannerLaserColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                            onClick = { zoomRatio = if (zoomRatio < 1.5f) 2f else 1f },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("scanner_zoom_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (zoomRatio < 1.5f) R.string.scanner_zoom_1x else R.string.scanner_zoom_2x,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (zoomRatio > 1.3f) ScannerLaserColor else Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gallery image decode loading overlay
        AnimatedVisibility(
            visible = isDecodingImage,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f)),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = stringResource(R.string.scanner_gallery_decoding),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockActionButton(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.Transparent,
        shape = CircleShape,
        onClick = onClick,
        modifier = modifier.height(48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun CameraPreviewArea(
    useFrontCamera: Boolean,
    isActive: Boolean,
    onCameraBound: (Camera) -> Unit,
    onCameraError: () -> Unit,
    onBarcodeDetected: (DecodedBarcode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val decoder = remember { BarcodeDecoder() }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(useFrontCamera, isActive, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val cameraProvider = providerFuture.get()
                    cameraProvider.unbindAll()
                    if (!isActive) return@runCatching

                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                android.util.Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        )
                        .build()

                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        try {
                            val decoded = decoder.decodeImageProxy(imageProxy)
                            if (decoded != null) {
                                ContextCompat.getMainExecutor(context).execute {
                                    onBarcodeDetected(decoded)
                                }
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }

                    val bound = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        analysis,
                    )
                    onCameraBound(bound)
                }.onFailure {
                    onCameraError()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

@Composable
private fun ScannerViewfinderOverlay(
    isBatchMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "laser_scan")
    val laserProgress by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "laser_pos",
    )

    val bracketColor = if (isBatchMode) ScannerLaserColor else Color.White

    BoxWithConstraints(modifier = modifier) {
        val maxSide = minOf(maxWidth, maxHeight)
        val frameSize = (maxSide * 0.66f).coerceIn(210.dp, 290.dp)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val fw = frameSize.toPx()
            val fh = fw
            val left = (size.width - fw) / 2f
            val top = (size.height - fh) / 2f - size.height * 0.04f
            val cornerR = 24.dp.toPx()

            // Dark scrim with cutout
            val scrimPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    RoundRect(
                        rect = Rect(left, top, left + fw, top + fh),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                    ),
                )
            }
            drawPath(path = scrimPath, color = Color.Black.copy(alpha = 0.50f))

            // Corner brackets
            val strokeW = 4.dp.toPx()
            val seg = 30.dp.toPx()
            val arcR = 18.dp.toPx()

            val tl = Path().apply {
                moveTo(left, top + seg)
                lineTo(left, top + arcR)
                quadraticTo(left, top, left + arcR, top)
                lineTo(left + seg, top)
            }
            val tr = Path().apply {
                moveTo(left + fw - seg, top)
                lineTo(left + fw - arcR, top)
                quadraticTo(left + fw, top, left + fw, top + arcR)
                lineTo(left + fw, top + seg)
            }
            val bl = Path().apply {
                moveTo(left, top + fh - seg)
                lineTo(left, top + fh - arcR)
                quadraticTo(left, top + fh, left + arcR, top + fh)
                lineTo(left + seg, top + fh)
            }
            val br = Path().apply {
                moveTo(left + fw - seg, top + fh)
                lineTo(left + fw - arcR, top + fh)
                quadraticTo(left + fw, top + fh, left + fw, top + fh - arcR)
                lineTo(left + fw, top + fh - seg)
            }
            val strokeStyle = Stroke(width = strokeW, cap = StrokeCap.Round)
            drawPath(tl, bracketColor, style = strokeStyle)
            drawPath(tr, bracketColor, style = strokeStyle)
            drawPath(bl, bracketColor, style = strokeStyle)
            drawPath(br, bracketColor, style = strokeStyle)

            // Animated horizontal optical laser line
            val ly = top + fh * laserProgress
            val laserPad = 14.dp.toPx()
            val glowHeight = 14.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ScannerLaserColor.copy(alpha = 0.35f), Color.Transparent),
                    startY = ly - glowHeight / 2f,
                    endY = ly + glowHeight / 2f,
                ),
                topLeft = Offset(left + laserPad, ly - glowHeight / 2f),
                size = Size(fw - laserPad * 2f, glowHeight),
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, ScannerLaserColor, Color.White, ScannerLaserColor, Color.Transparent),
                    startX = left + laserPad,
                    endX = left + fw - laserPad,
                ),
                start = Offset(left + laserPad, ly),
                end = Offset(left + fw - laserPad, ly),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun CameraFallbackView(
    cameraUnavailable: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickGallery: () -> Unit,
    onOpenManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .padding(horizontal = 28.dp)
            .widthIn(max = 440.dp),
    ) {
        OfflineStatusPill()
        Spacer(Modifier.height(24.dp))
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(88.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_camera),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(24.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (cameraUnavailable) {
                stringResource(R.string.scanner_title)
            } else {
                stringResource(R.string.scanner_permission_title)
            },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                if (cameraUnavailable) R.string.scanner_camera_unavailable else R.string.scanner_permission_desc,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (!cameraUnavailable) {
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("permission_request_button"),
            ) {
                Text(stringResource(R.string.scanner_permission_button))
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenAppSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(stringResource(R.string.scanner_permission_settings))
            }
            Spacer(Modifier.height(16.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalButton(
                onClick = onPickGallery,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("fallback_gallery_button"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_photo_gallery),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.scanner_gallery))
            }
            FilledTonalButton(
                onClick = onOpenManual,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("fallback_manual_button"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.scanner_manual))
            }
        }
    }
}
