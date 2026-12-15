package com.prati.meugasto.domain.nfce

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class NfceScraperEngineTest {

    private val rjUrl =
        "https://consultadfe.fazenda.rj.gov.br/consultaNFCe/paginas/consultaQRCode.faces?p=33260993015006000113651040003070441999999999"
    private val rsUrl =
        "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=43260993015006000113651040003070441999999999"

    @Test
    fun `parser converte milhares e decimais brasileiros`() {
        assertEquals(1234.56, NfcePortalDataParser.parseCurrency("R$ 1.234,56")!!, 0.001)
        assertEquals(1234567.89, NfcePortalDataParser.parseCurrency("1.234.567,89")!!, 0.001)
        assertEquals(1234.56, NfcePortalDataParser.parseCurrency("1234.56")!!, 0.001)
    }

    @Test
    fun `RJ legado le total com milhares e data fiscal`() {
        val html = """
            <div class="txtTopo">Mercado Central</div>
            <table><tr>
              <td><span class="txtFixa">Produto</span>
              <span class="Rqtd">1</span>
              <span class="RUN">UN</span>
              <span class="RVALOR">1.234,56</span></td>
            </tr></table>
            <div>Valor a pagar R$ 1.234,56</div>
            <div>Emissão: 03/07/2024 09:30:00</div>
        """.trimIndent()

        val data = NfceScraperEngine().parseHtml(html, rjUrl).getOrThrow()

        assertEquals(1234.56, data.totalPrice, 0.001)
        assertEquals("2024-07-03", data.date)
        assertEquals("RJ", data.supermarket.state)
    }

    @Test
    fun `RS le total no HTML oficial com valor pago logo depois`() {
        val html = """
            <div id="u20" class="txtTopo">CIA APOLO DE SUPERMERCADOS CAXIAS DO SUL</div>
            <div class="text">CNPJ: 87.558.037/0020-80</div>
            <table>
              <tr id="Item + 1"><td><span class="txtTit">QUEIJO MUSSARELA DAL</span>
                <span class="Rqtd"><strong>Qtde.:</strong>0,344</span><span class="RUN"><strong>UN: </strong>KG</span>
                <span class="RvlUnit"><strong>Vl. Unit.:</strong> 44,9</span></td><td><span class="valor">15,45</span></td></tr>
              <tr id="Item + 2"><td><span class="txtTit">PAO FRANCES kg</span>
                <span class="Rqtd"><strong>Qtde.:</strong>0,23</span><span class="RUN"><strong>UN: </strong>KG</span>
                <span class="RvlUnit"><strong>Vl. Unit.:</strong> 14,9</span></td><td><span class="valor">3,43</span></td></tr>
              <tr id="Item + 3"><td><span class="txtTit">CIGARRO LUCKY STRIKE</span>
                <span class="Rqtd"><strong>Qtde.:</strong>1</span><span class="RUN"><strong>UN: </strong>UN</span>
                <span class="RvlUnit"><strong>Vl. Unit.:</strong> 14</span></td><td><span class="valor">14,00</span></td></tr>
            </table>
            <div id="linhaTotal" class="linhaShade"><label>Valor a pagar R$:</label><span class="totalNumb txtMax">32,88</span></div>
            <div id="linhaTotal"><label class="tx">Cartão de Crédito</label><span class="totalNumb">32,88</span></div>
            <div><strong>Emissão: </strong>03/11/2026 17:40:38</div>
        """.trimIndent()

        val data = NfceScraperEngine().parseHtml(html, rsUrl).getOrThrow()

        assertEquals("CIA APOLO DE SUPERMERCADOS CAXIAS DO SUL", data.supermarket.name)
        assertEquals("87.558.037/0020-80", data.supermarket.cnpj)
        assertEquals(3, data.items.size)
        assertEquals(32.88, data.totalPrice, 0.001)
        assertEquals("Cartão de Crédito", data.paymentMethod)
        assertEquals("2026-11-03", data.date)
    }

    @Test
    fun `RS nao confunde total com preco do primeiro item`() {
        val html = """
            <div class="txtTopo">Mercado RS</div>
            <table>
              <tr id="Item + 1"><td><span class="txtTit">ITEM CARO</span>
                <span class="Rqtd">1</span><span class="RUN">UN</span>
                <span class="RvlUnit">77,80</span><span class="valor">77,80</span></td></tr>
              <tr id="Item + 2"><td><span class="txtTit">ITEM DOIS</span>
                <span class="Rqtd">1</span><span class="RUN">UN</span>
                <span class="RvlUnit">79,47</span><span class="valor">79,47</span></td></tr>
            </table>
            <div id="linhaTotal"><label>Valor total R$:</label><span class="totalNumb">157,27</span></div>
            <div id="linhaTotal"><label>Valor a pagar R$:</label><span class="totalNumb">157,27</span></div>
        """.trimIndent()

        val data = NfceScraperEngine().parseHtml(html, rsUrl).getOrThrow()

        assertEquals(77.80, data.items[0].price, 0.01)
        assertEquals(157.27, data.totalPrice, 0.01)
    }

    @Test
    fun `RS consulta SVRS direto quando o redirector legado esta indisponivel`() = runTest {
        val payload = "43261287558037002080650250003906211005997350|2|1|1|078659ffdc0bf92df01e684b34474ad2ed1b792d"
        val html = """
            <div id="u20" class="txtTopo">CIA APOLO DE SUPERMERCADOS CAXIAS DO SUL</div>
            <div class="text">CNPJ: 87.558.037/0020-80</div>
            <table>
              <tr id="Item + 1"><td><span class="txtTit">TA PRONTO WICKBOLD 2</span>
                <span class="Rqtd"><strong>Qtde.:</strong>1</span><span class="RUN"><strong>UN: </strong>UN</span>
                <span class="RvlUnit"><strong>Vl. Unit.:</strong> 13,9</span></td><td><span class="valor">13,90</span></td></tr>
            </table>
            <div id="linhaTotal"><label>Valor a pagar R$:</label><span class="totalNumb">13,90</span></div>
            <div><strong>Emissão: </strong>14/12/2026 17:20:00</div>
        """.trimIndent()
        val requestedHosts = mutableListOf<String>()
        val requestedUrls = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            followRedirects = false
            engine {
                addHandler { request ->
                    requestedHosts += request.url.host
                    requestedUrls += request.url.toString()
                    if (request.url.host == "www.sefaz.rs.gov.br") {
                        respond(
                            content = "HTTP Error 503.3 - Service Unavailable",
                            status = HttpStatusCode.ServiceUnavailable,
                            headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")
                        )
                    } else {
                        respond(
                            content = html,
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")
                        )
                    }
                }
            }
        }

        val data = NfceScraperEngine(httpClient = client)
            .scrapeUrl("https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=$payload")
            .getOrThrow()

        assertEquals(listOf("dfe-portal.svrs.rs.gov.br"), requestedHosts)
        assertTrue(requestedUrls.single().contains("%7C2%7C1%7C1%7C"))
        assertTrue(!requestedUrls.single().contains("|"))
        assertEquals(13.90, data.totalPrice, 0.001)
        assertEquals("2026-12-14", data.date)
    }

    @Test
    fun `RS volta ao redirector legado se o SVRS direto falhar`() = runTest {
        val payload = "43261287558037002080650250003906211005997350|2|1|1|078659ffdc0bf92df01e684b34474ad2ed1b792d"
        val html = """
            <div class="txtTopo">Mercado RS</div>
            <table>
              <tr id="Item + 1"><td><span class="txtTit">Produto</span>
                <span class="Rqtd">1</span><span class="RUN">UN</span>
                <span class="RvlUnit">10,00</span><span class="valor">10,00</span></td></tr>
            </table>
            <div id="linhaTotal"><label>Valor a pagar R$:</label><span class="totalNumb">10,00</span></div>
            <div><strong>Emissão: </strong>14/12/2026 17:20:00</div>
        """.trimIndent()
        val requestedHosts = mutableListOf<String>()
        var svrsCalls = 0
        val client = HttpClient(MockEngine) {
            followRedirects = false
            engine {
                addHandler { request ->
                    requestedHosts += request.url.host
                    when (request.url.host) {
                        "dfe-portal.svrs.rs.gov.br" -> {
                            svrsCalls++
                            if (svrsCalls == 1) {
                                respond(content = "temporary error", status = HttpStatusCode.ServiceUnavailable)
                            } else {
                                respond(
                                    content = html,
                                    status = HttpStatusCode.OK,
                                    headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")
                                )
                            }
                        }
                        else -> respond(
                            content = "",
                            status = HttpStatusCode.Found,
                            headers = headersOf(
                                HttpHeaders.Location,
                                "https://dfe-portal.svrs.rs.gov.br/Dfe/QrCodeNFce?p=$payload"
                            )
                        )
                    }
                }
            }
        }

        val data = NfceScraperEngine(httpClient = client)
            .scrapeUrl("https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=$payload")
            .getOrThrow()

        assertEquals(
            listOf("dfe-portal.svrs.rs.gov.br", "www.sefaz.rs.gov.br", "dfe-portal.svrs.rs.gov.br"),
            requestedHosts
        )
        assertEquals(10.0, data.totalPrice, 0.001)
    }

    @Test
    fun `engine recusa UF sem catalogo`() {
        val result = NfceScraperEngine().parseHtml(
            "<html></html>",
            "https://www.fazenda.pr.gov.br/nfce/qrcode?p=41260993015006000113651040003070441999999999"
        )

        val error = result.exceptionOrNull()
        assertTrue(error is NfceScrapeException.UnsupportedState)
        assertEquals("PR", (error as NfceScrapeException.UnsupportedState).detectedUf)
    }

    @Test
    fun `engine recusa esquema nao http e credenciais embutidas`() = runTest {
        val engine = NfceScraperEngine()

        assertTrue(
            engine.scrapeUrl("javascript:alert(1)").exceptionOrNull() is NfceScrapeException.InvalidUrl
        )
        assertTrue(
            engine.scrapeUrl("file:///data/data/com.prati.meugasto/databases/meugasto.db")
                .exceptionOrNull() is NfceScrapeException.InvalidUrl
        )
        assertTrue(
            engine.scrapeUrl(
                "https://user:pass@consultadfe.fazenda.rj.gov.br/consulta?p=33260993015006000113651040003070441999999999"
            ).exceptionOrNull() is NfceScrapeException.InvalidUrl
        )
    }

    @Test
    fun `engine promove portal http para https antes de parsear`() {
        val html = """
            <div class="txtTopo">Mercado RJ</div>
            <table><tr><td>
              <span class="txtFixa">Produto</span>
              <span class="Rqtd">1</span>
              <span class="RUN">UN</span>
              <span class="RVALOR">10,00</span>
            </td></tr></table>
            <div>Emissão: 03/07/2024 09:30:00</div>
        """.trimIndent()

        val result = NfceScraperEngine().parseHtml(
            html,
            "http://consultadfe.fazenda.rj.gov.br/consulta?p=33260993015006000113651040003070441999999999"
        )

        assertTrue(result.isSuccess)
    }

    @Test
    fun `engine bloqueia redirect para host fora da UF`() = runTest {
        val client = HttpClient(MockEngine) {
            followRedirects = false
            engine {
                addHandler {
                    respond(
                        content = "",
                        status = HttpStatusCode.Found,
                        headers = headersOf(HttpHeaders.Location, "https://evil.example.com/nota")
                    )
                }
            }
        }

        val result = NfceScraperEngine(httpClient = client).scrapeUrl(rjUrl)

        assertTrue(result.exceptionOrNull() is NfceScrapeException.NetworkFailure)
    }

    @Test
    fun `engine segue redirect entre hosts da mesma UF`() = runTest {
        val html = """
            <div class="txtTopo">Mercado RJ</div>
            <table><tr><td>
              <span class="txtFixa">Produto</span>
              <span class="Rqtd">1</span>
              <span class="RUN">UN</span>
              <span class="RVALOR">10,00</span>
            </td></tr></table>
            <div>Emissão: 03/07/2024 09:30:00</div>
        """.trimIndent()
        val client = HttpClient(MockEngine) {
            followRedirects = false
            engine {
                addHandler { request ->
                    if (request.url.host == "consultadfe.fazenda.rj.gov.br") {
                        respond(
                            content = "",
                            status = HttpStatusCode.Found,
                            headers = headersOf(
                                HttpHeaders.Location,
                                "https://nfce.fazenda.rj.gov.br/consulta?p=33260993015006000113651040003070441999999999"
                            )
                        )
                    } else {
                        respond(
                            content = html,
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")
                        )
                    }
                }
            }
        }

        val data = NfceScraperEngine(httpClient = client).scrapeUrl(rjUrl).getOrThrow()

        assertEquals("RJ", data.supermarket.state)
    }

    @Test
    fun `portal com captcha pede verificacao humana`() = runTest {
        val client = HttpClient(MockEngine) {
            followRedirects = false
            engine {
                addHandler {
                    respond(
                        content = "<html><div class=\"g-recaptcha\"></div><p>verificação humana</p></html>",
                        status = HttpStatusCode.Forbidden,
                        headers = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")
                    )
                }
            }
        }

        val result = NfceScraperEngine(httpClient = client).scrapeUrl(rjUrl)

        val error = result.exceptionOrNull() as NfceScrapeException.VerificationRequired
        assertEquals("RJ", error.stateUf)
        assertTrue(error.allowedHosts.contains("consultadfe.fazenda.rj.gov.br"))
    }

    @Test
    fun `portal de WebView nao faz GET`() = runTest {
        val calls = AtomicInteger(0)
        val client = HttpClient(MockEngine) {
            engine { addHandler { calls.incrementAndGet(); respond("", HttpStatusCode.OK) } }
        }

        val result = NfceScraperEngine(httpClient = client).scrapeUrl(
            "https://www.nfce.fazenda.sp.gov.br/qrcode?p=35260993015006000113651040003070441999999999"
        )

        assertTrue(result.exceptionOrNull() is NfceScrapeException.VerificationRequired)
        assertEquals(0, calls.get())
    }

    @Test
    fun `parseHtml aceita HTML capturado sem o parametro p`() {
        val html = """
            <div class="txtTopo">Mercado RJ</div>
            <div>Chave de acesso: 3326 0993 0150 0600 0113 6510 4000 3070 4419 9999 9999</div>
            <table><tr><td>
              <span class="txtFixa">Produto</span>
              <span class="Rqtd">1</span>
              <span class="RUN">UN</span>
              <span class="RVALOR">10,00</span>
            </td></tr></table>
        """.trimIndent()

        val data = NfceScraperEngine().parseHtml(html, "https://nfce.fazenda.rj.gov.br/consulta").getOrThrow()

        assertEquals("RJ", data.supermarket.state)
    }

    @Test
    fun `parseHtmlForAccessKey usa a chave informada quando o HTML nao repete os 44 digitos`() {
        val base43 = "4326121234567800019965204000196603112345678"
        val rsKey = base43 + NfceAccessKey.computeCheckDigit(base43)
        val html = """
            <div class="txtTopo">Mercado RS</div>
            <div>Emissão: 13/12/2026 10:30:27</div>
            <table>
              <tr id="Item + 1">
                <td><span class="txtTit">ARROZ 5KG</span></td>
                <td><span class="Rqtd"><strong>Qtde.:</strong>1</span></td>
                <td><span class="RUN"><strong>UN: </strong>UN</span></td>
                <td><span class="valor">24,90</span></td>
              </tr>
            </table>
            <div>Valor a pagar R$: 24,90</div>
        """.trimIndent()

        val data = NfceScraperEngine()
            .parseHtmlForAccessKey(html, "https://dfe-portal.svrs.rs.gov.br/NFCe/Consulta", rsKey)
            .getOrThrow()

        assertEquals("RS", data.supermarket.state)
        assertEquals(rsKey, data.accessKey)
        assertEquals("Mercado RS", data.supermarket.name)
        assertEquals(24.90, data.totalPrice, 0.001)
    }

    @Test
    fun `parseHtmlForAccessKey preserva a chave informada mesmo quando o HTML contem outros 44 digitos`() {
        val base43 = "4326121234567800019965204000196603112345678"
        val expectedKey = base43 + NfceAccessKey.computeCheckDigit(base43)
        val unrelatedDigits = "43261299999999000100650010000000991999999990"
        val html = """
            <div class="txtTopo">Mercado RS</div>
            <div>Protocolo ou outra chave: $unrelatedDigits</div>
            <div>Emissão: 13/12/2026 10:30:27</div>
            <table>
              <tr id="Item + 1">
                <td><span class="txtTit">FEIJAO 1KG</span></td>
                <td><span class="Rqtd"><strong>Qtde.:</strong>1</span></td>
                <td><span class="RUN"><strong>UN: </strong>UN</span></td>
                <td><span class="valor">8,50</span></td>
              </tr>
            </table>
            <div>Valor a pagar R$: 8,50</div>
        """.trimIndent()

        val data = NfceScraperEngine()
            .parseHtmlForAccessKey(html, "https://dfe-portal.svrs.rs.gov.br/NFCe/Consulta", expectedKey)
            .getOrThrow()

        assertEquals(expectedKey, data.accessKey)
        assertEquals("RS", data.supermarket.state)
    }
}
