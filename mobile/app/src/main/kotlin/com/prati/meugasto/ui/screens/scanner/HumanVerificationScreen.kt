package com.prati.meugasto.ui.screens.scanner

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.prati.meugasto.domain.nfce.BlockReason
import com.prati.meugasto.ui.theme.AppSpacing
import org.json.JSONTokener

/**
 * Leitura assistida: carrega o próprio portal da SEFAZ no WebView, deixa o
 * usuário concluir a verificação (ou captcha) e devolve o HTML renderizado
 * para o mesmo parser do caminho HTTP.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HumanVerificationScreen(
    url: String,
    reason: BlockReason,
    allowedHosts: List<String>,
    onDone: (String) -> Unit,
    onCancel: () -> Unit
) {
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = reasonCopy(reason),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AppSpacing.LG, vertical = AppSpacing.SM)
        )

        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val host = request.url.host?.lowercase().orEmpty()
                            val allowed = allowedHosts.any { it.equals(host, ignoreCase = true) }
                            return !allowed
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            isLoading = true
                            loadFailed = false
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                loadFailed = true
                                isLoading = false
                            }
                        }
                    }

                    loadUrl(url)
                    webViewRef = this
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.destroy()
            }
        )

        if (isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.SM),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator()
            }
        }

        if (loadFailed) {
            Text(
                text = "Não foi possível carregar o portal da SEFAZ. Confira sua conexão.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = AppSpacing.LG)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.LG),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.SM)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    val webView = webViewRef ?: return@Button
                    webView.evaluateJavascript(COLLECT_HTML_JS) { result ->
                        val html = decodeJavascriptString(result)
                        if (!html.isNullOrBlank()) onDone(html)
                    }
                },
                enabled = !isLoading && !loadFailed,
                modifier = Modifier.weight(2f)
            ) {
                Text("Concluir leitura")
            }
        }
        Spacer(modifier = Modifier.height(AppSpacing.SM))
    }
}

private fun reasonCopy(reason: BlockReason): String = when (reason) {
    BlockReason.BrowserRequired,
    BlockReason.JavaScriptRequired -> "Este estado abre a nota em uma página interativa. Confirme os dados abaixo e toque em Concluir leitura."
    BlockReason.Captcha -> "O portal pediu uma verificação. Resolva na tela e toque em Concluir leitura."
    BlockReason.Waf -> "O portal bloqueou a leitura automática. Confirme a nota na tela e toque em Concluir leitura."
    BlockReason.ParseMismatch -> "A página abriu em outro formato. Confirme a nota na tela e toque em Concluir leitura."
}

/**
 * Junta o documento principal e iframes same-origin. O WebView devolve a
 * string já codificada em JSON, por isso o decode no Kotlin.
 */
private const val COLLECT_HTML_JS = """
(function () {
  var parts = [];
  try { parts.push(document.documentElement.outerHTML); } catch (e) {}
  var frames = document.querySelectorAll('iframe');
  for (var i = 0; i < frames.length; i++) {
    try {
      var doc = frames[i].contentDocument;
      if (doc && doc.documentElement) parts.push(doc.documentElement.outerHTML);
    } catch (e) {}
  }
  return parts.join('\n');
})()
"""

internal fun decodeJavascriptString(raw: String?): String? {
    if (raw.isNullOrBlank() || raw == "null") return null
    return runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull()
}
