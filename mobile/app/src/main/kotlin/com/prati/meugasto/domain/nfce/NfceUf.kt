package com.prati.meugasto.domain.nfce

/** UF brasileira derivada do código IBGE (cUF) que abre a chave de acesso. */
object NfceUf {
    private val cufToUf: Map<String, String> = mapOf(
        "11" to "RO",
        "12" to "AC",
        "13" to "AM",
        "14" to "RR",
        "15" to "PA",
        "16" to "AP",
        "17" to "TO",
        "21" to "MA",
        "22" to "PI",
        "23" to "CE",
        "24" to "RN",
        "25" to "PB",
        "26" to "PE",
        "27" to "AL",
        "28" to "SE",
        "29" to "BA",
        "31" to "MG",
        "32" to "ES",
        "33" to "RJ",
        "35" to "SP",
        "41" to "PR",
        "42" to "SC",
        "43" to "RS",
        "50" to "MS",
        "51" to "MT",
        "52" to "GO",
        "53" to "DF"
    )

    private val ufToCuf: Map<String, String> =
        cufToUf.entries.associate { (cuf, uf) -> uf to cuf }

    fun fromCuf(cuf: String): String? = cufToUf[cuf]

    fun cufOf(uf: String): String? = ufToCuf[uf.uppercase()]

    fun fromAccessKey(accessKey: String): String? =
        accessKey.take(2).takeIf { it.length == 2 }?.let(::fromCuf)

    fun isKnown(uf: String): Boolean = ufToCuf.containsKey(uf.uppercase())
}
