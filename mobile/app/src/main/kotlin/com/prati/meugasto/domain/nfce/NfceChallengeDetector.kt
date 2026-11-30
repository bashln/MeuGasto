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
        "g-recaptcha",
        "google.com/recaptcha",
        "recaptcha.net/recaptcha",
        "h-captcha",
        "js.hcaptcha.com",
        // F5 / TSPD JS challenge
        "/tspd/",
        "tspd/",
        "bobcmn",
        "incapsula",
        "_incapsula_resource",
        "verificação humana",
        "não sou um robô",
        "verify you are human"
    )

    private val WAF_BLOCK_BODY_MARKERS = listOf(
        "cloudflare",
        "attention required!",
        "ray id",
        "enable javascript and cookies",
        "please enable cookies",
        "captcha",
        "bot protection"
    )

    fun isChallengeHtml(html: String): Boolean {
        if (html.isBlank()) return false
        return containsChallengeMarker(html.lowercase())
    }

    fun isChallengeResponse(statusCode: Int, html: String): Boolean {
        if (html.isBlank()) return false
        val normalized = html.lowercase()
        if (containsChallengeMarker(normalized)) return true
        if (statusCode !in CHALLENGE_STATUS_CODES) return false
        return WAF_BLOCK_BODY_MARKERS.any { marker -> normalized.contains(marker) }
    }

    private fun containsChallengeMarker(normalizedHtml: String): Boolean =
        CHALLENGE_HTML_MARKERS.any { marker -> normalizedHtml.contains(marker) }
}
