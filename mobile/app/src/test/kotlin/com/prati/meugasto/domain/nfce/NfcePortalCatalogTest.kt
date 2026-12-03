package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcePortalCatalogTest {

    @Test
    fun `resolve portal pela UF`() {
        assertEquals(NfceLayout.SVRS_ITEM, NfcePortalCatalog.byUf("RS")?.layout)
        assertEquals(NfceFetchMode.WEBVIEW, NfcePortalCatalog.byUf("sp")?.fetchMode)
        assertNull(NfcePortalCatalog.byUf("PR"))
    }

    @Test
    fun `lista apenas UFs registradas`() {
        assertEquals(listOf("RS", "RJ", "ES", "PE", "SC", "SP"), NfcePortalCatalog.supportedUfs())
        assertTrue(NfcePortalCatalog.supports("PE"))
        assertFalse(NfcePortalCatalog.supports("MA"))
    }

    @Test
    fun `aceita host da propria UF inclusive redirect do RS`() {
        val rs = NfcePortalCatalog.byUf("RS")!!

        assertTrue(NfcePortalCatalog.accepts(rs, "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=x"))
        assertTrue(NfcePortalCatalog.accepts(rs, "https://dfe-portal.svrs.rs.gov.br/Dfe/QrCodeNFce?p=x"))
    }

    @Test
    fun `rejeita host de outra UF`() {
        val sp = NfcePortalCatalog.byUf("SP")!!

        assertFalse(NfcePortalCatalog.accepts(sp, "https://nfce.sefaz.pe.gov.br/nfce/consulta?p=x"))
        assertFalse(NfcePortalCatalog.accepts(sp, "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx?p=x"))
    }

    @Test
    fun `rejeita esquema e userinfo invalidos`() {
        val sp = NfcePortalCatalog.byUf("SP")!!

        assertFalse(NfcePortalCatalog.accepts(sp, "ftp://www.nfce.fazenda.sp.gov.br/qrcode?p=x"))
        assertFalse(NfcePortalCatalog.accepts(sp, "https://user@www.nfce.fazenda.sp.gov.br/qrcode?p=x"))
    }

    @Test
    fun `promove QR http para https no host conhecido`() {
        val sp = NfcePortalCatalog.byUf("SP")!!

        val promoted = NfcePortalCatalog.promoteToHttps("http://www.nfce.fazenda.sp.gov.br/qrcode?p=x", sp)
        assertTrue(promoted.startsWith("https://www.nfce.fazenda.sp.gov.br/qrcode"))

        val untouched = NfcePortalCatalog.promoteToHttps("http://evil.example.com/qrcode?p=x", sp)
        assertTrue(untouched.startsWith("http://evil.example.com"))
    }

    @Test
    fun `ES esta validada por fixture real`() {
        val es = NfcePortalCatalog.byUf("ES")
        assertNotNull(es)
        assertTrue(es!!.validated)
    }
}
