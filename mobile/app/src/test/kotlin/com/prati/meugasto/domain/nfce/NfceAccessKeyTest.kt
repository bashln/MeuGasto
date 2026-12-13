package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NfceAccessKeyTest {

    private fun buildValidKey(
        cuf: String = "43",
        aamm: String = "2612",
        cnpj: String = "12345678000199",
        model: String = "65",
        serie: String = "204",
        number: String = "000196603",
        tpEmis: String = "1",
        cnf: String = "12345678"
    ): String {
        val base43 = "$cuf$aamm$cnpj$model$serie$number$tpEmis$cnf"
        val dv = NfceAccessKey.computeCheckDigit(base43)
        return "$base43$dv"
    }

    @Test
    fun `validates independent hardcoded Modulo 11 NFC-e check digit vector`() {
        // Vetores independentes verificados fora da funcao sob teste:
        // 1) soma 517, mod 11 igual a 0, DV 0 (caso especial resto 0/1)
        val vectorZeroDv = "43261212345678000199650010000000011000000010"
        assertEquals(0, NfceAccessKey.computeCheckDigit(vectorZeroDv.take(43)))
        assertEquals(
            NfceAccessKey.ValidationResult.Valid(vectorZeroDv, "RS"),
            NfceAccessKey.validate(vectorZeroDv)
        )

        // 2) soma 519, mod 11 igual a 2, DV 9 (caso geral 11 menos resto)
        val vectorNonZeroDv = "43261212345678000199650010000000011000000029"
        assertEquals(9, NfceAccessKey.computeCheckDigit(vectorNonZeroDv.take(43)))
        assertEquals(
            NfceAccessKey.ValidationResult.Valid(vectorNonZeroDv, "RS"),
            NfceAccessKey.validate(vectorNonZeroDv)
        )
    }

    @Test
    fun `validates well-formed NFC-e keys across supported states`() {
        val rsKey = buildValidKey(cuf = "43")
        val rjKey = buildValidKey(cuf = "33")

        assertEquals(NfceAccessKey.ValidationResult.Valid(rsKey, "RS"), NfceAccessKey.validate(rsKey))
        assertEquals(NfceAccessKey.ValidationResult.Valid(rjKey, "RJ"), NfceAccessKey.validate(NfceAccessKey.format(rjKey)))
    }

    @Test
    fun `rejects wrong length unknown uf invalid month non-nfce model and bad check digit`() {
        assertEquals(
            NfceAccessKey.ValidationResult.Invalid(NfceAccessKey.InvalidReason.WRONG_LENGTH),
            NfceAccessKey.validate("432612")
        )
        assertEquals(
            NfceAccessKey.ValidationResult.Invalid(NfceAccessKey.InvalidReason.UNKNOWN_UF),
            NfceAccessKey.validate(buildValidKey(cuf = "99"))
        )
        assertEquals(
            NfceAccessKey.ValidationResult.Invalid(NfceAccessKey.InvalidReason.INVALID_MONTH),
            NfceAccessKey.validate(buildValidKey(aamm = "2613"))
        )

        val nfeKey = buildValidKey(model = "55")
        assertEquals(
            NfceAccessKey.ValidationResult.Invalid(NfceAccessKey.InvalidReason.NOT_NFCE_MODEL),
            NfceAccessKey.validate(nfeKey)
        )
        assertTrue(NfceAccessKey.isNotNfceNfeModel(nfeKey))

        val rsKey = buildValidKey(cuf = "43")
        val wrongDv = ((rsKey.last() - '0' + 1) % 10).toString()
        val corrupted = rsKey.dropLast(1) + wrongDv
        assertEquals(
            NfceAccessKey.ValidationResult.Invalid(NfceAccessKey.InvalidReason.INVALID_CHECK_DIGIT),
            NfceAccessKey.validate(corrupted)
        )
        assertFalse(NfceAccessKey.isNotNfceNfeModel(rsKey))
    }

    @Test
    fun `extractFromText recovers formatted key across receipt lines and OCR lookalikes`() {
        val rsKey = buildValidKey(cuf = "43")
        val formatted = NfceAccessKey.format(rsKey)
        val wrapped = formatted.substring(0, 24) + "\n" + formatted.substring(25)

        val receiptText = """
            Consulte pela Chave de Acesso em http://www.nfe.rs.gov.br
            CHAVE DE ACESSO
            $wrapped
            CONSUMIDOR
            Protocolo de Autorizacao: 243262415715653
        """.trimIndent()

        assertEquals(rsKey, NfceAccessKey.extractFromText(receiptText))

        // OCR confunde 0->O e 1->I em linha predominantemente numérica
        val noisyLine = formatted.replaceFirst('0', 'O').replaceFirst('1', 'I')
        assertEquals(rsKey, NfceAccessKey.extractFromText("CHAVE DE ACESSO\n$noisyLine\nOBRIGADO"))
    }

    @Test
    fun `extractFromText ignores invalid check digits and blank text`() {
        val rsKey = buildValidKey(cuf = "43")
        val corrupted = rsKey.dropLast(1) + ((rsKey.last() - '0' + 3) % 10)
        assertNull(NfceAccessKey.extractFromText("CHAVE\n${NfceAccessKey.format(corrupted)}"))
        assertNull(NfceAccessKey.extractFromText("   "))
    }

    @Test
    fun `resolveConsultation routes supported states to allowed HTTPS portals and reports unsupported states`() {
        val rsKey = buildValidKey(cuf = "43")
        val ready = NfceAccessKey.resolveConsultation(rsKey)
        assertTrue(ready is NfceAccessKey.ConsultationTarget.Ready)
        val rsTarget = ready as NfceAccessKey.ConsultationTarget.Ready
        assertEquals("RS", rsTarget.uf)
        assertEquals(rsKey, rsTarget.accessKey)
        assertTrue(
            NfceWebViewPolicy.isAllowedTopLevelNavigation(rsTarget.lookupUrl, rsTarget.allowedHosts)
        )
        assertTrue(rsTarget.inputSelectors.isNotEmpty())

        val acKey = buildValidKey(cuf = "12")
        val unsupported = NfceAccessKey.resolveConsultation(acKey)
        assertTrue(unsupported is NfceAccessKey.ConsultationTarget.UnsupportedState)
        assertEquals("AC", (unsupported as NfceAccessKey.ConsultationTarget.UnsupportedState).detectedUf)
    }

    @Test
    fun `frame stabilizer requires consecutive matching keys before confirming`() {
        val keyA = buildValidKey(cuf = "43", cnf = "11111111")
        val keyB = buildValidKey(cuf = "43", cnf = "22222222")
        val stabilizer = AccessKeyFrameStabilizer(requiredConfirmations = 2)

        assertNull(stabilizer.observe(null))
        assertNull(stabilizer.observe(keyA))
        assertNull(stabilizer.observe(keyB))
        assertEquals(keyB, stabilizer.observe(keyB))

        stabilizer.reset()
        assertNull(stabilizer.observe(keyB))
    }
}
