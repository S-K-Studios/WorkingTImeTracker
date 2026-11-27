package com.worktracker.domain

import com.worktracker.pay.UkNation
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * UK bank holidays, computed offline from the same rules gov.uk publishes rather than a lookup
 * table, so there is nothing to go stale: fixed dates with weekend substitution, "Nth weekday of
 * month" dates, and Easter-derived dates (anonymous Gregorian algorithm). The bundled, tested
 * range is [SUPPORTED_YEARS] (2026–2035); years outside it still use the same rules but are not
 * covered by the unit tests. One-off royal holidays are not predictable and are not included.
 */
object BankHolidays {

    /** Calendar years the bundled calendar is verified for. */
    val SUPPORTED_YEARS: IntRange = 2026..2035

    private val cache = ConcurrentHashMap<Pair<Int, UkNation>, Map<LocalDate, String>>()

    /** All bank holidays falling within the UK tax year starting 6 April [taxYearStart]. */
    fun forTaxYear(taxYearStart: Int, nation: UkNation): List<LocalDate> {
        val start = LocalDate.of(taxYearStart, 4, 6)
        val end = LocalDate.of(taxYearStart + 1, 4, 6) // exclusive
        return (forCalendarYear(taxYearStart, nation) + forCalendarYear(taxYearStart + 1, nation))
            .filter { it >= start && it < end }.sorted()
    }

    /** Bank holidays in a calendar year, sorted. */
    fun forCalendarYear(year: Int, nation: UkNation): List<LocalDate> = named(year, nation).keys.sorted()

    /** Holiday name for [date] in [nation] (e.g. "Good Friday"), or null when it is not one. */
    fun nameOf(date: LocalDate, nation: UkNation): String? = named(date.year, nation)[date]

    fun nameOf(epochDay: Long, nation: UkNation): String? = nameOf(LocalDate.ofEpochDay(epochDay), nation)

    fun isBankHoliday(date: LocalDate, nation: UkNation): Boolean = nameOf(date, nation) != null

    fun isBankHoliday(epochDay: Long, nation: UkNation): Boolean = nameOf(epochDay, nation) != null

    private fun isWeekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

    /** A working day is a weekday and, when [skipBankHolidays], not a bank holiday. */
    fun isWorkingDay(date: LocalDate, nation: UkNation, skipBankHolidays: Boolean): Boolean =
        !isWeekend(date) && !(skipBankHolidays && isBankHoliday(date, nation))

    /** [date] itself if it is a working day, otherwise the closest earlier working day. */
    fun onOrBeforeWorkingDay(date: LocalDate, nation: UkNation, skipBankHolidays: Boolean): LocalDate {
        var d = date
        repeat(14) { if (isWorkingDay(d, nation, skipBankHolidays)) return d else d = d.minusDays(1) }
        return d
    }

    private fun named(year: Int, nation: UkNation): Map<LocalDate, String> =
        cache.getOrPut(year to nation) { build(year, nation) }

    private fun build(year: Int, nation: UkNation): Map<LocalDate, String> {
        val easterSunday = easterSunday(year)
        val out = linkedMapOf<LocalDate, String>()
        fun add(date: LocalDate, name: String) { out[date] = name }

        // New Year (and Scotland's 2 January) substitute forward without colliding.
        val newYear = if (nation == UkNation.SCOTLAND)
            substitute(listOf(LocalDate.of(year, 1, 1) to "New Year's Day", LocalDate.of(year, 1, 2) to "2 January"))
        else substitute(listOf(LocalDate.of(year, 1, 1) to "New Year's Day"))
        newYear.forEach { (d, n) -> add(d, n) }

        add(easterSunday.minusDays(2), "Good Friday")
        add(nthWeekdayOfMonth(year, 5, DayOfWeek.MONDAY, 1), "Early May bank holiday")
        add(lastWeekdayOfMonth(year, 5, DayOfWeek.MONDAY), "Spring bank holiday")
        substitute(listOf(LocalDate.of(year, 12, 25) to "Christmas Day", LocalDate.of(year, 12, 26) to "Boxing Day"))
            .forEach { (d, n) -> add(d, n) }

        when (nation) {
            UkNation.ENGLAND_WALES -> {
                add(easterSunday.plusDays(1), "Easter Monday")
                add(lastWeekdayOfMonth(year, 8, DayOfWeek.MONDAY), "Summer bank holiday")
            }
            UkNation.SCOTLAND -> {
                add(nthWeekdayOfMonth(year, 8, DayOfWeek.MONDAY, 1), "Summer bank holiday")
                substitute(listOf(LocalDate.of(year, 11, 30) to "St Andrew's Day")).forEach { (d, n) -> add(d, n) }
            }
            UkNation.NORTHERN_IRELAND -> {
                substitute(listOf(LocalDate.of(year, 3, 17) to "St Patrick's Day")).forEach { (d, n) -> add(d, n) }
                add(easterSunday.plusDays(1), "Easter Monday")
                substitute(listOf(LocalDate.of(year, 7, 12) to "Battle of the Boyne")).forEach { (d, n) -> add(d, n) }
                add(lastWeekdayOfMonth(year, 8, DayOfWeek.MONDAY), "Summer bank holiday")
            }
        }
        return out
    }

    /**
     * Weekend substitution: a holiday on a Saturday or Sunday moves to the next weekday that is
     * not already taken by another holiday in the group (so Christmas + Boxing Day on a weekend
     * become the next two weekdays, and Scotland's 1 + 2 January never collide).
     */
    internal fun substitute(group: List<Pair<LocalDate, String>>): List<Pair<LocalDate, String>> {
        val taken = mutableSetOf<LocalDate>()
        // Dates that are already weekdays keep their day first, so a weekend date never steals it.
        group.filter { !isWeekend(it.first) }.forEach { taken += it.first }
        return group.map { (date, name) ->
            if (!isWeekend(date)) date to name
            else {
                var d = date
                while (isWeekend(d) || d in taken) d = d.plusDays(1)
                taken += d
                d to name
            }
        }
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
