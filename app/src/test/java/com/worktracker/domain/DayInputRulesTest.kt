package com.worktracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayInputRulesTest {
    @Test fun hours_parsesAndClamps() {
        assertEquals(7.5, DayInputRules.parseHours("7.5")!!, 0.0)
        assertEquals(24.0, DayInputRules.parseHours("99")!!, 0.0)
        assertEquals(0.0, DayInputRules.parseHours("0")!!, 0.0)
    }

    @Test fun hours_malformedIsNullNotSilentZero() {
        assertNull(DayInputRules.parseHours("7.5.5"))
        assertNull(DayInputRules.parseHours(""))
        assertNull(DayInputRules.parseHours("."))
    }

    @Test fun exceedsMax_flagsOver24() {
        assertTrue(DayInputRules.exceedsMaxHours("30"))
        assertTrue(!DayInputRules.exceedsMaxHours("24"))
    }

    @Test fun break_neverExceedsShift() {
        assertEquals(30, DayInputRules.parseBreakMinutes("30", 8.0))
        assertEquals(60, DayInputRules.parseBreakMinutes("500", 1.0))
        assertEquals(0, DayInputRules.parseBreakMinutes("", 8.0))
        assertEquals(0, DayInputRules.parseBreakMinutes("45", 0.0))
    }

    @Test fun rate_onlyPositiveAndSane() {
        assertEquals(15.5, DayInputRules.parseRate("15.5")!!, 0.0)
        assertNull(DayInputRules.parseRate("0"))
        assertNull(DayInputRules.parseRate(""))
        assertNull(DayInputRules.parseRate("5000"))
    }
}
