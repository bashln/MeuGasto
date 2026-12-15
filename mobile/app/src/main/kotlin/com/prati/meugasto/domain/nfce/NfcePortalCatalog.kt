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
        val normalized = normalizeForRequest(url)
        val uri = parseUri(normalized) ?: return normalized
        if (!uri.scheme.equals("http", ignoreCase = true)) return normalized
        if (!accepts(spec, normalized)) return normalized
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
        }.getOrDefault(normalized)
    }

    /**
     * URLs a tentar, em ordem. O QR Code imprime `|` cru, que alguns WAFs da
     * SEFAZ rejeitam. Por isso a URL sempre troca `|` por `%7C` antes do pedido.
     *
     * No RS, o domínio legado `www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx` só
     * redireciona e responde 503 ou fecha a conexão de forma intermitente. O
     * mesmo payload funciona direto no SVRS
     * (`dfe-portal.svrs.rs.gov.br/Dfe/QrCodeNFce`). Por isso o SVRS vem primeiro
     * e o domínio legado fica como alternativa.
     */
    fun fetchUrls(spec: NfcePortalSpec, url: String): List<String> {
        val normalized = normalizeForRequest(url)
        if (spec.uf != "RS") return listOf(normalized)
        val uri = parseUri(normalized) ?: return listOf(normalized)
        val host = uri.host?.lowercase() ?: return listOf(normalized)
        val rawQuery = uri.rawQuery
        val isLegacyRedirector = host in RS_LEGACY_HOSTS &&
            uri.path.equals(RS_LEGACY_PATH, ignoreCase = true)
        val hasPayload = !rawQuery.isNullOrBlank() &&
            rawQuery.split('&').any { it.startsWith("p=", ignoreCase = true) }
        if (!isLegacyRedirector || !hasPayload) return listOf(normalized)
        return listOf("$SVRS_RS_QR_URL?$rawQuery", normalized)
    }

    private fun normalizeForRequest(url: String): String =
        url.trim().replace("|", "%7C")

    private fun parseUri(url: String): URI? =
        runCatching { URI(normalizeForRequest(url)) }.getOrNull()

    private const val SVRS_RS_QR_URL = "https://dfe-portal.svrs.rs.gov.br/Dfe/QrCodeNFce"
    private const val RS_LEGACY_PATH = "/NFCE/NFCE-COM.aspx"
    private val RS_LEGACY_HOSTS = setOf("www.sefaz.rs.gov.br", "sefaz.rs.gov.br")

    private fun isHttpScheme(uri: URI): Boolean =
        uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)
}
