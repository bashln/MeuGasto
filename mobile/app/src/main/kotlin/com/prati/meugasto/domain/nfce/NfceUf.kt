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

    fun all(): List<String> = ufToCuf.keys.sorted()

    fun name(uf: String): String = ufNames[uf.uppercase()] ?: uf.uppercase()

    private val ufNames: Map<String, String> = mapOf(
        "AC" to "Acre",
        "AL" to "Alagoas",
        "AP" to "Amapá",
        "AM" to "Amazonas",
        "BA" to "Bahia",
        "CE" to "Ceará",
        "DF" to "Distrito Federal",
        "ES" to "Espírito Santo",
        "GO" to "Goiás",
        "MA" to "Maranhão",
        "MT" to "Mato Grosso",
        "MS" to "Mato Grosso do Sul",
        "MG" to "Minas Gerais",
        "PA" to "Pará",
        "PB" to "Paraíba",
        "PR" to "Paraná",
        "PE" to "Pernambuco",
        "PI" to "Piauí",
        "RJ" to "Rio de Janeiro",
        "RN" to "Rio Grande do Norte",
        "RS" to "Rio Grande do Sul",
        "RO" to "Rondônia",
        "RR" to "Roraima",
        "SC" to "Santa Catarina",
        "SP" to "São Paulo",
        "SE" to "Sergipe",
        "TO" to "Tocantins"
    )
}
