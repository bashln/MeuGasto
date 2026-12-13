package com.prati.meugasto.ui.screens.scanner

import com.prati.meugasto.data.local.database.ProductPriceEntry
import com.prati.meugasto.data.local.database.ProductStats
import com.prati.meugasto.data.repository.PurchaseRepository
import com.prati.meugasto.data.repository.SavePurchaseResult
import com.prati.meugasto.domain.model.DashboardStats
import com.prati.meugasto.domain.model.Purchase
import com.prati.meugasto.domain.nfce.NfceAccessKey
import com.prati.meugasto.domain.nfce.NfceScrapeException
import com.prati.meugasto.domain.nfce.NfceScrapedData
import com.prati.meugasto.domain.nfce.NfceScrapedItem
import com.prati.meugasto.domain.nfce.NfceScraper
import com.prati.meugasto.domain.nfce.NfceSupermarketInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `leitura bem sucedida abre a confirmacao`() = runTest(dispatcher) {
        val viewModel = ScanViewModel(FakePurchaseRepository(), successfulScraper())

        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()

        val step = viewModel.state.value.step
        assertTrue(step is ScanState.Confirmation)
        assertEquals("Mercado RJ", (step as ScanState.Confirmation).data.supermarket.name)
    }

    @Test
    fun `salvar emite compra nova e volta a escanear`() = runTest(dispatcher) {
        val repository = FakePurchaseRepository(SavePurchaseResult(7L, alreadyExisted = false))
        val viewModel = ScanViewModel(repository, successfulScraper())
        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()

        val event = async { viewModel.savedPurchases.first() }
        advanceUntilIdle()
        viewModel.confirmPurchase()
        advanceUntilIdle()

        assertEquals(7L, event.await().id)
        assertTrue(viewModel.state.value.step is ScanState.Scanning)
        assertEquals(1, repository.saved.size)
    }

    @Test
    fun `salvar nota ja registrada emite duplicata`() = runTest(dispatcher) {
        val repository = FakePurchaseRepository(SavePurchaseResult(7L, alreadyExisted = true))
        val viewModel = ScanViewModel(repository, successfulScraper())
        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()

        viewModel.confirmPurchase()
        advanceUntilIdle()

        val step = viewModel.state.value.step
        assertTrue(step is ScanState.Duplicate)
        assertEquals(7L, (step as ScanState.Duplicate).purchaseId)
    }

    @Test
    fun `falha ao salvar volta para a confirmacao no retry`() = runTest(dispatcher) {
        val repository = FakePurchaseRepository(
            result = SavePurchaseResult(0L, alreadyExisted = false),
            failSaves = true
        )
        val viewModel = ScanViewModel(repository, successfulScraper())
        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()

        viewModel.confirmPurchase()
        advanceUntilIdle()
        assertEquals(ScanFailure.SaveFailed, (viewModel.state.value.step as ScanState.Error).failure)

        viewModel.retry()

        assertTrue(viewModel.state.value.step is ScanState.Confirmation)
    }

    @Test
    fun `frames repetidos e toque duplo salvam uma unica compra com os dados fiscais intactos`() = runTest(dispatcher) {
        val repository = FakePurchaseRepository()
        val viewModel = ScanViewModel(repository, successfulScraper())

        repeat(3) { viewModel.onQrDetected(RJ_URL) }
        advanceUntilIdle()
        viewModel.confirmPurchase()
        viewModel.confirmPurchase()
        advanceUntilIdle()

        val purchase = repository.saved.single()
        assertEquals("33260993015006000113651040003070441999999999", purchase.accessKey)
        assertEquals("Mercado RJ", purchase.supermarket.name)
        assertEquals("RJ", purchase.supermarket.state)
        assertEquals("2024-07-03", purchase.date)
        assertEquals(10.0, purchase.totalPrice, 0.001)
        val item = purchase.products.single()
        assertEquals("Produto", item.name)
        assertEquals(1.0, item.quantity, 0.001)
        assertEquals("UN", item.unit)
        assertEquals(10.0, item.price, 0.001)
        assertTrue(viewModel.state.value.step is ScanState.Scanning)
    }

    @Test
    fun `duplicate verification warning can retry without rescanning receipt`() = runTest(dispatcher) {
        val repository = FakePurchaseRepository(SavePurchaseResult(7L, alreadyExisted = true, warning = "Sem conexão"))
        val viewModel = ScanViewModel(repository, successfulScraper())
        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()
        viewModel.confirmPurchase()
        advanceUntilIdle()
        assertEquals("Sem conexão", (viewModel.state.value.step as ScanState.Duplicate).warning)

        repository.result = SavePurchaseResult(7L, alreadyExisted = true)
        viewModel.retryPriceVerification()
        advanceUntilIdle()

        assertEquals(ScanState.Duplicate(7L), viewModel.state.value.step)
        assertEquals(2, repository.saved.size)
        assertEquals("Produto", repository.saved[1].products.single().name)
        assertEquals(10.0, repository.saved[1].products.single().price, 0.001)
    }

    @Test
    fun `verification required enters HumanVerification and parses receipt once solved`() = runTest(dispatcher) {
        val allowedHosts = listOf("consultadfe.fazenda.rj.gov.br", "nfce.fazenda.rj.gov.br")
        val scraper = object : NfceScraper {
            override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> = Result.failure(
                NfceScrapeException.VerificationRequired(
                    url = RJ_URL,
                    stateUf = "RJ",
                    allowedHosts = allowedHosts
                )
            )

            override fun parseHtml(html: String, url: String): Result<NfceScrapedData> {
                return if (html.contains("cf-turnstile")) {
                    Result.failure(NfceScrapeException.ParseFailure("Ainda no desafio"))
                } else {
                    Result.success(sampleData())
                }
            }
        }
        val viewModel = ScanViewModel(FakePurchaseRepository(), scraper, parseDispatcher = dispatcher)

        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()

        val step = viewModel.state.value.step
        assertTrue(step is ScanState.HumanVerification)
        val verification = step as ScanState.HumanVerification
        assertEquals(RJ_URL, verification.url)
        assertEquals("RJ", verification.stateUf)
        assertEquals(allowedHosts, verification.allowedHosts)

        viewModel.onVerificationHtmlCaptured("<div class=\"cf-turnstile\"></div>", RJ_URL)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.step is ScanState.HumanVerification)

        viewModel.onVerificationHtmlCaptured("<div class=\"txtTopo\">Mercado RJ</div>", RJ_URL)
        advanceUntilIdle()
        val confirmed = viewModel.state.value.step
        assertTrue(confirmed is ScanState.Confirmation)
        assertEquals("Mercado RJ", (confirmed as ScanState.Confirmation).data.supermarket.name)
    }

    @Test
    fun `cancelVerification returns from HumanVerification to Scanning`() = runTest(dispatcher) {
        val viewModel = ScanViewModel(
            FakePurchaseRepository(),
            verificationRequiredScraper(),
            parseDispatcher = dispatcher
        )

        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.step is ScanState.HumanVerification)

        viewModel.cancelVerification()

        assertTrue(viewModel.state.value.step is ScanState.Scanning)
    }

    @Test
    fun `onVerificationFailed transitions HumanVerification to VerificationTimedOut and retry returns to Scanning`() =
        runTest(dispatcher) {
            val viewModel = ScanViewModel(
                FakePurchaseRepository(),
                verificationRequiredScraper(),
                parseDispatcher = dispatcher
            )

            viewModel.onQrDetected(RJ_URL)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.step is ScanState.HumanVerification)

            viewModel.onVerificationFailed(ScanFailure.VerificationTimedOut)

            assertEquals(ScanState.Error(ScanFailure.VerificationTimedOut), viewModel.state.value.step)

            viewModel.retry()
            assertTrue(viewModel.state.value.step is ScanState.Scanning)
        }

    @Test
    fun `stale verification callbacks are ignored after cancelVerification`() = runTest(dispatcher) {
        val scraper = object : NfceScraper {
            override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> = Result.failure(
                NfceScrapeException.VerificationRequired(
                    url = RJ_URL,
                    stateUf = "RJ",
                    allowedHosts = listOf("consultadfe.fazenda.rj.gov.br")
                )
            )

            override fun parseHtml(html: String, url: String): Result<NfceScrapedData> =
                Result.success(sampleData())
        }
        val viewModel = ScanViewModel(FakePurchaseRepository(), scraper, parseDispatcher = dispatcher)

        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()
        viewModel.cancelVerification()

        viewModel.onVerificationHtmlCaptured("<div class=\"txtTopo\">Mercado RJ</div>", RJ_URL)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.step is ScanState.Scanning)

        viewModel.onVerificationFailed(ScanFailure.NetworkError)
        assertTrue(viewModel.state.value.step is ScanState.Scanning)
    }

    @Test
    fun `stale verification callbacks are ignored after transitioning to Confirmation`() = runTest(dispatcher) {
        val scraper = object : NfceScraper {
            override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> = Result.failure(
                NfceScrapeException.VerificationRequired(
                    url = RJ_URL,
                    stateUf = "RJ",
                    allowedHosts = listOf("consultadfe.fazenda.rj.gov.br")
                )
            )

            override fun parseHtml(html: String, url: String): Result<NfceScrapedData> =
                Result.success(sampleData())
        }
        val viewModel = ScanViewModel(FakePurchaseRepository(), scraper, parseDispatcher = dispatcher)

        viewModel.onQrDetected(RJ_URL)
        advanceUntilIdle()

        viewModel.onVerificationHtmlCaptured("<div class=\"txtTopo\">Mercado RJ</div>", RJ_URL)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.step is ScanState.Confirmation)

        viewModel.onVerificationFailed(ScanFailure.NetworkError)
        assertTrue(viewModel.state.value.step is ScanState.Confirmation)

        viewModel.onVerificationHtmlCaptured("<div class=\"txtTopo\">Outro</div>", RJ_URL)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.step is ScanState.Confirmation)
    }

    @Test
    fun `onAccessKeySubmitted opens HumanVerification with prefill and parses captured HTML`() = runTest(dispatcher) {
        val base43 = "4326121234567800019965204000196603112345678"
        val validRsKey = base43 + NfceAccessKey.computeCheckDigit(base43)
        var receivedAccessKey: String? = null
        val scraper = object : NfceScraper {
            override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> =
                Result.failure(AssertionError("Não deve chamar scrapeUrl na consulta por chave"))

            override fun parseHtml(html: String, url: String): Result<NfceScrapedData> =
                Result.failure(NfceScrapeException.ParseFailure("Sem chave"))

            override fun parseHtmlForAccessKey(
                html: String,
                url: String,
                accessKey: String
            ): Result<NfceScrapedData> {
                receivedAccessKey = accessKey
                return Result.success(sampleData(accessKey))
            }
        }
        val viewModel = ScanViewModel(FakePurchaseRepository(), scraper, parseDispatcher = dispatcher)

        viewModel.onAccessKeySubmitted(NfceAccessKey.format(validRsKey))

        val step = viewModel.state.value.step
        assertTrue(step is ScanState.HumanVerification)
        val verification = step as ScanState.HumanVerification
        assertEquals("RS", verification.stateUf)
        assertEquals(validRsKey, verification.prefillAccessKey)
        assertTrue(verification.prefillSelectors.isNotEmpty())

        viewModel.onVerificationHtmlCaptured("<div class=\"txtTopo\">Mercado RS</div>", verification.url)
        advanceUntilIdle()

        assertEquals(validRsKey, receivedAccessKey)
        assertTrue(viewModel.state.value.step is ScanState.Confirmation)
    }

    @Test
    fun `onAccessKeySubmitted reports invalid key and unsupported state`() = runTest(dispatcher) {
        val viewModel = ScanViewModel(FakePurchaseRepository(), successfulScraper(), parseDispatcher = dispatcher)

        val base43 = "4326121234567800019965204000196603112345678"
        val badDv = (NfceAccessKey.computeCheckDigit(base43) + 1) % 10
        viewModel.onAccessKeySubmitted("$base43$badDv")
        assertEquals(
            ScanState.Error(ScanFailure.InvalidAccessKey(NfceAccessKey.InvalidReason.INVALID_CHECK_DIGIT)),
            viewModel.state.value.step
        )

        val acBase43 = "1226121234567800019965204000196603112345678"
        val acKey = acBase43 + NfceAccessKey.computeCheckDigit(acBase43)
        viewModel.onAccessKeySubmitted(acKey)
        val errorStep = viewModel.state.value.step
        assertTrue(errorStep is ScanState.Error)
        val failure = (errorStep as ScanState.Error).failure
        assertTrue(failure is ScanFailure.UnsupportedState)
        assertEquals("AC", (failure as ScanFailure.UnsupportedState).detectedUf)
    }

    private fun verificationRequiredScraper(): NfceScraper = object : NfceScraper {
        override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> = Result.failure(
            NfceScrapeException.VerificationRequired(
                url = RJ_URL,
                stateUf = "RJ",
                allowedHosts = listOf("consultadfe.fazenda.rj.gov.br")
            )
        )

        override fun parseHtml(html: String, url: String): Result<NfceScrapedData> =
            Result.failure(NfceScrapeException.ParseFailure("Sem itens"))
    }

    private fun successfulScraper(): NfceScraper = object : NfceScraper {
        override suspend fun scrapeUrl(url: String): Result<NfceScrapedData> = Result.success(sampleData())
        override fun parseHtml(html: String, url: String): Result<NfceScrapedData> = Result.success(sampleData())
    }

    private fun sampleData(
        key: String = "33260993015006000113651040003070441999999999"
    ): NfceScrapedData = NfceScrapedData(
        key,
        supermarket = NfceSupermarketInfo(name = "Mercado RJ", state = "RJ"),
        items = listOf(
            NfceScrapedItem(name = "Produto", quantity = 1.0, unit = "UN", price = 10.0)
        ),
        totalPrice = 10.0,
        date = "2024-07-03"
    )

    private class FakePurchaseRepository(
        var result: SavePurchaseResult = SavePurchaseResult(1L, alreadyExisted = false),
        private val failSaves: Boolean = false
    ) : PurchaseRepository {
        val saved = mutableListOf<Purchase>()

        override fun getPurchases(): Flow<List<Purchase>> = emptyFlow()
        override suspend fun savePurchase(purchase: Purchase): SavePurchaseResult {
            if (failSaves) throw IllegalStateException("disco cheio")
            saved += purchase
            return result
        }

        override suspend fun deletePurchase(purchaseId: Long) = Unit
        override fun getDashboardStats(): Flow<DashboardStats> = emptyFlow()
        override fun getSpendingByMarket(): Flow<List<Pair<String, Double>>> = emptyFlow()
        override fun getSpendingByDate(): Flow<List<Pair<String, Double>>> = emptyFlow()
        override fun getTopProducts(limit: Int): Flow<List<ProductStats>> = emptyFlow()
        override fun getProductPriceHistory(productName: String): Flow<List<ProductPriceEntry>> = emptyFlow()
        override fun getAllProductNames(): Flow<List<String>> = emptyFlow()
    }

    private companion object {
        const val RJ_URL =
            "https://consultadfe.fazenda.rj.gov.br/consulta?p=33260993015006000113651040003070441999999999"
    }
}
