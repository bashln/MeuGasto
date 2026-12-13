package com.prati.meugasto.ui.screens.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.prati.meugasto.data.repository.PurchaseRepository
import com.prati.meugasto.domain.nfce.AccessKeyFrameStabilizer
import com.prati.meugasto.domain.nfce.NfceAccessKey
import com.prati.meugasto.domain.nfce.NfcePortalCatalog
import com.prati.meugasto.domain.nfce.NfceScrapedData
import com.prati.meugasto.domain.nfce.NfceUf
import com.prati.meugasto.ui.components.AppTopBar
import com.prati.meugasto.ui.components.MoneyText
import com.prati.meugasto.ui.theme.AppShapes
import com.prati.meugasto.ui.theme.AppSpacing
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanQrCodeScreen(
    repository: PurchaseRepository,
    onNavigateBack: () -> Unit,
    onPurchaseCreated: (Long) -> Unit,
    onPurchaseSaved: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel: ScanViewModel = viewModel(
        factory = viewModelFactory {
            initializer { ScanViewModel(repository) }
        }
    )
    val uiState by viewModel.state.collectAsState()
    val currentOnPurchaseCreated by rememberUpdatedState(onPurchaseCreated)
    val currentOnPurchaseSaved by rememberUpdatedState(onPurchaseSaved)

    LaunchedEffect(Unit) {
        viewModel.savedPurchases.collect { event ->
            currentOnPurchaseSaved(event.id)
            currentOnPurchaseCreated(event.id)
        }
    }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val textRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    var scanMode by rememberSaveable { mutableStateOf(ScanMode.QR_CODE) }
    var showManualKeyDialog by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            barcodeScanner.close()
            textRecognizer.close()
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val handleBack: () -> Unit = {
        when {
            uiState.isSaving -> Unit
            uiState.step is ScanState.Confirmation -> viewModel.cancelConfirmation()
            uiState.step is ScanState.HumanVerification -> viewModel.cancelVerification()
            else -> onNavigateBack()
        }
    }
    BackHandler(onBack = handleBack)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Escanear NFC-e",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigateBack = handleBack
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState.step) {
                is ScanState.Scanning -> {
                    CameraPreview(
                        hasCameraPermission = hasCameraPermission,
                        lifecycleOwner = lifecycleOwner,
                        cameraExecutor = cameraExecutor,
                        barcodeScanner = barcodeScanner,
                        textRecognizer = textRecognizer,
                        scanMode = scanMode,
                        isPaused = showManualKeyDialog,
                        onScanModeChange = { scanMode = it },
                        onQrDetected = viewModel::onQrDetected,
                        onAccessKeyDetected = viewModel::onAccessKeySubmitted,
                        onOpenManualKey = { showManualKeyDialog = true },
                        onError = viewModel::onCameraUnavailable,
                        permissionLauncher = permissionLauncher
                    )
                }

                is ScanState.Processing -> {
                    ScannerLoadingState("Extraindo dados da nota fiscal...")
                }

                is ScanState.HumanVerification -> {
                    ScannerLoadingState("Aguardando verificação da SEFAZ (${state.stateUf})...")
                    NfceVerificationDialog(
                        state = state,
                        onHtmlCaptured = viewModel::onVerificationHtmlCaptured,
                        onCancel = viewModel::cancelVerification,
                        onFailed = viewModel::onVerificationFailed
                    )
                }

                is ScanState.Confirmation -> {
                    ConfirmationScreen(
                        data = state.data,
                        isSaving = uiState.isSaving,
                        onConfirm = viewModel::confirmPurchase,
                        onCancel = viewModel::cancelConfirmation
                    )
                }

                is ScanState.Duplicate -> {
                    DuplicateReceiptScreen(
                        warning = state.warning,
                        onRetryVerification = viewModel::retryPriceVerification,
                        onViewPurchase = {
                            currentOnPurchaseSaved(state.purchaseId)
                            currentOnPurchaseCreated(state.purchaseId)
                        },
                        onScanAnother = viewModel::cancelConfirmation
                    )
                }

                is ScanState.Error -> {
                    ErrorScreen(
                        failure = state.failure,
                        onRetry = viewModel::retry,
                        onBack = onNavigateBack,
                        onUseAccessKey = if (state.failure is ScanFailure.InvalidQrCode ||
                            state.failure is ScanFailure.ReceiptParseFailed ||
                            state.failure is ScanFailure.InvalidAccessKey ||
                            state.failure is ScanFailure.CameraUnavailable
                        ) {
                            { showManualKeyDialog = true }
                        } else {
                            null
                        }
                    )
                }
            }

            if (showManualKeyDialog) {
                AccessKeyInputDialog(
                    onDismiss = { showManualKeyDialog = false },
                    onSubmit = { validKey ->
                        showManualKeyDialog = false
                        viewModel.onAccessKeySubmitted(validKey)
                    }
                )
            }
        }
    }
}

