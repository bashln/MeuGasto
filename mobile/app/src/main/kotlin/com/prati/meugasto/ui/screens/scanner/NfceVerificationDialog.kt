package com.prati.meugasto.ui.screens.scanner

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.http.SslError
import android.os.Build
import android.os.PersistableBundle
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prati.meugasto.domain.nfce.NfceScraperEngine
import com.prati.meugasto.domain.nfce.NfceWebViewPolicy
import com.prati.meugasto.ui.theme.AppShapes
import com.prati.meugasto.ui.theme.AppSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val INITIAL_LOAD_TIMEOUT_MS = 25_000L
private const val DOM_POLL_INTERVAL_MS = 1_500L
private const val MAX_CAPTURED_JS_LENGTH = 2 * 1024 * 1024

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NfceVerificationDialog(
    state: ScanState.HumanVerification,
    onHtmlCaptured: (html: String, currentUrl: String) -> Unit,
    onCancel: () -> Unit,
    onFailed: (ScanFailure) -> Unit
) {
    val currentOnHtmlCaptured by rememberUpdatedState(onHtmlCaptured)
    val currentOnFailed by rememberUpdatedState(onFailed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val isInitialUrlAllowed = remember(state.url, state.allowedHosts) {
        NfceWebViewPolicy.isAllowedTopLevelNavigation(state.url, state.allowedHosts)
    }
    val prefillScript = remember(state.prefillAccessKey, state.prefillSelectors) {
        state.prefillAccessKey?.let { key ->
            NfceWebViewPolicy.buildPrefillAccessKeyScript(key, state.prefillSelectors)
        }
    }

    val sessionKey = state.url to state.prefillAccessKey
    var loadProgress by remember(sessionKey) { mutableIntStateOf(0) }
    var hasFinishedInitialLoad by remember(sessionKey) { mutableStateOf(false) }
    var isDisposed by remember(sessionKey) { mutableStateOf(false) }
    var prefillSucceeded by remember(sessionKey) { mutableStateOf(false) }
    var copiedKeyFeedback by remember(sessionKey) { mutableStateOf(false) }
    val webViewRef = remember(sessionKey) { mutableStateOf<WebView?>(null) }

    fun attemptPrefill(webView: WebView) {
        val script = prefillScript ?: return
        if (isDisposed || prefillSucceeded) return
        webView.evaluateJavascript(script) { raw ->
            if (!isDisposed && raw?.trim() == "true") {
                prefillSucceeded = true
            }
        }
    }

    fun captureHtmlIfAllowed(webView: WebView, url: String) {
        if (isDisposed) return
        if (!NfceWebViewPolicy.isAllowedTopLevelNavigation(url, state.allowedHosts)) return
        val captureJs = if (state.prefillAccessKey != null) {
            NfceWebViewPolicy.CAPTURE_HTML_DOCS_JS
        } else {
            "document.documentElement.outerHTML"
        }
        webView.evaluateJavascript(captureJs) { raw ->
            if (isDisposed || raw == null || raw.length > MAX_CAPTURED_JS_LENGTH) {
                return@evaluateJavascript
            }
            coroutineScope.launch(Dispatchers.Default) {
                val docs = if (state.prefillAccessKey != null) {
                    NfceWebViewPolicy.decodeJsEvaluatedHtmlDocuments(raw)
                } else {
                    listOfNotNull(NfceWebViewPolicy.decodeJsEvaluatedHtml(raw))
                }
                if (docs.isEmpty()) return@launch
                withContext(Dispatchers.Main.immediate) {
                    for (html in docs) {
                        if (isDisposed) break
                        currentOnHtmlCaptured(html, url)
                    }
                }
            }
        }
    }

    LaunchedEffect(sessionKey, isInitialUrlAllowed) {
        if (!isInitialUrlAllowed) {
            currentOnFailed(ScanFailure.InvalidQrCode)
            return@LaunchedEffect
        }
        delay(INITIAL_LOAD_TIMEOUT_MS)
        if (!hasFinishedInitialLoad) {
            currentOnFailed(ScanFailure.VerificationTimedOut)
        }
    }

    LaunchedEffect(sessionKey, hasFinishedInitialLoad) {
        if (!hasFinishedInitialLoad) return@LaunchedEffect
        while (!isDisposed) {
            delay(DOM_POLL_INTERVAL_MS)
            val webView = webViewRef.value ?: break
            val activeUrl = webView.url ?: continue
            attemptPrefill(webView)
            captureHtmlIfAllowed(webView, activeUrl)
        }
    }

    DisposableEffect(sessionKey) {
        onDispose {
            isDisposed = true
            webViewRef.value?.let { webView ->
                webView.webChromeClient = null
                webView.webViewClient = WebViewClient()
                webView.stopLoading()
                webView.clearCache(true)
                webView.clearHistory()
                webView.clearFormData()
                WebStorage.getInstance().deleteAllData()
                CookieManager.getInstance().removeAllCookies(null)
                webView.destroy()
            }
            webViewRef.value = null
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .imePadding()
                .padding(horizontal = AppSpacing.LG)
                .widthIn(max = 520.dp),
            shape = AppShapes.ExtraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSpacing.XL)
            ) {
                Text(
                    text = if (state.prefillAccessKey != null) {
                        "Consulta na SEFAZ (${state.stateUf})"
                    } else {
                        "Verificação da SEFAZ (${state.stateUf})"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(AppSpacing.XS))
                Text(
                    text = when {
                        state.prefillAccessKey == null ->
                            "Conclua a verificação abaixo para liberar a leitura da nota."
                        prefillSucceeded ->
                            "A chave foi preenchida abaixo. Resolva a verificação e toque em Consultar."
                        else ->
                            "Copie a chave abaixo e cole no campo do portal para consultar."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(AppSpacing.LG))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .semantics { contentDescription = "Área de verificação do portal da SEFAZ" },
                    shape = AppShapes.Medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        key(sessionKey) {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(AppShapes.Medium),
                                factory = { context ->
                                    WebView(context).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                                        settings.userAgentString = NfceScraperEngine.MOBILE_USER_AGENT

                                        val cookieManager = CookieManager.getInstance()
                                        cookieManager.setAcceptCookie(true)
                                        cookieManager.setAcceptThirdPartyCookies(this, true)

                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                if (!isDisposed) {
                                                    loadProgress = newProgress.coerceIn(0, 100)
                                                }
                                            }
                                        }

                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val req = request ?: return true
                                                if (!req.isForMainFrame) return false
                                                val targetUrl = req.url?.toString() ?: return true
                                                return !NfceWebViewPolicy.isAllowedTopLevelNavigation(
                                                    targetUrl,
                                                    state.allowedHosts
                                                )
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                if (isDisposed || view == null || url == null) return
                                                if (!NfceWebViewPolicy.isAllowedTopLevelNavigation(url, state.allowedHosts)) {
                                                    return
                                                }
                                                hasFinishedInitialLoad = true
                                                attemptPrefill(view)
                                                captureHtmlIfAllowed(view, url)
                                            }

                                            override fun onReceivedHttpError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                errorResponse: WebResourceResponse?
                                            ) {
                                                if (isDisposed || request?.isForMainFrame != true) return
                                                val status = errorResponse?.statusCode ?: return
                                                if (status >= 400 && status != 403 && status != 429 && status != 503) {
                                                    currentOnFailed(ScanFailure.NetworkError)
                                                }
                                            }

                                            override fun onReceivedError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                error: WebResourceError?
                                            ) {
                                                if (isDisposed || request?.isForMainFrame != true) return
                                                if (error?.description?.toString()?.contains("ERR_ABORTED", ignoreCase = true) == true) {
                                                    return
                                                }
                                                currentOnFailed(ScanFailure.NetworkError)
                                            }

                                            override fun onReceivedSslError(
                                                view: WebView?,
                                                handler: SslErrorHandler?,
                                                error: SslError?
                                            ) {
                                                handler?.cancel()
                                                if (!isDisposed) {
                                                    currentOnFailed(ScanFailure.NetworkError)
                                                }
                                            }
                                        }

                                        webViewRef.value = this
                                        if (isInitialUrlAllowed) {
                                            loadUrl(state.url)
                                        }
                                    }
                                }
                            )
                        }

                        val progressModifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = "Carregando página de verificação da SEFAZ"
                            }

                        when {
                            !hasFinishedInitialLoad && loadProgress == 0 -> {
                                LinearProgressIndicator(
                                    modifier = progressModifier,
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }

                            loadProgress in 1..99 -> {
                                LinearProgressIndicator(
                                    progress = { loadProgress / 100f },
                                    modifier = progressModifier,
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.MD))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (state.prefillAccessKey != null) {
                        Arrangement.SpaceBetween
                    } else {
                        Arrangement.End
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.prefillAccessKey != null) {
                        TextButton(
                            onClick = {
                                copySensitiveAccessKey(context, state.prefillAccessKey)
                                copiedKeyFeedback = true
                            }
                        ) {
                            Text(
                                text = if (copiedKeyFeedback) "Chave copiada" else "Copiar chave",
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                    }
                    TextButton(onClick = onCancel) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}

private fun copySensitiveAccessKey(context: Context, accessKey: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText("Chave NFC-e", accessKey)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    manager.setPrimaryClip(clip)
}
