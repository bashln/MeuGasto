package com.prati.meugasto.domain.nfce

/**
 * Validação, formatação e extração (OCR) de chaves de acesso NFC-e (44 dígitos).
 *
 * Estrutura MOC:
 *  - [0..1]   cUF (código IBGE)
 *  - [2..5]   AAMM (ano e mês de emissão)
 *  - [6..19]  CNPJ do emitente
 *  - [20..21] mod (65 = NFC-e, 55 = NF-e)
 *  - [22..24] serie
 *  - [25..33] nNF
 *  - [34]     tpEmis
 *  - [35..42] cNF
 *  - [43]     cDV (dígito verificador Módulo 11)
 */
object NfceAccessKey {
    const val LENGTH = 44
    private const val MODEL_NFCE = "65"
    private const val MODEL_NFE = "55"

    private val candidateSequenceRegex = Regex("""(?:\d[\s.\-]*){44}""")

    sealed interface ValidationResult {
        data class Valid(val digits: String, val uf: String) : ValidationResult
        data class Invalid(val reason: InvalidReason) : ValidationResult
    }

    enum class InvalidReason {
        WRONG_LENGTH,
        UNKNOWN_UF,
        INVALID_MONTH,
        NOT_NFCE_MODEL,
        INVALID_CHECK_DIGIT
    }

    sealed interface ConsultationTarget {
        data class Ready(
            val accessKey: String,
            val uf: String,
            val lookupUrl: String,
            val allowedHosts: List<String>,
            val inputSelectors: List<String>
        ) : ConsultationTarget

        data class InvalidKey(val reason: InvalidReason) : ConsultationTarget

        data class UnsupportedState(
            val detectedUf: String?,
            val supportedUfs: List<String>
        ) : ConsultationTarget
    }

    fun sanitize(raw: String): String = raw.filter(Char::isDigit)

    fun format(raw: String): String =
        sanitize(raw).take(LENGTH).chunked(4).joinToString(" ")

    fun computeCheckDigit(first43Digits: String): Int {
        require(first43Digits.length == LENGTH - 1 && first43Digits.all(Char::isDigit)) {
            "São necessários exatamente 43 dígitos para calcular o dígito verificador."
        }
        var sum = 0
        var weight = 2
        for (i in first43Digits.length - 1 downTo 0) {
            sum += (first43Digits[i] - '0') * weight
            weight = if (weight == 9) 2 else weight + 1
        }
        val remainder = sum % 11
        return if (remainder == 0 || remainder == 1) 0 else 11 - remainder
    }

    fun validate(raw: String): ValidationResult {
        val digits = sanitize(raw)
        if (digits.length != LENGTH) {
            return ValidationResult.Invalid(InvalidReason.WRONG_LENGTH)
        }

        val uf = NfceUf.fromAccessKey(digits)
            ?: return ValidationResult.Invalid(InvalidReason.UNKNOWN_UF)

        val month = digits.substring(4, 6).toIntOrNull()
        if (month == null || month !in 1..12) {
            return ValidationResult.Invalid(InvalidReason.INVALID_MONTH)
        }

        val model = digits.substring(20, 22)
        if (model != MODEL_NFCE) {
            return ValidationResult.Invalid(InvalidReason.NOT_NFCE_MODEL)
        }

        val expectedDv = computeCheckDigit(digits.substring(0, LENGTH - 1))
        val actualDv = digits[LENGTH - 1] - '0'
        if (actualDv != expectedDv) {
            return ValidationResult.Invalid(InvalidReason.INVALID_CHECK_DIGIT)
        }

        return ValidationResult.Valid(digits = digits, uf = uf)
    }

    fun isNotNfceNfeModel(raw: String): Boolean {
        val digits = sanitize(raw)
        return digits.length == LENGTH && digits.substring(20, 22) == MODEL_NFE
    }

