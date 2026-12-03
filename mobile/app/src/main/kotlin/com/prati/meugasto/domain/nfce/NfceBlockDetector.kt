package com.prati.meugasto.domain.nfce

/** Motivo pelo qual o portal não entregou o DANFE para leitura automática. */
enum class BlockReason { Waf, JavaScriptRequired, Captcha, ParseMismatch, BrowserRequired }

/**
 * Distingue página de bloqueio de página de nota fiscal.
 *
 * O status sozinho não basta: a SEFAZ-SP responde 200 com "Request Rejected"
 * quando o WAF barra o cliente. Por isso os marcadores de corpo vêm primeiro.
 */
object NfceBlockDetector {
    private val captchaMarkers = listOf("captcha", "cf-chl", "just a moment")
    private val javascriptMarkers = listOf("enable javascript", "habilite o javascript")
    private val wafMarkers = listOf(
        "request rejected",
        "the requested url was rejected",
        "access denied",
        "support id"
    )
    private val blockedStatuses = setOf(403, 429, 503)

    fun detect(status: Int, body: String): BlockReason? {
        val normalized = body.lowercase()
        return when {
            captchaMarkers.any(normalized::contains) -> BlockReason.Captcha
            javascriptMarkers.any(normalized::contains) -> BlockReason.JavaScriptRequired
            wafMarkers.any(normalized::contains) -> BlockReason.Waf
            status in blockedStatuses -> BlockReason.Waf
            else -> null
        }
    }
}
