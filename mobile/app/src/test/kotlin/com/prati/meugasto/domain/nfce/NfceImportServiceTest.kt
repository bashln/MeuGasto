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

class NfceImportServiceTest {

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/nfce/$name")).readText()

    private val htmlHeaders = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")

    private fun importer(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        onRequest: () -> Unit = {}
    ): NfceImportService {
        val engine = MockEngine {
            onRequest()
            respond(body, status, htmlHeaders)
        }
        return NfceImportService(HttpNfceFetcher(HttpClient(engine) { followRedirects = false }))
    }

    private val peUrl =
        "https://nfce.sefaz.pe.gov.br/nfce/consulta?p=26200112345678000199650010000000011000000016%7C2%7C1%7C1%7CABCDEF"
    private val spUrl =
        "https://www.nfce.fazenda.sp.gov.br/qrcode?p=35200112345678000199650010000000011000000016%7C2%7C1%7C1%7CABCDEF"
    private val esUrl =
        "https://app.sefaz.es.gov.br/ConsultaNFCe/qrcode.aspx?p=32200112345678000199650010000000011000000016%7C2%7C1%7C1%7CABCDEF"

    @Test
    fun `importa HTML do portal por GET`() = runTest {
        val outcome = importer(fixture("pe-tabresult.html")).import(peUrl)

        val imported = outcome as NfceImportOutcome.Imported
        assertEquals(2, imported.data.items.size)
        assertEquals(21.25, imported.data.totalPrice, 0.001)
    }

    @Test
    fun `pagina de waf vira verificacao humana`() = runTest {
        val outcome = importer("<html>Request Rejected - support ID 123</html>").import(peUrl)

        val human = outcome as NfceImportOutcome.NeedsHumanVerification
        assertEquals(BlockReason.Waf, human.reason)
        assertTrue(human.url.startsWith("https://nfce.sefaz.pe.gov.br"))
    }

    @Test
    fun `portal que exige browser nao faz GET`() = runTest {
        var calls = 0
        val outcome = importer("<html></html>", onRequest = { calls++ }).import(spUrl)

        val human = outcome as NfceImportOutcome.NeedsHumanVerification
        assertEquals(BlockReason.BrowserRequired, human.reason)
        assertEquals(0, calls)
    }

    @Test
    fun `UF sem catalogo falha como nao suportada`() = runTest {
        val prUrl =
            "https://www.fazenda.pr.gov.br/nfce/qrcode?p=41200112345678000199650010000000011000000016%7C2%7C1%7C1%7CABCDEF"
        var calls = 0

        val outcome = importer("<html></html>", onRequest = { calls++ }).import(prUrl)

        assertTrue((outcome as NfceImportOutcome.Failed).error is NfceScrapeException.UnsupportedState)
        assertEquals(0, calls)
    }

    @Test
    fun `host de outra UF falha antes de buscar`() = runTest {
        var calls = 0
        val spoofed = peUrl.replace("nfce.sefaz.pe.gov.br", "www.nfce.fazenda.sp.gov.br")

        val outcome = importer("<html></html>", onRequest = { calls++ }).import(spoofed)

        assertTrue((outcome as NfceImportOutcome.Failed).error is NfceScrapeException.InvalidUrl)
        assertEquals(0, calls)
    }

    @Test
    fun `redirect para host fora da allowlist falha`() = runTest {
        val engine = MockEngine {
            respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "https://evil.example.com/nota"))
        }
        val service = NfceImportService(HttpNfceFetcher(HttpClient(engine) { followRedirects = false }))

        val outcome = service.import(peUrl)

        assertTrue((outcome as NfceImportOutcome.Failed).error is NfceScrapeException.NetworkFailure)
    }

    @Test
    fun `importHtml parseia o html entregue pelo webview`() {
        val result = importer("<html></html>").importHtml(fixture("es-tabresult.html"), esUrl)

        val data = result.getOrThrow()
        assertEquals(4, data.items.size)
        assertEquals(258.54, data.totalPrice, 0.001)
    }

    @Test
    fun `allowedHostsFor devolve os hosts da UF`() {
        val service = importer("<html></html>")

        assertEquals(listOf("nfce.sefaz.pe.gov.br"), service.allowedHostsFor(peUrl))
        assertTrue(service.allowedHostsFor("https://exemplo.com").isEmpty())
    }
}
