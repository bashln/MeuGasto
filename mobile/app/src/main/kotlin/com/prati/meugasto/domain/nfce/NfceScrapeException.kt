package com.prati.meugasto.domain.nfce

sealed class NfceScrapeException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {
    class InvalidUrl(
        message: String = "QR Code inválido ou fora do padrão de portal NFC-e."
    ) : NfceScrapeException(message)

    class UnsupportedState(
        val detectedUf: String?,
        val supportedUfs: List<String>
    ) : NfceScrapeException(
        buildString {
            if (detectedUf != null) {
                append("Estado $detectedUf ainda não suportado.")
            } else {
                append("Estado desta NFC-e ainda não suportado.")
            }
            if (supportedUfs.isNotEmpty()) {
                append(" Estados disponiveis: ${supportedUfs.joinToString(", ")}.")
            }
        }
    )

    class NetworkFailure(
        message: String,
        cause: Throwable? = null
    ) : NfceScrapeException(message, cause)

    class ParseFailure(
        message: String,
        cause: Throwable? = null
    ) : NfceScrapeException(message, cause)

    class Blocked(
        val reason: BlockReason
    ) : NfceScrapeException("O portal da SEFAZ não entregou a nota para leitura automática ($reason).")
}
