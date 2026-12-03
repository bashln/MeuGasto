package com.prati.meugasto.domain.nfce

import java.net.URLDecoder

/**
 * Dados de identificação extraídos do QR Code da NFC-e (versão 2 ou 3).
 *
 * O parâmetro `p` carrega `chave|versao|ambiente|...`; os valores podem vir
 * crus (com `|`) ou percent-encoded, e alguns portais usam `chNFe`.
 */
data class NfceQrCode(
    val accessKey: String,
    val uf: String,
    val rawUrl: String,
    val version: Int?
)

object NfceQrCodeParser {
    private val explicitParam = Regex("""[?&](?:p|chNFe)=([^&#]*)""")
    private val accessKeyAnywhere = Regex("""\b\d{44}\b""")
    private val validAccessKey = Regex("""^\d{44}$""")
    private const val HOMOLOGATION_ENVIRONMENT = 2

    fun parse(rawUrl: String): NfceQrCode {
        val url = rawUrl.trim()
        val paramValue = explicitParam.find(url)?.groupValues?.get(1)?.let(::percentDecode)
        val tokens = paramValue?.split('|')

        val tokenKey = tokens?.firstOrNull()?.takeIf(validAccessKey::matches)
        val accessKey = tokenKey
            ?: accessKeyAnywhere.find(url)?.value
            ?: throw NfceScrapeException.InvalidUrl("QR Code sem chave de acesso NFC-e válida.")

        val environment = tokens?.getOrNull(2)?.trim()?.toIntOrNull()
        if (environment == HOMOLOGATION_ENVIRONMENT) {
            throw NfceScrapeException.InvalidUrl("QR Code de homologação não é aceito.")
        }

        val uf = NfceUf.fromAccessKey(accessKey)
            ?: throw NfceScrapeException.InvalidUrl("UF desconhecida na chave da NFC-e.")

        return NfceQrCode(
            accessKey = accessKey,
            uf = uf,
            rawUrl = url,
            version = tokens?.getOrNull(1)?.trim()?.toIntOrNull()
        )
    }

    private fun percentDecode(value: String): String =
        if (value.contains('%')) {
            runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
        } else {
            value
        }
}
