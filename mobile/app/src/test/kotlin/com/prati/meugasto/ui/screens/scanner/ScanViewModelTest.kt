package com.prati.meugasto.ui.screens.scanner

import com.prati.meugasto.data.repository.PurchaseRepository
import com.prati.meugasto.domain.nfce.HttpNfceFetcher
import com.prati.meugasto.domain.nfce.NfceImportService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/nfce/$name")).readText()

    private fun viewModel(body: String): ScanViewModel {
        val engine = MockEngine {
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8"))
        }
        val client = HttpClient(engine) { followRedirects = false }
        return ScanViewModel(
            repository = mockk<PurchaseRepository>(relaxed = true),
            importer = NfceImportService(HttpNfceFetcher(client))
        )
    }

    private fun awaitStep(vm: ScanViewModel, predicate: (ScanState) -> Boolean): ScanState = runBlocking {
        withTimeout(5_000) { vm.state.first { predicate(it.step) }.step }
    }

    private val peUrl =
        "https://nfce.sefaz.pe.gov.br/nfce/consulta?p=26200112345678000199650010000000011000000016%7C2%7C1%7C1%7CABCDEF"
    private val esUrl =
        "https://app.sefaz.es.gov.br/ConsultaNFCe/qrcode.aspx?p=32200112345678000199650010000000011000000016%7C2%7C1%7C1%7CABCDEF"

    @Test
    fun `importacao direta leva para confirmacao`() {
        val vm = viewModel(fixture("pe-tabresult.html"))

        vm.onQrDetected(peUrl)

        val confirmation = awaitStep(vm) { it is ScanState.Confirmation } as ScanState.Confirmation
        assertEquals(2, confirmation.data.items.size)
    }

    @Test
    fun `bloqueio leva para verificacao humana com hosts da UF`() {
        val vm = viewModel("<html>Request Rejected</html>")

        vm.onQrDetected(peUrl)

        val human = awaitStep(vm) { it is ScanState.HumanVerification } as ScanState.HumanVerification
        assertEquals(listOf("nfce.sefaz.pe.gov.br"), human.allowedHosts)
    }

    @Test
    fun `html entregue pelo webview leva para confirmacao`() {
        val vm = viewModel("<html></html>")

        vm.onQrDetected(esUrl)
        val human = awaitStep(vm) { it is ScanState.HumanVerification } as ScanState.HumanVerification
        assertTrue(human.url.startsWith("https://app.sefaz.es.gov.br"))

        vm.onHumanVerificationDone(fixture("es-tabresult.html"))

        val confirmation = awaitStep(vm) { it is ScanState.Confirmation } as ScanState.Confirmation
        assertEquals(4, confirmation.data.items.size)
        assertEquals(258.54, confirmation.data.totalPrice, 0.001)
    }

    @Test
    fun `cancelar verificacao volta para o scanner`() {
        val vm = viewModel("<html></html>")

        vm.onQrDetected(esUrl)
        awaitStep(vm) { it is ScanState.HumanVerification }

        vm.onHumanVerificationCancel()

        assertEquals(ScanState.Scanning, vm.state.value.step)
    }
}