enum class ScanMode { QR_CODE, ACCESS_KEY }

@Composable
private fun ScannerLoadingState(message: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(AppSpacing.LG))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

sealed class ScanState {
    data object Scanning : ScanState()
    data object Processing : ScanState()
    data class HumanVerification(
        val url: String,
        val stateUf: String,
        val allowedHosts: List<String>,
        val prefillAccessKey: String? = null,
        val prefillSelectors: List<String> = emptyList()
    ) : ScanState()
    data class Confirmation(val data: NfceScrapedData) : ScanState()
    data class Duplicate(val purchaseId: Long, val warning: String? = null) : ScanState()
    data class Error(val failure: ScanFailure) : ScanState()
}

sealed interface ScanFailure {
    data object CameraUnavailable : ScanFailure
    data object InvalidQrCode : ScanFailure
    data class InvalidAccessKey(val reason: NfceAccessKey.InvalidReason) : ScanFailure
    data class UnsupportedState(
        val detectedUf: String?,
        val supportedUfs: List<String>
    ) : ScanFailure
    data object NetworkError : ScanFailure
    data object VerificationTimedOut : ScanFailure
    data object ReceiptParseFailed : ScanFailure
    data object SaveFailed : ScanFailure
}

internal fun mapScrapeFailure(error: Throwable): ScanFailure = when (error) {
    is com.prati.meugasto.domain.nfce.NfceScrapeException.UnsupportedState ->
        ScanFailure.UnsupportedState(error.detectedUf, error.supportedUfs)
    is com.prati.meugasto.domain.nfce.NfceScrapeException.InvalidUrl ->
        ScanFailure.InvalidQrCode
    is com.prati.meugasto.domain.nfce.NfceScrapeException.NetworkFailure ->
        ScanFailure.NetworkError
    is com.prati.meugasto.domain.nfce.NfceScrapeException.ParseFailure ->
        ScanFailure.ReceiptParseFailed
    else -> ScanFailure.NetworkError
}

internal fun scanFailureCopy(failure: ScanFailure): Pair<String, String> = when (failure) {
    ScanFailure.CameraUnavailable -> "Não foi possível iniciar a câmera" to
        "Verifique se o MeuGasto tem permissão para usar a câmera e tente novamente."
    ScanFailure.InvalidQrCode -> "QR Code não reconhecido" to
        "Este código não aponta para uma nota fiscal eletrônica. Escaneie o QR Code impresso no cupom ou use a chave de acesso."
    is ScanFailure.InvalidAccessKey -> when (failure.reason) {
        NfceAccessKey.InvalidReason.NOT_NFCE_MODEL -> "Chave não é de NFC-e" to
            "A chave informada não pertence a uma NFC-e (modelo 65). Confira se é um cupom fiscal de consumidor."
        NfceAccessKey.InvalidReason.INVALID_CHECK_DIGIT -> "Chave de acesso inválida" to
            "O dígito verificador não confere. Verifique os 44 números impressos na nota."
        else -> "Chave de acesso inválida" to
            "Informe os 44 dígitos da chave de acesso impressa no cupom fiscal."
    }
    is ScanFailure.UnsupportedState -> {
        val supported = failure.supportedUfs.sorted().joinToString(", ")
        val title = if (failure.detectedUf != null) {
            "Nota de ${failure.detectedUf} ainda não suportada"
        } else {
            "Estado ainda não suportado"
        }
        title to "O MeuGasto já lê notas de $supported. Novos estados são adicionados aos poucos."
    }
    ScanFailure.NetworkError -> "Não foi possível consultar a SEFAZ" to
        "Confira sua conexão e tente novamente. O portal do estado também pode estar indisponível."
    ScanFailure.VerificationTimedOut -> "Tempo esgotado na verificação" to
        "O portal da SEFAZ demorou para responder. Tente escanear novamente."
    ScanFailure.ReceiptParseFailed -> "Não foi possível ler a NFC-e" to
        "O portal respondeu, mas os itens não puderam ser extraídos. Confira se o QR Code está legível e tente novamente."
    ScanFailure.SaveFailed -> "Não foi possível salvar a compra" to
        "Os dados foram lidos, mas não puderam ser gravados no aparelho. Tente novamente."
}

