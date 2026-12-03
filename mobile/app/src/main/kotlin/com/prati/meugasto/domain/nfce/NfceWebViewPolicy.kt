package com.prati.meugasto.domain.nfce

import java.net.URI

object NfceWebViewPolicy {

    fun isAllowedTopLevelNavigation(url: String, allowedHosts: List<String>): Boolean {
        if (allowedHosts.isEmpty()) return false
        val normalized = NfceStateRegistry.normalizeQrUrl(url)
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return false
        return allowedHosts.any { allowed -> allowed.equals(host, ignoreCase = true) }
    }

    fun decodeJsEvaluatedHtml(rawResult: String?): String? {
        val trimmed = rawResult?.trim() ?: return null
        if (trimmed.isEmpty() || trimmed == "null") return null

        val unquoted = if (trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"') {
            unescapeJsonString(trimmed.substring(1, trimmed.length - 1))
        } else {
            trimmed
        }

        return unquoted.takeIf { it.isNotBlank() }
    }

    private fun unescapeJsonString(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    '"' -> { out.append('"'); i += 2 }
                    '\\' -> { out.append('\\'); i += 2 }
                    '/' -> { out.append('/'); i += 2 }
                    'b' -> { out.append('\b'); i += 2 }
                    'f' -> { out.append('\u000C'); i += 2 }
                    'n' -> { out.append('\n'); i += 2 }
                    'r' -> { out.append('\r'); i += 2 }
                    't' -> { out.append('\t'); i += 2 }
                    'u' -> {
                        if (i + 5 < value.length) {
                            val hex = value.substring(i + 2, i + 6)
                            val codePoint = hex.toIntOrNull(16)
                            if (codePoint != null) {
                                out.append(codePoint.toChar())
                                i += 6
                            } else {
                                out.append(ch)
                                i++
                            }
                        } else {
                            out.append(ch)
                            i++
                        }
                    }
                    else -> {
                        out.append(next)
                        i += 2
                    }
                }
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }
}
