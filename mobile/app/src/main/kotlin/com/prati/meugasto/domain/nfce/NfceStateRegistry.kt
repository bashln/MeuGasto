package com.prati.meugasto.domain.nfce

/** Utilidades de URL usadas pelo WebView e pelo motor de scraping. */
object NfceStateRegistry {
    /** O QR Code imprime pipes crus, que `java.net.URI` rejeita. */
    fun normalizeQrUrl(rawUrl: String): String = rawUrl.trim().replace("|", "%7C")
}