@Composable
fun CameraPreview(
    hasCameraPermission: Boolean,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    cameraExecutor: java.util.concurrent.ExecutorService,
    barcodeScanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    textRecognizer: TextRecognizer,
    scanMode: ScanMode,
    isPaused: Boolean,
    onScanModeChange: (ScanMode) -> Unit,
    onQrDetected: (String) -> Unit,
    onAccessKeyDetected: (String) -> Unit,
    onOpenManualKey: () -> Unit,
    onError: () -> Unit,
    permissionLauncher: androidx.activity.result.ActivityResultLauncher<String>
) {
    val context = LocalContext.current
    val cameraProviderRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val released = remember { AtomicBoolean(false) }
    val scanModeRef = remember { AtomicReference(scanMode) }
    val pausedRef = remember { AtomicBoolean(isPaused) }
    val currentOnQrDetected by rememberUpdatedState(onQrDetected)
    val currentOnAccessKeyDetected by rememberUpdatedState(onAccessKeyDetected)
    val keyStabilizer = remember { AccessKeyFrameStabilizer(requiredConfirmations = 2) }

    SideEffect {
        scanModeRef.set(scanMode)
        pausedRef.set(isPaused)
    }

    LaunchedEffect(scanMode, isPaused) {
        keyStabilizer.reset()
    }

    DisposableEffect(Unit) {
        onDispose {
            released.set(true)
            cameraProviderRef.value?.unbindAll()
            cameraProviderRef.value = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasCameraPermission) {
            val isProcessing = remember { AtomicBoolean(false) }
            val isFrameInFlight = remember { AtomicBoolean(false) }

            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    val mainExecutor = ContextCompat.getMainExecutor(ctx)

                    cameraProviderFuture.addListener({
                        if (released.get()) return@addListener
                        val cameraProvider = cameraProviderFuture.get()
                        cameraProviderRef.value = cameraProvider
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
                            val mediaImage = imageProxy.image
                            if (mediaImage == null || isProcessing.get() || pausedRef.get() || !isFrameInFlight.compareAndSet(false, true)) {
                                imageProxy.close()
                                return@setAnalyzer
                            }

                            val activeMode = scanModeRef.get()
                            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                            when (activeMode) {
                                ScanMode.QR_CODE -> {
                                    barcodeScanner.process(inputImage)
                                        .addOnSuccessListener(cameraExecutor) { barcodes ->
                                            if (pausedRef.get() || scanModeRef.get() != ScanMode.QR_CODE) return@addOnSuccessListener
                                            for (barcode in barcodes) {
                                                val rawValue = barcode.rawValue
                                                if (!rawValue.isNullOrBlank() &&
                                                    (rawValue.startsWith("http://") || rawValue.startsWith("https://")) &&
                                                    isProcessing.compareAndSet(false, true)
                                                ) {
                                                    mainExecutor.execute { currentOnQrDetected(rawValue) }
                                                    break
                                                }
                                            }
                                        }
                                        .addOnCompleteListener(cameraExecutor) {
                                            isFrameInFlight.set(false)
                                            imageProxy.close()
                                        }
                                }

                                ScanMode.ACCESS_KEY -> {
                                    textRecognizer.process(inputImage)
                                        .addOnSuccessListener(cameraExecutor) { visionText ->
                                            if (pausedRef.get() || scanModeRef.get() != ScanMode.ACCESS_KEY) return@addOnSuccessListener
                                            val extracted = NfceAccessKey.extractFromText(visionText.text)
                                            val confirmed = keyStabilizer.observe(extracted)
                                            if (confirmed != null && isProcessing.compareAndSet(false, true)) {
                                                mainExecutor.execute { currentOnAccessKeyDetected(confirmed) }
                                            }
                                        }
                                        .addOnCompleteListener(cameraExecutor) {
                                            isFrameInFlight.set(false)
                                            imageProxy.close()
                                        }
                                }
                            }
                        }

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageAnalysis
                            )
                        } catch (_: Exception) {
                            onError()
                        }
                    }, mainExecutor)

                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            QrScanOverlay(
                modifier = Modifier.fillMaxSize(),
                frameColor = MaterialTheme.colorScheme.primary,
                wideFrame = scanMode == ScanMode.ACCESS_KEY
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSpacing.XL),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.SM),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = scanMode == ScanMode.QR_CODE,
                        onClick = { onScanModeChange(ScanMode.QR_CODE) },
                        label = { Text("QR Code") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Black.copy(alpha = 0.65f),
                            labelColor = Color.White,
                            iconColor = Color.White,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    FilterChip(
                        selected = scanMode == ScanMode.ACCESS_KEY,
                        onClick = { onScanModeChange(ScanMode.ACCESS_KEY) },
                        label = { Text("Chave (44 dígitos)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.TextFields,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Black.copy(alpha = 0.65f),
                            labelColor = Color.White,
                            iconColor = Color.White,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacing.SM))

                Card(
                    shape = AppShapes.Medium,
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Black.copy(alpha = 0.75f)
                    )
                ) {
                    Text(
                        text = if (scanMode == ScanMode.QR_CODE) {
                            "Aponte a câmera para o QR Code da NFC-e"
                        } else {
                            "Enquadre os 44 dígitos da Chave de Acesso"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(AppSpacing.LG)
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacing.SM))

                FilledTonalButton(onClick = onOpenManualKey) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AppSpacing.SM))
                    Text("Digitar ou colar chave")
                }

                Spacer(modifier = Modifier.height(AppSpacing.MD))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSpacing.XL),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(AppSpacing.LG))
                Text(
                    text = "Permissão de câmera necessária para ler QR Codes ou a chave de acesso pela câmera.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(AppSpacing.LG))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Conceder Permissão")
                }
                Spacer(modifier = Modifier.height(AppSpacing.SM))
                OutlinedButton(onClick = onOpenManualKey) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AppSpacing.SM))
                    Text("Digitar chave de acesso")
                }
                TextButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text("Abrir Ajustes do App")
                }
            }
        }
    }
}

