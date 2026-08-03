package com.worktracker.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** UK nation for bank holiday purposes — the three regions gov.uk publishes separate lists for. */
enum class UkNation(val label: String) {
    ENGLAND_WALES("England & Wales"),
    SCOTLAND("Scotland"),
    NORTHERN_IRELAND("Northern Ireland")
}

/**
 * UK bank holidays, computed from well-known rules rather than a lookup table so this never
 * goes stale: fixed calendar dates (with the standard "moved to Monday" substitution when they
 * fall on a weekend), "Nth weekday of month" dates, and Easter-derived dates (via the anonymous
 * Gregorian algorithm for the Easter Sunday date). These are the same rules gov.uk uses.
 */
object BankHolidays {

    /** All bank holidays falling within the UK tax year starting 6 April [taxYearStart]. */
    fun forTaxYear(taxYearStart: Int, nation: UkNation): List<LocalDate> {
        val thisCalendarYear = forCalendarYear(taxYearStart, nation)
        val nextCalendarYear = forCalendarYear(taxYearStart + 1, nation)
        val start = LocalDate.of(taxYearStart, 4, 6)
        val end = LocalDate.of(taxYearStart + 1, 4, 6) // exclusive
        return (thisCalendarYear + nextCalendarYear).filter { it >= start && it < end }.sorted()
    }

    private fun forCalendarYear(year: Int, nation: UkNation): List<LocalDate> {
        val easterSunday = easterSunday(year)
        val goodFriday = easterSunday.minusDays(2)
        val easterMonday = easterSunday.plusDays(1)

        val dates = mutableListOf<LocalDate>()
        dates += movedToMonday(LocalDate.of(year, 1, 1)) // New Year's Day
        dates += goodFriday
        dates += nthWeekdayOfMonth(year, 5, DayOfWeek.MONDAY, 1) // Early May bank holiday
        dates += lastWeekdayOfMonth(year, 5, DayOfWeek.MONDAY) // Spring bank holiday
        dates += movedToMonday(LocalDate.of(year, 12, 25)) // Christmas Day
        dates += boxingDay(year)

        when (nation) {
            UkNation.ENGLAND_WALES -> {
                dates += easterMonday
                dates += lastWeekdayOfMonth(year, 8, DayOfWeek.MONDAY) // Summer bank holiday
            }
            UkNation.SCOTLAND -> {
                dates += movedToMonday(LocalDate.of(year, 1, 2)) // 2 January
                dates += nthWeekdayOfMonth(year, 8, DayOfWeek.MONDAY, 1) // Summer bank holiday (early)
                dates += movedToMonday(LocalDate.of(year, 11, 30)) // St Andrew's Day
            }
            UkNation.NORTHERN_IRELAND -> {
                dates += movedToMonday(LocalDate.of(year, 3, 17)) // St Patrick's Day
                dates += easterMonday
                dates += movedToMonday(LocalDate.of(year, 7, 12)) // Battle of the Boyne
                dates += lastWeekdayOfMonth(year, 8, DayOfWeek.MONDAY) // Summer bank holiday
            }
        }
        return dates
    }

    /** Christmas Day's weekend substitution can push Boxing Day to the 27th or 28th too. */
    private fun boxingDay(year: Int): LocalDate =
        when (LocalDate.of(year, 12, 25).dayOfWeek) {
            DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> LocalDate.of(year, 12, 28)
            else -> LocalDate.of(year, 12, 26)
        }

    /** Fixed-date holidays move to the following Monday if they fall on a Saturday or Sunday. */
    private fun movedToMonday(date: LocalDate): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.plusDays(2)
        DayOfWeek.SUNDAY -> date.plusDays(1)
        else -> date
    }

    private fun nthWeekdayOfMonth(year: Int, month: Int, weekday: DayOfWeek, n: Int): LocalDate {
        var d = LocalDate.of(year, month, 1)
        while (d.dayOfWeek != weekday) d = d.plusDays(1)
        return d.plusWeeks((n - 1).toLong())
    }

    private fun lastWeekdayOfMonth(year: Int, month: Int, weekday: DayOfWeek): LocalDate {
        val lastDayOfMonth = LocalDate.of(year, month, 1).lengthOfMonth()
        var d = LocalDate.of(year, month, lastDayOfMonth)
        while (d.dayOfWeek != weekday) d = d.minusDays(1)
        return d
    }

    /** Easter Sunday via the anonymous Gregorian algorithm (Meeus/Jones/Butcher). */
    private fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }
}
