package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NfceCoverageTest {

    @Test
    fun `cobre as 27 UFs sem repetir`() {
        val states = NfceCoverage.states()

        assertEquals(27, states.size)
        assertEquals(27, states.map { it.uf }.distinct().size)
        assertTrue(states.all { it.name.isNotBlank() })
    }

    @Test
    fun `estados validados aparecem como prontos`() {
        val ready = NfceCoverage.byStatus(NfceCoverageStatus.READY).map { it.uf }

        assertTrue(ready.containsAll(listOf("RS", "RJ", "ES")))
    }

    @Test
    fun `portais implementados sem nota real ficam em teste`() {
        val experimental = NfceCoverage.byStatus(NfceCoverageStatus.EXPERIMENTAL).map { it.uf }

        assertTrue(experimental.containsAll(listOf("PE", "SC", "SP")))
    }

    @Test
    fun `estado sem parser fica pendente`() {
        val pending = NfceCoverage.byStatus(NfceCoverageStatus.PENDING).map { it.uf }

        assertTrue(pending.contains("PR"))
        assertTrue(pending.contains("MA"))
        assertTrue(pending.contains("BA"))
    }

    @Test
    fun `resumo conta os estados por status`() {
        assertEquals("Leitura automática em 3 estados e em teste em 3.", NfceCoverage.summary())
    }
}
