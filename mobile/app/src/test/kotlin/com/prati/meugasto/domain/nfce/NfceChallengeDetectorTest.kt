package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfceChallengeDetectorTest {

    @Test
    fun `detects cloudflare turnstile and interstitial challenges on 403 503 and 200`() {
        val turnstileHtml = """
            <html><head><title>Just a moment...</title></head>
            <body><div class="cf-turnstile" data-sitekey="abc"></div>
            <script src="https://challenges.cloudflare.com/turnstile/v0/api.js"></script></body></html>
        """.trimIndent()
        val interstitialHtml = """
            <html><body>Checking your browser before accessing the portal.
            <script src="/cdn-cgi/challenge-platform/h/b/orchestrate/chl_page/v1"></script></body></html>
        """.trimIndent()

        assertTrue(NfceChallengeDetector.isChallengeHtml(turnstileHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(403, turnstileHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(503, interstitialHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(200, turnstileHtml))
    }

    @Test
    fun `detects cloudflare waf block on 403 and 429`() {
        val wafHtml = """
            <html><head><title>Attention Required! | Cloudflare</title></head>
            <body>Please enable cookies. Cloudflare Ray ID: 1234567890abcdef</body></html>
        """.trimIndent()

        assertTrue(NfceChallengeDetector.isChallengeResponse(403, wafHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(429, wafHtml))
    }

    @Test
    fun `detects recaptcha and hcaptcha pages`() {
        val recaptchaHtml = """
            <html><body><div class="g-recaptcha" data-sitekey="123"></div>
            <script src="https://www.google.com/recaptcha/api.js"></script></body></html>
        """.trimIndent()
        val hcaptchaHtml = """
            <html><body><div class="h-captcha" data-sitekey="xyz"></div>
            <script src="https://js.hcaptcha.com/1/api.js"></script></body></html>
        """.trimIndent()

        assertTrue(NfceChallengeDetector.isChallengeHtml(recaptchaHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(200, recaptchaHtml))
        assertTrue(NfceChallengeDetector.isChallengeHtml(hcaptchaHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(403, hcaptchaHtml))
    }

    @Test
    fun `detects F5 TSPD challenge on HTTP 200`() {
        val tspdHtml = """
            <html><head><script type="text/javascript" src="/TSPD/1.0.1/script.js"></script></head>
            <body><script>window.bobcmn = "123";</script></body></html>
        """.trimIndent()

        assertTrue(NfceChallengeDetector.isChallengeHtml(tspdHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(200, tspdHtml))
    }

    @Test
    fun `does not trigger on normal 404 or 500 server errors`() {
        val error500 = "<html><body><h1>500 Internal Server Error</h1><p>Tente novamente mais tarde.</p></body></html>"
        val error404 = "<html><body><h1>404 Not Found</h1></body></html>"
        val plain503 = "<html><body><h1>503 Service Unavailable</h1><p>Manutenção programada.</p></body></html>"

        assertFalse(NfceChallengeDetector.isChallengeResponse(500, error500))
        assertFalse(NfceChallengeDetector.isChallengeResponse(404, error404))
        assertFalse(NfceChallengeDetector.isChallengeResponse(503, plain503))
        assertFalse(NfceChallengeDetector.isChallengeHtml(error500))
    }

    @Test
    fun `does not trigger on valid RS and RJ receipt HTML`() {
        val rsReceipt = """
            <html>
                <div class="txtTopo">Supermercado Zaffari</div>
                <span class="text">CNPJ: 93.015.006/0001-13</span>
                <tr id="Item + 1">
                    <td><span class="txtTit">ARROZ BRANCO 5KG</span>
                        <span class="Rqtd"><strong>Qtde.:</strong>1</span>
                        <span class="RUN"><strong>UN: </strong>UN</span>
                    </td>
                    <td><span class="valor">24,90</span></td>
                </tr>
                <div id="linhaTotal"><label>Valor a pagar R$:</label><span class="totalNumb">24,90</span></div>
            </html>
        """.trimIndent()
        val rjReceipt = """
            <html>
                <div class="txtTopo">Supermercado Guanabara</div>
                <span class="txtFixa">FEIJAO PRETO 1KG</span>
                <span class="Rqtd">2</span>
                <span class="RUN">UN</span>
                <span class="RVALOR">15,80</span>
                <span>Valor total R$ 15,80</span>
            </html>
        """.trimIndent()

        assertFalse(NfceChallengeDetector.isChallengeHtml(rsReceipt))
        assertFalse(NfceChallengeDetector.isChallengeResponse(200, rsReceipt))
        assertFalse(NfceChallengeDetector.isChallengeHtml(rjReceipt))
        assertFalse(NfceChallengeDetector.isChallengeResponse(200, rjReceipt))
    }

    @Test
    fun `does not trigger on WAF-only markers on HTTP 200 or blank 403 and 503 responses`() {
        val wafOnlyHtml = """
            <html><body>Attention Required! Cloudflare Ray ID: 123456. Please enable cookies.</body></html>
        """.trimIndent()

        assertFalse(NfceChallengeDetector.isChallengeHtml(wafOnlyHtml))
        assertFalse(NfceChallengeDetector.isChallengeResponse(200, wafOnlyHtml))
        assertFalse(NfceChallengeDetector.isChallengeResponse(403, ""))
        assertFalse(NfceChallengeDetector.isChallengeResponse(403, "   "))
        assertFalse(NfceChallengeDetector.isChallengeResponse(503, ""))
    }

    @Test
    fun `detects incapsula recaptcha net tspd and portuguese human verification on HTTP 200`() {
        val incapsulaHtml = """
            <html><head><script src="/_Incapsula_Resource?SWJIYLWA=719d34d31c8e3a6e6fffd425f7e032f3"></script></head></html>
        """.trimIndent()
        val recaptchaNetHtml = """
            <html><body><script src="https://www.recaptcha.net/recaptcha/api.js"></script></body></html>
        """.trimIndent()
        val tspdAnyVersionHtml = """
            <html><head><script src="/TSPD/2.4.0/script.js"></script></head></html>
        """.trimIndent()
        val ptHumanGateHtml = """
            <html><body><h1>Verificação humana</h1><p>Confirme para continuar.</p></body></html>
        """.trimIndent()

        assertTrue(NfceChallengeDetector.isChallengeResponse(200, incapsulaHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(200, recaptchaNetHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(200, tspdAnyVersionHtml))
        assertTrue(NfceChallengeDetector.isChallengeResponse(200, ptHumanGateHtml))
    }
}
