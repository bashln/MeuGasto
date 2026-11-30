package com.prati.meugasto.ui.screens.scanner

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prati.meugasto.domain.nfce.NfceScraperEngine
import com.prati.meugasto.domain.nfce.NfceWebViewPolicy
import com.prati.meugasto.ui.theme.AppShapes
import com.prati.meugasto.ui.theme.AppSpacing
import kotlinx.coroutines.delay

private const val INITIAL_LOAD_TIMEOUT_MS = 25_000L
private const val DOM_POLL_INTERVAL_MS = 1_500L
private const val OUTER_HTML_JS = "document.documentElement.outerHTML"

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

    var loadProgress by remember(state.url) { mutableIntStateOf(0) }
    var hasFinishedInitialLoad by remember(state.url) { mutableStateOf(false) }
    val webViewRef = remember(state.url) { mutableStateOf<WebView?>(null) }

    LaunchedEffect(state.url) {
        delay(INITIAL_LOAD_TIMEOUT_MS)
        if (!hasFinishedInitialLoad) {
            currentOnFailed(ScanFailure.VerificationTimedOut)
        }
    }

    LaunchedEffect(state.url, hasFinishedInitialLoad) {
        if (!hasFinishedInitialLoad) return@LaunchedEffect
        while (true) {
            delay(DOM_POLL_INTERVAL_MS)
            val webView = webViewRef.value ?: break
            val activeUrl = webView.url ?: continue
            if (!NfceWebViewPolicy.isAllowedTopLevelNavigation(activeUrl, state.allowedHosts)) continue
            webView.evaluateJavascript(OUTER_HTML_JS) { raw ->
                val html = NfceWebViewPolicy.decodeJsEvaluatedHtml(raw) ?: return@evaluateJavascript
                currentOnHtmlCaptured(html, activeUrl)
            }
        }
    }

    DisposableEffect(state.url) {
        onDispose {
            webViewRef.value?.let { webView ->
                webView.stopLoading()
                webView.webChromeClient = null
                webView.webViewClient = WebViewClient()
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
                .padding(horizontal = AppSpacing.LG)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.XL)
            ) {
                Text(
                    text = "Verificação da SEFAZ (${state.stateUf})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(AppSpacing.XS))
                Text(
                    text = "Conclua a verificação abaixo para liberar a leitura da nota.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(AppSpacing.LG))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    shape = AppShapes.Medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ) {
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
                                settings.userAgentString = NfceScraperEngine.MOBILE_USER_AGENT

                                val cookieManager = CookieManager.getInstance()
                                cookieManager.setAcceptCookie(true)
                                cookieManager.setAcceptThirdPartyCookies(this, true)

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress.coerceIn(0, 100)
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val req = request ?: return false
                                        if (!req.isForMainFrame) return false
                                        val targetUrl = req.url?.toString() ?: return true
                                        return !NfceWebViewPolicy.isAllowedTopLevelNavigation(
                                            targetUrl,
                                            state.allowedHosts
                                        )
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        hasFinishedInitialLoad = true
                                        if (view == null || url == null) return
                                        if (!NfceWebViewPolicy.isAllowedTopLevelNavigation(url, state.allowedHosts)) {
                                            return
                                        }
                                        view.evaluateJavascript(OUTER_HTML_JS) { raw ->
                                            val html = NfceWebViewPolicy.decodeJsEvaluatedHtml(raw)
                                                ?: return@evaluateJavascript
                                            currentOnHtmlCaptured(html, url)
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            currentOnFailed(ScanFailure.NetworkError)
                                        }
                                    }
                                }

                                webViewRef.value = this
                                if (NfceWebViewPolicy.isAllowedTopLevelNavigation(state.url, state.allowedHosts)) {
                                    loadUrl(state.url)
                                } else {
                                    currentOnFailed(ScanFailure.InvalidQrCode)
                                }
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacing.SM))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                ) {
                    when {
                        !hasFinishedInitialLoad && loadProgress == 0 -> {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }

                        loadProgress in 1..99 -> {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.MD))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancel) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}
