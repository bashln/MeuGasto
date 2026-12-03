package com.prati.meugasto.domain.nfce

import com.prati.meugasto.domain.nfce.parser.NfceHtmlParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfceHtmlParserTest {

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/nfce/$name")) { "fixture ausente: $name" }.readText()

    private fun qr(uf: String, keyPrefix: String): NfceQrCode =
        NfceQrCode(
            accessKey = keyPrefix.padEnd(44, '0').take(44),
            uf = uf,
            rawUrl = "https://portal.exemplo.gov.br/qrcode?p=$keyPrefix",
            version = 2
        )

    @Test
    fun `ES real extrai itens totais desconto e pagamento`() {
        val data = NfceHtmlParsers.forLayout(NfceLayout.TAB_RESULT)
            .parse(fixture("es-tabresult.html"), qr("ES", "32200112345678000199650010000000011000000016"))

        assertEquals(4, data.items.size)
        assertEquals("PRODUTO 1", data.items.first().name)
        assertEquals("00000001", data.items.first().code)
        assertEquals(16.99, data.items.first().price, 0.001)

        assertEquals(258.54, data.totalPrice, 0.001)
        assertEquals(262.52, data.itemsTotal!!, 0.001)
        assertEquals(3.98, data.declaredDiscount!!, 0.001)
        assertEquals("Dinheiro", data.paymentMethod)

        assertEquals("ESTABELECIMENTO", data.supermarket.name)
        assertEquals("12.345.678/0000-00", data.supermarket.cnpj)
        assertEquals("ES", data.supermarket.state)
    }

    @Test
    fun `SVRS do RS extrai quantidade decimal e desconto`() {
        val data = NfceHtmlParsers.forLayout(NfceLayout.SVRS_ITEM)
            .parse(fixture("rs-svrs.html"), qr("RS", "43200112345678000199650010000000011000000016"))

        assertEquals(2, data.items.size)
        assertEquals(0.75, data.items.first().quantity, 0.001)
        assertEquals("KG", data.items.first().unit)
        assertEquals(7.50, data.items.first().price, 0.001)

        assertEquals(10.00, data.totalPrice, 0.001)
        assertEquals(11.00, data.itemsTotal!!, 0.001)
        assertEquals(1.00, data.declaredDiscount!!, 0.001)
        assertEquals("Dinheiro", data.paymentMethod)
        assertEquals("SUPERMERCADO MODELO", data.supermarket.name)
    }

    @Test
    fun `template tabResult de PE`() {
        val data = NfceHtmlParsers.forLayout(NfceLayout.TAB_RESULT)
            .parse(fixture("pe-tabresult.html"), qr("PE", "26200112345678000199650010000000011000000016"))

        assertEquals(2, data.items.size)
        assertEquals(21.25, data.totalPrice, 0.001)
        assertEquals("Cartão de Crédito", data.paymentMethod)
        assertNotNull(data.supermarket.cnpj)
    }

    @Test
    fun `html sem itens falha com mensagem clara`() {
        try {
            NfceHtmlParsers.forLayout(NfceLayout.TAB_RESULT)
                .parse("<html><body>Portal indisponível</body></html>", qr("SP", "35200112345678000199650010000000011000000016"))
            throw AssertionError("esperava IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Nenhum item"))
        }
    }
}
