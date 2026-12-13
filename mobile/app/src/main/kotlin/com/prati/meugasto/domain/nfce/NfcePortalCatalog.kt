package com.prati.meugasto.domain.nfce

import java.net.URI

/** Família de layout HTML do portal. Cada família tem um parser. */
enum class NfceLayout { TAB_RESULT, SVRS_ITEM }

/** Como o portal é carregado. */
enum class NfceFetchMode { HTTP_GET, WEBVIEW }

/**
 * Portal de consulta de uma UF.
 *
 * `hosts` são os hosts que aparecem na URL do QR Code; `redirectHosts` são os
 * hosts de destino legítimos de redirect (ex.: RS redireciona para o SVRS).
 * `validated` indica que existe fixture ou nota real que comprova a leitura.
 */
data class NfcePortalSpec(
    val uf: String,
    val cuf: String,
    val hosts: List<String>,
    val redirectHosts: List<String> = emptyList(),
    val layout: NfceLayout,
    val fetchMode: NfceFetchMode,
    val validated: Boolean,
    val accessKeyLookupUrl: String? = null,
    val accessKeyInputSelectors: List<String> = emptyList()
)

object NfcePortalCatalog {
    val specs: List<NfcePortalSpec> = listOf(
        NfcePortalSpec(
            uf = "RS",
            cuf = "43",
            hosts = listOf("dfe-portal.svrs.rs.gov.br", "www.sefaz.rs.gov.br", "sefaz.rs.gov.br"),
            redirectHosts = listOf("dfe-portal.svrs.rs.gov.br"),
            layout = NfceLayout.SVRS_ITEM,
            fetchMode = NfceFetchMode.HTTP_GET,
            validated = true,
            accessKeyLookupUrl = "https://dfe-portal.svrs.rs.gov.br/Dfe/ConsultaPublicaDfe",
            accessKeyInputSelectors = listOf("#ChaveAcessoDfe", "input[name='ChaveAcessoDfe']")
        ),
        NfcePortalSpec(
            uf = "RJ",
            cuf = "33",
            hosts = listOf("consultadfe.fazenda.rj.gov.br", "nfce.fazenda.rj.gov.br"),
            layout = NfceLayout.TAB_RESULT,
            fetchMode = NfceFetchMode.HTTP_GET,
            validated = true,
            accessKeyLookupUrl = "https://consultadfe.fazenda.rj.gov.br/consultaDFe/paginas/consultaChaveAcesso.faces",
            accessKeyInputSelectors = listOf("input[id*='chave' i]", "input[name*='chave' i]")
        ),
        NfcePortalSpec(
            uf = "ES",
            cuf = "32",
            hosts = listOf("app.sefaz.es.gov.br"),
            layout = NfceLayout.TAB_RESULT,
            fetchMode = NfceFetchMode.WEBVIEW,
            validated = true,
            accessKeyLookupUrl = "https://app.sefaz.es.gov.br/ConsultaNFCe/",
            accessKeyInputSelectors = listOf("input[id*='chave' i]", "input[name*='chave' i]")
        ),
        NfcePortalSpec(
            uf = "PE",
            cuf = "26",
            hosts = listOf("nfce.sefaz.pe.gov.br"),
            layout = NfceLayout.TAB_RESULT,
            fetchMode = NfceFetchMode.HTTP_GET,
            validated = false,
            accessKeyLookupUrl = "https://nfce.sefaz.pe.gov.br/nfce/consulta",
            accessKeyInputSelectors = listOf("#chave", "input[name='chave']")
        ),
        NfcePortalSpec(
            uf = "SC",
            cuf = "42",
            hosts = listOf("sat.sef.sc.gov.br"),
            redirectHosts = listOf("sat.sef.sc.gov.br"),
            layout = NfceLayout.TAB_RESULT,
            fetchMode = NfceFetchMode.WEBVIEW,
            validated = false,
            accessKeyLookupUrl = "https://sat.sef.sc.gov.br/tax.NET/Sat.Dfe.NFCe.Web/Consultas/ConsultaPublicaNFCe.aspx",
            accessKeyInputSelectors = listOf("input[id*='chave' i]", "input[name*='chave' i]")
        ),
        NfcePortalSpec(
            uf = "SP",
            cuf = "35",
            hosts = listOf("www.nfce.fazenda.sp.gov.br"),
            layout = NfceLayout.TAB_RESULT,
            fetchMode = NfceFetchMode.WEBVIEW,
            validated = false,
            accessKeyLookupUrl = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx",
            accessKeyInputSelectors = listOf("input[id*='chave' i]", "input[name*='chave' i]")
        )
    )

    fun byUf(uf: String): NfcePortalSpec? =
        specs.firstOrNull { it.uf.equals(uf.trim(), ignoreCase = true) }

    fun supports(uf: String): Boolean = byUf(uf) != null

    fun supportedUfs(): List<String> = specs.map { it.uf }

    fun accessKeySupportedUfs(): List<String> =
        specs.filter { !it.accessKeyLookupUrl.isNullOrBlank() }.map { it.uf }

    /** Hosts aceitos para a UF, incluindo destinos de redirect. */
    fun allowedHosts(spec: NfcePortalSpec): List<String> = spec.hosts + spec.redirectHosts

    fun accepts(spec: NfcePortalSpec, url: String): Boolean {
        val uri = parseUri(url) ?: return false
        if (uri.userInfo != null) return false
        if (!isHttpScheme(uri)) return false
        val host = uri.host?.lowercase() ?: return false
        return allowedHosts(spec).any { it.equals(host, ignoreCase = true) }
    }

    /** QR impresso costuma trazer `http`; o portal só é consultado em `https`. */
    fun promoteToHttps(url: String, spec: NfcePortalSpec): String {
        val uri = parseUri(url) ?: return url.trim()
        if (!uri.scheme.equals("http", ignoreCase = true)) return url.trim()
        if (!accepts(spec, url)) return url.trim()
        return runCatching {
            URI(
                "https",
                uri.userInfo,
                uri.host,
                if (uri.port == 80) -1 else uri.port,
                uri.path,
                uri.query,
                uri.fragment
            ).toString()
        }.getOrDefault(url.trim())
    }

    private fun parseUri(url: String): URI? =
        runCatching { URI(url.trim().replace("|", "%7C")) }.getOrNull()

    private fun isHttpScheme(uri: URI): Boolean =
        uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)
}
