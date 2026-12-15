package com.prati.meugasto.domain.nfce

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Contrato vivo do motor NFC-e contra os portais da SEFAZ.
 *
 * Só roda com `NFCE_LIVE_CONTRACT=1` (ver `scripts/nfce-contract.sh` e a skill
 * `.claude/skills/verify/`). A nota RS tem URL padrão conhecida; a RJ usa
 * `NFCE_CONTRACT_RJ_URL` porque o repositório não guarda um cupom RJ real.
 */
class NfceLiveContractTest {

    private val rsUrl: String = System.getenv("NFCE_CONTRACT_RS_URL")
        ?: "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=" +
        "43261287558037002080650250003906211005997350|2|1|1|" +
        "078659ffdc0bf92df01e684b34474ad2ed1b792d"

    private val rjUrl: String? = System.getenv("NFCE_CONTRACT_RJ_URL")

    @Test
    fun `RS importa nota real com itens total e data`() = runBlocking {
        assumeTrue("NFCE_LIVE_CONTRACT != 1", System.getenv("NFCE_LIVE_CONTRACT") == "1")
        val expectedKey = NfceQrCodeParser.parse(rsUrl).accessKey

        val data = NfceScraperEngine().scrapeUrl(rsUrl).getOrThrow()

        assertEquals(expectedKey, data.accessKey)
        assertEquals("RS", data.supermarket.state)
        assertTrue(data.supermarket.name.isNotBlank())
        assertTrue("itens vazios", data.items.isNotEmpty())
        assertTrue("total invalido: ${data.totalPrice}", data.totalPrice > 0.0)
        assertTrue(Regex("""\d{4}-\d{2}-\d{2}""").matches(data.date))
    }

    @Test
    fun `RJ importa nota real com itens total e data`() = runBlocking {
        assumeTrue("NFCE_LIVE_CONTRACT != 1", System.getenv("NFCE_LIVE_CONTRACT") == "1")
        assumeTrue("NFCE_CONTRACT_RJ_URL nao configurada", !rjUrl.isNullOrBlank())
        val url = rjUrl!!

        val data = NfceScraperEngine().scrapeUrl(url).getOrThrow()

        assertEquals("RJ", data.supermarket.state)
        assertTrue(data.supermarket.name.isNotBlank())
        assertTrue("itens vazios", data.items.isNotEmpty())
        assertTrue("total invalido: ${data.totalPrice}", data.totalPrice > 0.0)
        assertTrue(Regex("""\d{4}-\d{2}-\d{2}""").matches(data.date))
    }
}
