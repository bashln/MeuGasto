package com.prati.meugasto.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportContactTest {

    @Test
    fun `mailto inclui endereco versao e assunto sem espacos crus`() {
        val url = SupportContact.mailtoUrl("0.5.8.0", "pe")

        assertTrue(url.startsWith("mailto:${SupportContact.EMAIL}?subject="))
        assertTrue(url.contains("v0.5.8.0"))
        assertTrue(url.contains("PE"))
        assertTrue(!url.substringAfter("subject=").contains(" "))
    }

    @Test
    fun `mailto sem estado continua valido`() {
        val url = SupportContact.mailtoUrl("0.5.8.0")

        assertEquals("mailto:${SupportContact.EMAIL}?subject=Suporte%20MeuGasto%20%E2%80%94%20v0.5.8.0", url)
    }

    @Test
    fun `politica de privacidade tem url https publica`() {
        assertTrue(SupportContact.PRIVACY_URL.startsWith("https://"))
    }
}
