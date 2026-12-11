package io.github.ak800i.bblog.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OneRmFormulaTest {
    @Test
    fun oconnerMatchesOriginalApp() {
        assertEquals(125.0, OneRmFormula.OCONNER.estimate(100.0, 10), 1e-9)
    }

    @Test
    fun brzycki() {
        assertEquals(100.0 / (1.0278 - 0.278), OneRmFormula.BRZYCKI.estimate(100.0, 10), 1e-9)
    }

    @Test
    fun lander() {
        assertEquals(10000.0 / (101.3 - 26.7123), OneRmFormula.LANDER.estimate(100.0, 10), 1e-9)
    }

    @Test
    fun singleRepIsTheWeight() {
        OneRmFormula.entries.forEach { assertEquals(80.0, it.estimate(80.0, 1), 1e-9) }
    }

    @Test
    fun zeroRepsGivesZero() {
        OneRmFormula.entries.forEach { assertEquals(0.0, it.estimate(80.0, 0), 1e-9) }
    }

    @Test
    fun brzyckiNeverExplodesForHighReps() {
        val v = OneRmFormula.BRZYCKI.estimate(50.0, 40)
        assert(v.isFinite() && v > 0)
    }
}
