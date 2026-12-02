package com.worktracker.domain

/** Which pay figure (if any) the home-screen widget may show; pure so the privacy rule is testable. */
object WidgetPrivacy {
    data class Figure(val label: String, val amount: Double)

    /**
     * App lock on -> no money at all on the home screen (the widget bypasses the lock screen).
     * Take-home estimate switched off -> show gross pay (incl. allowances) instead of an estimate.
     */
    fun figure(appLockEnabled: Boolean, showTakeHome: Boolean, gross: Double, takeHome: Double): Figure? = when {
        appLockEnabled -> null
        showTakeHome -> Figure("Take-home (est.)", takeHome)
        else -> Figure("Gross pay", gross)
    }
}
