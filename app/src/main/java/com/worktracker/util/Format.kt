package com.worktracker.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK)
    private val shortDayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)
    private val isoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.UK)

    fun money(v: Double): String = "£%,.2f".format(v)

    /** A number for editing: no trailing ".0" (8.0 -> "8", 7.5 -> "7.5"). */
    fun plain(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

    /** "1 day" / "N days", dropping a trailing ".0". */
    fun days(n: Double): String = "${plain(n)} " + if (n == 1.0) "day" else "days"

    /** Decimal hours as e.g. "7.5h" (drops a trailing ".0"). */
    fun hours(h: Double): String {
        val s = if (h == h.toLong().toDouble()) h.toLong().toString() else "%.2f".format(h)
        return "${s}h"
    }

    fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(dayFmt)
    fun shortDay(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(shortDayFmt)
    fun month(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(monthFmt)
    fun iso(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(isoFmt)
}
