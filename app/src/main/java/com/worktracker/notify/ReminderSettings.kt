package com.worktracker.notify

/**
 * Local reminder preferences. All reminders fire from a single daily check at [reminderHour];
 * the worker decides which are due. Fully on-device, no network.
 */
data class ReminderSettings(
    val dailyConfirm: Boolean = false,
    val weeklyConfirm: Boolean = false,
    val leaveReminder: Boolean = false,
    /** Hour of day (0-23) the daily check runs. */
    val reminderHour: Int = 18,
    /** Weekday for the weekly reminder: 0 = Monday … 6 = Sunday. */
    val weeklyDayIndex: Int = 4
) {
    val anyEnabled: Boolean get() = dailyConfirm || weeklyConfirm || leaveReminder
}