/**
 * Overlay de guia de escaneamento: moldura quadrada (QR Code) ou horizontal
 * (Chave de Acesso de 44 dígitos) com escurecimento externo e linha pulsante.
 */
@Composable
fun QrScanOverlay(
    modifier: Modifier = Modifier,
    frameColor: Color = Color.White,
    wideFrame: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "qr-scan-line")
    val lineAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr-scan-line-alpha"
    )

    Canvas(modifier = modifier) {
        val frameWidth = if (wideFrame) size.width * 0.90f else min(size.width, size.height) * 0.64f
        val frameHeight = if (wideFrame) min(size.height * 0.16f, frameWidth * 0.34f) else frameWidth
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2f - frameHeight * 0.10f
        val right = left + frameWidth
        val bottom = top + frameHeight
        val cornerLength = min(frameWidth, frameHeight) * (if (wideFrame) 0.28f else 0.14f)
        val strokeWidth = 4.dp.toPx()
        val scrimColor = Color.Black.copy(alpha = 0.45f)

        // Escurece a área fora da moldura para direcionar o foco
        drawRect(color = scrimColor, topLeft = Offset(0f, 0f), size = Size(size.width, top))
        drawRect(color = scrimColor, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
        drawRect(color = scrimColor, topLeft = Offset(0f, top), size = Size(left, frameHeight))
        drawRect(color = scrimColor, topLeft = Offset(right, top), size = Size(size.width - right, frameHeight))

        fun corner(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = frameColor,
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        // Cantos da moldura
        corner(left, top, left + cornerLength, top)
        corner(left, top, left, top + cornerLength)
        corner(right, top, right - cornerLength, top)
        corner(right, top, right, top + cornerLength)
        corner(left, bottom, left + cornerLength, bottom)
        corner(left, bottom, left, bottom - cornerLength)
        corner(right, bottom, right - cornerLength, bottom)
        corner(right, bottom, right, bottom - cornerLength)

        // Linha de leitura pulsante ao centro
        val centerY = top + frameHeight / 2f
        drawLine(
            color = frameColor.copy(alpha = lineAlpha),
            start = Offset(left + cornerLength, centerY),
            end = Offset(right - cornerLength, centerY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun AccessKeyInputDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var digits by rememberSaveable { mutableStateOf("") }
    val validation = remember(digits) {
        if (digits.length == NfceAccessKey.LENGTH) NfceAccessKey.validate(digits) else null
    }
    val portalSpec = remember(validation) {
        (validation as? NfceAccessKey.ValidationResult.Valid)?.let { NfcePortalCatalog.byUf(it.uf) }
    }
    val isUnsupportedUf = validation is NfceAccessKey.ValidationResult.Valid &&
        portalSpec?.accessKeyLookupUrl.isNullOrBlank()
    val helperText = when {
        digits.length < NfceAccessKey.LENGTH ->
            "${digits.length}/${NfceAccessKey.LENGTH} dígitos (faltam ${NfceAccessKey.LENGTH - digits.length})"
        validation is NfceAccessKey.ValidationResult.Valid && isUnsupportedUf -> {
            val supported = NfcePortalCatalog.accessKeySupportedUfs().sorted().joinToString(", ")
            "Estado ${validation.uf} ainda não suportado. Disponíveis: $supported."
        }
        validation is NfceAccessKey.ValidationResult.Valid && portalSpec != null -> {
            val suffix = if (portalSpec.validated) "" else " • em teste"
            "Chave válida • ${NfceUf.name(validation.uf)} (${validation.uf})$suffix"
        }
        validation is NfceAccessKey.ValidationResult.Invalid -> when (validation.reason) {
            NfceAccessKey.InvalidReason.NOT_NFCE_MODEL ->
                if (NfceAccessKey.isNotNfceNfeModel(digits)) {
                    "Esta chave é de NF-e (modelo 55), não de NFC-e (modelo 65)."
                } else {
                    "Esta chave não corresponde a uma NFC-e (modelo 65)."
                }
            NfceAccessKey.InvalidReason.INVALID_CHECK_DIGIT ->
                "Dígito verificador inválido. Confira os números digitados."
            NfceAccessKey.InvalidReason.UNKNOWN_UF ->
                "Estado (UF) não reconhecido nos 2 primeiros dígitos."
            NfceAccessKey.InvalidReason.INVALID_MONTH ->
                "Mês de emissão inválido na chave."
            NfceAccessKey.InvalidReason.WRONG_LENGTH ->
                "A chave deve conter exatamente 44 dígitos."
        }
        else -> ""
    }
    val isError = validation is NfceAccessKey.ValidationResult.Invalid || isUnsupportedUf
    val canSubmit = validation is NfceAccessKey.ValidationResult.Valid && !isUnsupportedUf

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chave de acesso da NFC-e") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.SM)
            ) {
                Text(
                    text = "Digite ou cole os 44 números impressos acima do QR Code. A consulta abrirá o portal oficial da SEFAZ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = digits,
                    onValueChange = { updated ->
                        digits = NfceAccessKey.sanitize(updated).take(NfceAccessKey.LENGTH)
                    },
                    visualTransformation = AccessKeyVisualTransformation,
                    label = { Text("Chave de 44 dígitos") },
                    placeholder = { Text("4326 1204 7840 ...") },
                    isError = isError,
                    supportingText = {
                        Text(
                            text = helperText,
                            color = when {
                                isError -> MaterialTheme.colorScheme.error
                                canSubmit -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(digits) },
                enabled = canSubmit
            ) {
                Text("Consultar na SEFAZ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private object AccessKeyVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val formatted = NfceAccessKey.format(raw)
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, raw.length)
                if (clamped == 0) return 0
                val spacesBefore = (clamped - 1) / 4
                return (clamped + spacesBefore).coerceAtMost(formatted.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, formatted.length)
                val spacesBefore = clamped / 5
                return (clamped - spacesBefore).coerceIn(0, raw.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

@Composable
fun ConfirmationScreen(
    data: NfceScrapedData,
    isSaving: Boolean = false,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val displayDate = remember(data.date) {
        val parts = data.date.split("-")
        if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else data.date
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.LG),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.SM)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.Medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(AppSpacing.LG)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = data.supermarket.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = AppShapes.Full,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = data.supermarket.type.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = AppSpacing.SM, vertical = AppSpacing.XS)
                                )
                            }
                        }
                        if (data.supermarket.cnpj != null) {
                            Text(
                                text = "CNPJ: ${data.supermarket.cnpj}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "Data: $displayDate",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(AppSpacing.SM))
                Text(
                    text = "${data.items.size} itens encontrados",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(data.items) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.Small,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.MD),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val unitPriceText = remember(item) {
                                val quantity = if (item.quantity % 1.0 == 0.0) {
                                    item.quantity.toLong().toString()
                                } else {
                                    item.quantity.toString().replace('.', ',')
                                }
                                if (item.quantity != 1.0 && item.quantity > 0.0) {
                                    val formatted = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("pt", "BR")).format(item.unitPrice)
                                    "$quantity ${item.unit} • $formatted / ${item.unit}"
                                } else {
                                    "$quantity ${item.unit}"
                                }
                            }
                            Text(
                                text = unitPriceText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MoneyText(
                            value = item.price,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(AppSpacing.LG))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.Medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.LG)
                    ) {
                        val discount = data.declaredDiscount
                        if (discount != null && discount > 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Desconto",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                MoneyText(
                                    value = -discount,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(AppSpacing.XS))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            MoneyText(
                                value = data.totalPrice,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(AppSpacing.LG))
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.LG),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.MD)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Escanear Novamente")
                }
                Button(
                    onClick = onConfirm,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.Check, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(AppSpacing.SM))
                    Text(if (isSaving) "Salvando..." else "Salvar")
                }
            }
        }
    }
}

