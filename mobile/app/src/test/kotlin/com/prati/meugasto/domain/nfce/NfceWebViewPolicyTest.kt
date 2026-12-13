package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfceWebViewPolicyTest {

    private val rjHosts = listOf("consultadfe.fazenda.rj.gov.br", "nfce.fazenda.rj.gov.br")

    @Test
    fun `allows exact case-insensitive https host in allowlist including QR pipes`() {
        assertTrue(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "https://consultadfe.fazenda.rj.gov.br/consultaNFCe/paginas/consultaQRCode.faces?p=3326|2|1",
                rjHosts
            )
        )
        assertTrue(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "HTTPS://NFCE.FAZENDA.RJ.GOV.BR/consulta",
                rjHosts
            )
        )
    }

    @Test
    fun `rejects http off-portal file javascript data and embedded credentials`() {
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "http://consultadfe.fazenda.rj.gov.br/consulta",
                rjHosts
            )
        )
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "https://evil.example.com/consultadfe.fazenda.rj.gov.br",
                rjHosts
            )
        )
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "https://sub.consultadfe.fazenda.rj.gov.br/consulta",
                rjHosts
            )
        )
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "file:///data/data/com.prati.meugasto/databases/meugasto.db",
                rjHosts
            )
        )
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "javascript:alert(1)",
                rjHosts
            )
        )
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "data:text/html,<h1>hi</h1>",
                rjHosts
            )
        )
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "https://user:pass@consultadfe.fazenda.rj.gov.br/consulta",
                rjHosts
            )
        )
    }

    @Test
    fun `decodes JSON-encoded outerHTML with unicode escapes quotes and newlines`() {
        val raw = "\"\\u003Chtml>\\n\\t\\u003Cbody class=\\\"receipt\\\">R$ 10,00\\\\ok\\u003C/body>\\u003C/html>\""
        val decoded = NfceWebViewPolicy.decodeJsEvaluatedHtml(raw)

        assertEquals("<html>\n\t<body class=\"receipt\">R$ 10,00\\ok</body></html>", decoded)
    }

    @Test
    fun `returns null for null literal or blank JS results`() {
        assertNull(NfceWebViewPolicy.decodeJsEvaluatedHtml(null))
        assertNull(NfceWebViewPolicy.decodeJsEvaluatedHtml(""))
        assertNull(NfceWebViewPolicy.decodeJsEvaluatedHtml("   "))
        assertNull(NfceWebViewPolicy.decodeJsEvaluatedHtml("null"))
        assertNull(NfceWebViewPolicy.decodeJsEvaluatedHtml("\"\""))
        assertNull(NfceWebViewPolicy.decodeJsEvaluatedHtml("\"   \""))
    }

    @Test
    fun `rejects empty allowlist blank malformed urls and about blank`() {
        assertFalse(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(
                "https://consultadfe.fazenda.rj.gov.br/consulta",
                emptyList()
            )
        )
        assertFalse(NfceWebViewPolicy.isAllowedTopLevelNavigation("", rjHosts))
        assertFalse(NfceWebViewPolicy.isAllowedTopLevelNavigation("   ", rjHosts))
        assertFalse(NfceWebViewPolicy.isAllowedTopLevelNavigation("not a valid uri ://", rjHosts))
        assertFalse(NfceWebViewPolicy.isAllowedTopLevelNavigation("about:blank", rjHosts))
    }

    @Test
    fun `handles malformed truncated and accented unicode escapes when decoding JS HTML`() {
        assertEquals(
            "<html>\\uZZZZ</html>",
            NfceWebViewPolicy.decodeJsEvaluatedHtml("\"<html>\\uZZZZ</html>\"")
        )
        assertEquals(
            "<html>\\u12",
            NfceWebViewPolicy.decodeJsEvaluatedHtml("\"<html>\\u12\"")
        )
        assertEquals(
            "<html>Verificação</html>",
            NfceWebViewPolicy.decodeJsEvaluatedHtml("\"<html>Verifica\\u00E7\\u00E3o</html>\"")
        )
    }

    @Test
    fun `buildPrefillAccessKeyScript rejects non-44-digit inputs and unsafe selectors`() {
        val validKey = "43261212345678000199652040001966031123456780"
        assertNull(NfceWebViewPolicy.buildPrefillAccessKeyScript("1234", listOf("#chave")))
        assertNull(NfceWebViewPolicy.buildPrefillAccessKeyScript("';alert(1);//", listOf("#chave")))

        val script = NfceWebViewPolicy.buildPrefillAccessKeyScript(
            validKey,
            listOf("#ChaveAcessoDfe", "bad;alert(1)", "input[name='ChaveAcessoDfe']")
        )
        assertTrue(script != null)
        assertTrue(script!!.contains(validKey))
        assertTrue(script.contains("#ChaveAcessoDfe"))
        assertTrue(script.contains("input[maxlength='44']"))
        assertFalse(script.contains("alert(1)"))
    }

    @Test
    fun `decodeJsEvaluatedHtmlDocuments returns main document and iframes separately without concatenation`() {
        val raw = "\"[\\\"<html>main</html>\\\",\\\"<html>iframe</html>\\\",\\\"<html>main</html>\\\"]\""
        val docs = NfceWebViewPolicy.decodeJsEvaluatedHtmlDocuments(raw)

        assertEquals(listOf("<html>main</html>", "<html>iframe</html>"), docs)
    }

    @Test
    fun `every catalog accessKeyLookupUrl is allowed by its own portal allowlist`() {
        NfcePortalCatalog.specs.forEach { spec ->
            val lookupUrl = spec.accessKeyLookupUrl
            if (lookupUrl != null) {
                assertTrue(
                    "accessKeyLookupUrl de ${spec.uf} fora da allowlist: $lookupUrl",
                    NfceWebViewPolicy.isAllowedTopLevelNavigation(
                        lookupUrl,
                        NfcePortalCatalog.allowedHosts(spec)
                    )
                )
            }
        }
    }
}
