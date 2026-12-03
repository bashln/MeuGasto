package com.prati.meugasto.domain.nfce

/** Quão confiável é a leitura automática em uma UF hoje. */
enum class NfceCoverageStatus {
    /** Portal lido e validado com nota real ou fixture. */
    READY,

    /** Portal implementado, mas sem validação em nota real nesta versão. */
    EXPERIMENTAL,

    /** Estado sem parser: o app avisa antes de o usuário tentar. */
    PENDING
}

data class NfceStateCoverage(
    val uf: String,
    val name: String,
    val status: NfceCoverageStatus
)

/**
 * Fonte única da verdade para o que o app promete sobre NFC-e.
 *
 * Deriva do catálogo de portais: nenhuma lista de estados é duplicada em
 * texto de tela, loja ou documentação.
 */
object NfceCoverage {
    fun states(): List<NfceStateCoverage> =
        NfceUf.all()
            .map { uf ->
                val spec = NfcePortalCatalog.byUf(uf)
                NfceStateCoverage(
                    uf = uf,
                    name = NfceUf.name(uf),
                    status = when {
                        spec == null -> NfceCoverageStatus.PENDING
                        spec.validated -> NfceCoverageStatus.READY
                        else -> NfceCoverageStatus.EXPERIMENTAL
                    }
                )
            }
            .sortedBy { it.name }

    fun byStatus(status: NfceCoverageStatus): List<NfceStateCoverage> =
        states().filter { it.status == status }

    fun summary(): String {
        val ready = byStatus(NfceCoverageStatus.READY).size
        val experimental = byStatus(NfceCoverageStatus.EXPERIMENTAL).size
        return "Leitura automática em $ready estados e em teste em $experimental."
    }
}