    /**
     * Procura uma chave NFC-e válida (cUF + mês + modelo 65 + Módulo 11) em texto
     * bruto retornado por OCR. Aceita espaços, pontos, hífens e quebras de linha
     * entre os blocos de 4 dígitos.
     */
    fun extractFromText(rawText: String): String? {
        if (rawText.isBlank()) return null

        findFirstValidCandidate(rawText)?.let { return it }

        // Fallback conservador: em linhas predominantemente numéricas, corrige
        // confusões clássicas de OCR (O/o -> 0, I/l -> 1) e tenta novamente.
        val normalized = normalizeDigitHeavyLines(rawText)
        if (normalized != rawText) {
            findFirstValidCandidate(normalized)?.let { return it }
        }
        return null
    }

    fun resolveConsultation(rawKey: String): ConsultationTarget {
        val valid = when (val result = validate(rawKey)) {
            is ValidationResult.Valid -> result
            is ValidationResult.Invalid -> return ConsultationTarget.InvalidKey(result.reason)
        }

        val spec = NfcePortalCatalog.byUf(valid.uf)
        val lookupUrl = spec?.accessKeyLookupUrl
        if (spec == null || lookupUrl.isNullOrBlank()) {
            return ConsultationTarget.UnsupportedState(
                detectedUf = valid.uf,
                supportedUfs = NfcePortalCatalog.accessKeySupportedUfs()
            )
        }

        return ConsultationTarget.Ready(
            valid.digits,
            uf = spec.uf,
            lookupUrl = lookupUrl,
            allowedHosts = NfcePortalCatalog.allowedHosts(spec),
            inputSelectors = spec.accessKeyInputSelectors
        )
    }

    private fun findFirstValidCandidate(text: String): String? {
        // Primeiro testa janelas contínuas de 44 dígitos (com separadores comuns).
        for (match in candidateSequenceRegex.findAll(text)) {
            val digits = sanitize(match.value)
            if (validate(digits) is ValidationResult.Valid) {
                return digits
            }
        }

        // Caso um bloco tenha mais de 44 dígitos colados (ex.: protocolo junto),
        // desliza uma janela de 44 sobre sequências numéricas longas.
        val longRuns = Regex("""\d[\d\s.\-]{43,}""").findAll(text)
        for (match in longRuns) {
            val digits = sanitize(match.value)
            if (digits.length <= LENGTH) continue
            for (start in 0..(digits.length - LENGTH)) {
                val slice = digits.substring(start, start + LENGTH)
                if (validate(slice) is ValidationResult.Valid) {
                    return slice
                }
            }
        }
        return null
    }

    private fun normalizeDigitHeavyLines(text: String): String =
        text.lines().joinToString("\n") { line ->
            val nonSpace = line.count { !it.isWhitespace() }
            val digits = line.count(Char::isDigit)
            if (nonSpace >= 8 && digits * 10 >= nonSpace * 7) {
                buildString(line.length) {
                    for (ch in line) {
                        append(
                            when (ch) {
                                'O', 'o', 'D', 'Q' -> '0'
                                'I', 'l', '|' -> '1'
                                'S', 's' -> '5'
                                'B' -> '8'
                                else -> ch
                            }
                        )
                    }
                }
            } else {
                line
            }
        }
}

/**
 * Exige que a mesma chave válida apareça em [requiredConfirmations] frames
 * consecutivos (ou recentes) antes de disparar a consulta, evitando falsos
 * positivos isolados do OCR.
 */
class AccessKeyFrameStabilizer(
    private val requiredConfirmations: Int = 2
) {
    private var lastKey: String? = null
    private var count: Int = 0

    @Synchronized
    fun observe(detectedKey: String?): String? {
        if (detectedKey == null) return null
        if (detectedKey == lastKey) {
            count++
        } else {
            lastKey = detectedKey
            count = 1
        }
        return if (count >= requiredConfirmations) detectedKey else null
    }

    @Synchronized
    fun reset() {
        lastKey = null
        count = 0
    }
}