@Composable
fun DuplicateReceiptScreen(
    onViewPurchase: () -> Unit,
    onScanAnother: () -> Unit,
    warning: String? = null,
    onRetryVerification: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppSpacing.XL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(AppSpacing.MD))
        Text(
            text = "Nota já registrada",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(AppSpacing.SM))
        Text(
            text = "Esta compra já está no seu histórico. Nada foi duplicado.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (warning != null) {
            Spacer(modifier = Modifier.height(AppSpacing.MD))
            Text(text = warning, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onRetryVerification) { Text("Tentar verificar preços") }
        }
        Spacer(modifier = Modifier.height(AppSpacing.XL))
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.MD)) {
            OutlinedButton(onClick = onScanAnother) {
                Text("Escanear outra")
            }
            Button(onClick = onViewPurchase) {
                Text("Ver compra")
            }
        }
    }
}

@Composable
fun ErrorScreen(
    failure: ScanFailure,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onUseAccessKey: (() -> Unit)? = null
) {
    val (title, guidance) = scanFailureCopy(failure)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppSpacing.XL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(AppSpacing.SM))
        Text(
            text = guidance,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(AppSpacing.XL))
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.MD)) {
            OutlinedButton(onClick = onBack) {
                Text("Voltar")
            }
            Button(onClick = onRetry) {
                Text("Tentar Novamente")
            }
        }
        if (onUseAccessKey != null) {
            Spacer(modifier = Modifier.height(AppSpacing.SM))
            TextButton(onClick = onUseAccessKey) {
                Text("Usar chave de acesso (44 dígitos)")
            }
        }
    }
}
