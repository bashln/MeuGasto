package com.prati.meugasto.domain.nfce

object NfceChallengeDetector {

    private val CHALLENGE_STATUS_CODES = setOf(403, 429, 503)

    private val CHALLENGE_HTML_MARKERS = listOf(
        // Cloudflare Turnstile & JS interstitial
        "cf-turnstile",
        "challenges.cloudflare.com",
        "/cdn-cgi/challenge-platform",
        "just a moment...",
        "checking your browser",
        "cf-browser-verification",
        "__cf_chl_opt",
        // reCAPTCHA
        "g-recaptcha",
        "google.com/recaptcha",
        // hCaptcha
        "h-captcha",
        "js.hcaptcha.com",
        // F5 / TSPD JS challenge
        "tspd/1.0.1",
        "bobcmn",
        "ts-pd"
    )

    private val WAF_BLOCK_BODY_MARKERS = listOf(
        "cloudflare",
        "attention required!",
        "ray id",
        "enable javascript and cookies",
        "please enable cookies",
        "verify you are human",
        "verificação humana",
        "não sou um robô",
        "captcha",
        "incapsula",
        "bot protection"
    )

    fun isChallengeHtml(html: String): Boolean {
        if (html.isBlank()) return false
        val normalized = html.lowercase()
        return CHALLENGE_HTML_MARKERS.any { marker -> normalized.contains(marker) }
    }

    fun isChallengeResponse(statusCode: Int, html: String): Boolean {
        if (isChallengeHtml(html)) return true
        if (statusCode !in CHALLENGE_STATUS_CODES) return false
        if (html.isBlank()) return false
        val normalized = html.lowercase()
        return WAF_BLOCK_BODY_MARKERS.any { marker -> normalized.contains(marker) }
    }
}
