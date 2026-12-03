package com.prati.meugasto.support

import java.net.URLEncoder

/**
 * Canal público de suporte e endereço da política de privacidade.
 *
 * O e-mail aparece no app, na política e no site. Trocar aqui propaga para as
 * telas; o site e a política são estáticos e precisam do mesmo ajuste manual.
 */
object SupportContact {
    const val EMAIL = "lnbash93@gmail.com"
    const val PRIVACY_URL = "https://bashln.github.io/MeuGasto/privacidade.html"
    const val SUBJECT = "Suporte MeuGasto"

    fun mailtoUrl(version: String, stateUf: String? = null): String {
        val subject = buildString {
            append(SUBJECT)
            append(" — v")
            append(version)
            if (!stateUf.isNullOrBlank()) {
                append(" (").append(stateUf.uppercase()).append(")")
            }
        }
        return "mailto:$EMAIL?subject=${encode(subject)}"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
}
