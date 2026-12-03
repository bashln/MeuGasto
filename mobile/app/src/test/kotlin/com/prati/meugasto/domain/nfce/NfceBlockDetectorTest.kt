package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NfceBlockDetectorTest {

    @Test
    fun `200 com pagina de waf e bloqueio`() {
        val body = """<html><body>Request Rejected
            The requested URL was rejected. Please consult with your administrator.
            Your support ID is: 1234</body></html>"""

        assertEquals(BlockReason.Waf, NfceBlockDetector.detect(200, body))
    }

    @Test
    fun `pagina que exige javascript`() {
        assertEquals(
            BlockReason.JavaScriptRequired,
            NfceBlockDetector.detect(200, "<noscript>Please enable JavaScript to view the page content.</noscript>")
        )
    }

    @Test
    fun `pagina de captcha tem precedencia sobre status`() {
        assertEquals(BlockReason.Captcha, NfceBlockDetector.detect(403, "<div class=\"g-recaptcha\">captcha</div>"))
        assertEquals(BlockReason.Captcha, NfceBlockDetector.detect(200, "<title>Just a moment...</title>"))
    }

    @Test
    fun `status de bloqueio sem marcador ainda e waf`() {
        assertEquals(BlockReason.Waf, NfceBlockDetector.detect(503, "<html>indisponível</html>"))
    }

    @Test
    fun `pagina normal nao e bloqueio`() {
        assertNull(NfceBlockDetector.detect(200, "<table id=\"tabResult\"><tr><td>Produto</td></tr></table>"))
    }
}
