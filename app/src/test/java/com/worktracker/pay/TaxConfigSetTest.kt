package com.worktracker.pay

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TaxConfigSetTest {

    private fun ed(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()

    @Test
    fun ukTaxYearStart_boundaryIsSixthOfApril() {
        assertEquals(2026, TaxConfigSet.ukTaxYearStart(ed(2026, 4, 6)))
        assertEquals(2025, TaxConfigSet.ukTaxYearStart(ed(2026, 4, 5)))
        assertEquals(2026, TaxConfigSet.ukTaxYearStart(ed(2027, 1, 1)))
        assertEquals(2027, TaxConfigSet.ukTaxYearStart(ed(2027, 4, 6)))
    }

    @Test
    fun forEpochDay_picksMatchingYear_orLatest() {
        val set = TaxConfigSet(listOf(
            TaxYearConfig(taxYearStart = 2026, sspWeeklyRate = 123.25),
            TaxYearConfig(taxYearStart = 2027, sspWeeklyRate = 130.0)
        ))
        assertEquals(123.25, set.forEpochDay(ed(2026, 6, 1)).sspWeeklyRate, 0.001)
        assertEquals(130.0, set.forEpochDay(ed(2027, 6, 1)).sspWeeklyRate, 0.001)
        // A year beyond the set falls back to the latest known year.
        assertEquals(2027, set.forEpochDay(ed(2035, 6, 1)).taxYearStart)
    }

    @Test
    fun defaultSet_coversFiveFrozenYears() {
        assertEquals(listOf(2026, 2027, 2028, 2029, 2030), TaxConfigSet.DEFAULT.configs.map { it.taxYearStart })
        // All frozen to the same figures.
        assertEquals(12570.0, TaxConfigSet.DEFAULT.forEpochDay(ed(2029, 6, 1)).personalAllowance, 0.001)
    }
}
