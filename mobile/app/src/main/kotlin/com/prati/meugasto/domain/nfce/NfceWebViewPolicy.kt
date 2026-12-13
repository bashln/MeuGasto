package com.prati.meugasto.domain.nfce

import java.net.URI

object NfceWebViewPolicy {
    private val digitsOnly44 = Regex("""^\d{44}$""")
    private val safeCssSelector = Regex("""^[#.\w\[\]='"\-*\s]+$""")

    /**
     * Captura o HTML da página e de eventuais iframes de mesma origem (alguns
     * portais SVRS/SEFAZ renderizam o DANFE em um iframe interno). Iframes
     * cross-origin (como CAPTCHA) são ignorados sem erro.
     */
    const val CAPTURE_HTML_JS =
        "(function(){var html=document.documentElement?document.documentElement.outerHTML:'';" +
            "var frames=document.querySelectorAll('iframe');" +
            "for(var i=0;i<frames.length;i++){try{var doc=frames[i].contentDocument;" +
            "if(doc&&doc.documentElement){html+='\\n'+doc.documentElement.outerHTML;}}catch(e){}}" +
            "return html;})()"

    /**
     * Gera um script seguro para pré-preencher o campo da chave de acesso no
     * portal da SEFAZ quando o campo estiver vazio. Nunca clica nem interage
     * com CAPTCHA ou botão de envio.
     */
    fun buildPrefillAccessKeyScript(accessKey: String, selectors: List<String>): String? {
        if (!digitsOnly44.matches(accessKey)) return null
        val sanitizedSelectors = (selectors + "input[maxlength='44']")
            .map { it.trim() }
            .filter { it.isNotEmpty() && safeCssSelector.matches(it) }
            .distinct()
        if (sanitizedSelectors.isEmpty()) return null

        val selectorsJson = sanitizedSelectors.joinToString(",") { selector ->
            "\"${selector.replace("\\", "\\\\").replace("\"", "\\\"")}\""
        }
        return "(function(){" +
            "var key='$accessKey';" +
            "var selectors=[$selectorsJson];" +
            "for(var i=0;i<selectors.length;i++){" +
            "var el=document.querySelector(selectors[i]);" +
            "if(el&&!el.disabled&&!el.readOnly&&(!el.value||el.value.trim()==='')){" +
            "el.value=key;" +
            "el.dispatchEvent(new Event('input',{bubbles:true}));" +
            "el.dispatchEvent(new Event('change',{bubbles:true}));" +
            "return true;" +
            "}}return false;})();"
    }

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
