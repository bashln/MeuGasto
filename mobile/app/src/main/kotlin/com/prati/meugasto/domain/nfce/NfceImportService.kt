package com.prati.meugasto.domain.nfce

import com.prati.meugasto.domain.nfce.parser.NfceHtmlParsers
import kotlinx.coroutines.CancellationException

sealed interface NfceImportOutcome {
    data class Imported(val data: NfceScrapedData) : NfceImportOutcome
    data class NeedsHumanVerification(val url: String, val reason: BlockReason) : NfceImportOutcome
    data class Failed(val error: NfceScrapeException) : NfceImportOutcome
}

/**
 * Pipeline única de importação: resolve a UF pela chave, escolhe o portal,
 * busca por GET ou delega ao WebView, e parseia pelo layout da família.
 */
class NfceImportService(
    private val fetcher: NfceFetcher = HttpNfceFetcher()
) {
    suspend fun import(rawUrl: String): NfceImportOutcome {
        val (qr, spec, url) = try {
            resolve(rawUrl)
        } catch (e: NfceScrapeException) {
            return NfceImportOutcome.Failed(e)
        }

        if (spec.fetchMode == NfceFetchMode.WEBVIEW) {
            return NfceImportOutcome.NeedsHumanVerification(url, BlockReason.BrowserRequired)
        }

        val page = try {
            fetcher.fetch(url, spec)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NfceScrapeException) {
            return NfceImportOutcome.Failed(e)
        } catch (e: Exception) {
            return NfceImportOutcome.Failed(
                NfceScrapeException.NetworkFailure("Falha de comunicação com o portal da SEFAZ.", e)
            )
        }

        NfceBlockDetector.detect(page.status, page.body)?.let { reason ->
            return NfceImportOutcome.NeedsHumanVerification(url, reason)
        }

        return try {
            NfceImportOutcome.Imported(parseBody(page.body, qr, spec))
        } catch (e: Exception) {
            NfceImportOutcome.NeedsHumanVerification(url, BlockReason.ParseMismatch)
        }
    }

    /** Usado depois que o WebView entrega o HTML do portal. */
    fun importHtml(html: String, rawUrl: String): Result<NfceScrapedData> = try {        val (qr, spec, _) = resolve(rawUrl)
        Result.success(parseBody(html, qr, spec))
    } catch (e: NfceScrapeException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(NfceScrapeException.ParseFailure(e.message ?: "Não foi possível extrair os itens da nota fiscal.", e))
    }

    /** Hosts que o WebView pode navegar para a UF da nota. */
    fun allowedHostsFor(rawUrl: String): List<String> = runCatching {
        val qr = NfceQrCodeParser.parse(rawUrl)
        NfcePortalCatalog.byUf(qr.uf)?.let(NfcePortalCatalog::allowedHosts).orEmpty()
    }.getOrDefault(emptyList())

    private fun parseBody(html: String, qr: NfceQrCode, spec: NfcePortalSpec): NfceScrapedData =
        try {
            NfceHtmlParsers.forLayout(spec.layout).parse(html, qr)
        } catch (e: NfceScrapeException) {
            throw e
        } catch (e: Exception) {
            throw NfceScrapeException.ParseFailure(
                e.message ?: "Não foi possível extrair os itens da nota fiscal.",
                e
            )
        }

    private fun resolve(rawUrl: String): Triple<NfceQrCode, NfcePortalSpec, String> {
        val qr = NfceQrCodeParser.parse(rawUrl)
        val spec = NfcePortalCatalog.byUf(qr.uf)
            ?: throw NfceScrapeException.UnsupportedState(qr.uf, NfcePortalCatalog.supportedUfs())

        if (!NfcePortalCatalog.accepts(spec, rawUrl)) {
            throw NfceScrapeException.InvalidUrl(
                "QR Code aponta para um portal que não pertence ao estado ${qr.uf}."
            )
        }

        return Triple(qr, spec, NfcePortalCatalog.promoteToHttps(rawUrl, spec))
    }
}
