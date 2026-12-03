package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class NfceQrCodeTest {

    private val spKey = "35200112345678000199650010000000011000000016"

    @Test
    fun `aceita parametro p com pipes crus`() {
        val qr = NfceQrCodeParser.parse("https://www.nfce.fazenda.sp.gov.br/qrcode?p=$spKey|2|1|1|ABCDEF")

        assertEquals(spKey, qr.accessKey)
        assertEquals("SP", qr.uf)
        assertEquals(2, qr.version)
    }

    @Test
    fun `aceita parametro p percent-encoded`() {
        val qr = NfceQrCodeParser.parse(
            "https://www.nfce.fazenda.sp.gov.br/qrcode?p=$spKey%7C2%7C1%7C1%7CABCDEF"
        )

        assertEquals(spKey, qr.accessKey)
        assertEquals("SP", qr.uf)
    }

    @Test
    fun `aceita chave pelo parametro chNFe`() {
        val url = "https://nfce.sefaz.pe.gov.br/nfce/consulta?chNFe=$spKey"
        val qr = NfceQrCodeParser.parse(url)

        assertEquals(spKey, qr.accessKey)
    }

    @Test
    fun `rejeita QR de homologacao`() {
        val url = "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=43200112345678000199650010000000011000000016|2|2|1|ABC"

        try {
            NfceQrCodeParser.parse(url)
            fail("esperava InvalidUrl")
        } catch (e: NfceScrapeException.InvalidUrl) {
            assertEquals("QR Code de homologação não é aceito.", e.message)
        }
    }

    @Test
    fun `rejeita QR sem chave`() {
        try {
            NfceQrCodeParser.parse("https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=abc")
            fail("esperava InvalidUrl")
        } catch (_: NfceScrapeException.InvalidUrl) {
        }
    }

    @Test
    fun `rejeita chave com UF desconhecida`() {
        val url = "https://portal.exemplo.gov.br/qrcode?p=99200112345678000199650010000000011000000016|2|1|1|ABC"

        try {
            NfceQrCodeParser.parse(url)
            fail("esperava InvalidUrl")
        } catch (_: NfceScrapeException.InvalidUrl) {
        }
    }

    @Test
    fun `deriva a UF do cUF da chave`() {
        assertEquals("RS", NfceUf.fromAccessKey("43200112345678000199650010000000011000000016"))
        assertEquals("RJ", NfceUf.fromAccessKey("33200112345678000199650010000000011000000016"))
        assertEquals("PE", NfceUf.fromAccessKey("26200112345678000199650010000000011000000016"))
        assertEquals(null, NfceUf.fromAccessKey("99200112345678000199650010000000011000000016"))
    }
}
