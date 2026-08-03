package com.worktracker.domain

import com.worktracker.pay.UkNation
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BankHolidaysTest {

    @Test
    fun englandWales_2026_matchesKnownDates() {
        val holidays = BankHolidays.forTaxYear(2026, UkNation.ENGLAND_WALES)
        // 2026: Easter Sunday is 5 April, so Good Friday (3 Apr) falls just before this tax
        // year starts; Easter Monday (6 Apr) is the first day of it.
        assertTrue(holidays.contains(LocalDate.of(2026, 4, 6)))  // Easter Monday
        assertTrue(holidays.contains(LocalDate.of(2026, 5, 4)))  // Early May (1st Monday)
        assertTrue(holidays.contains(LocalDate.of(2026, 5, 25))) // Spring bank holiday (last Monday)
        assertTrue(holidays.contains(LocalDate.of(2026, 8, 31))) // Summer bank holiday (last Monday)
        // Christmas Day 2026 is a Friday; Boxing Day (Sat) substitutes to Monday 28th.
        assertTrue(holidays.contains(LocalDate.of(2026, 12, 25)))
        assertTrue(holidays.contains(LocalDate.of(2026, 12, 28)))
        // New Year's Day 2027 (1 Jan, a Friday) falls just inside the same tax year.
        assertTrue(holidays.contains(LocalDate.of(2027, 1, 1)))
        // 2027's Good Friday (26 Mar) also falls inside this tax year.
        assertTrue(holidays.contains(LocalDate.of(2027, 3, 26)))
        // Scotland-only and NI-only dates should not appear.
        assertFalse(holidays.contains(LocalDate.of(2026, 11, 30))) // St Andrew's Day
        assertFalse(holidays.contains(LocalDate.of(2027, 3, 17)))  // St Patrick's Day
    }

    @Test
    fun scotland_hasStAndrewsAndSecondJanuary_notEasterMonday() {
        val holidays = BankHolidays.forTaxYear(2026, UkNation.SCOTLAND)
        assertTrue(holidays.contains(LocalDate.of(2026, 11, 30))) // St Andrew's Day
        // 2 January 2027 is a Saturday -> substituted to Monday 4 January.
        assertTrue(holidays.contains(LocalDate.of(2027, 1, 4)))
        assertFalse(holidays.contains(LocalDate.of(2026, 4, 6)))  // no Easter Monday in Scotland
    }

    @Test
    fun northernIreland_hasStPatricksAndBoyne() {
        val holidays = BankHolidays.forTaxYear(2026, UkNation.NORTHERN_IRELAND)
        assertTrue(holidays.contains(LocalDate.of(2027, 3, 17))) // St Patrick's Day (in the 2026/27 tax year)
        assertTrue(holidays.contains(LocalDate.of(2026, 7, 13))) // Battle of the Boyne (12th is a Sunday in 2026 -> moved to Mon 13th)
    }

    @Test
    fun allDatesFallWithinTheRequestedTaxYear() {
        val holidays = BankHolidays.forTaxYear(2026, UkNation.ENGLAND_WALES)
        val start = LocalDate.of(2026, 4, 6)
        val end = LocalDate.of(2027, 4, 6)
        holidays.forEach { assertTrue(it >= start && it < end) }
        assertEquals(holidays.size, holidays.distinct().size) // no duplicates
    }
}
