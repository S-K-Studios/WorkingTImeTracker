package com.worktracker.pay

/** How a workplace pension contribution interacts with tax and NI. */
enum class PensionScheme {
    /** Contribution taken from gross before Income Tax, but NOT before NI. HMRC "net pay arrangement". */
    NET_PAY_ARRANGEMENT,

    /** Contribution taken after tax; provider reclaims basic-rate relief. Does not change taxable or NIable pay here. */
    RELIEF_AT_SOURCE,

    /** Contribution reduces gross before BOTH tax and NI. */
    SALARY_SACRIFICE,

    NONE
}

enum class PayFrequency(val periodsPerYear: Int) {
    WEEKLY(52),
    MONTHLY(12)
}

/**
 * Tax-year rate tables. Defaults are HMRC figures for 2026/27 (England & Northern Ireland),
 * verified from gov.uk. All values are editable in Settings so the app never goes stale:
 * when HMRC changes figures each April, update these numbers only.
 *
 * All amounts are ANNUAL pounds; the calculator pro-rates them to the pay period.
 */
data class TaxYearConfig(
    /** The tax year's starting calendar year, e.g. 2026 for 2026/27. */
    val taxYearStart: Int = 2026,

    // Income Tax (England & NI)
    val personalAllowance: Double = 12_570.0,
    /** Taxable income (after allowance) taxed at the basic rate. */
    val basicRateLimit: Double = 37_700.0,
    /** Income level at which the additional rate begins. */
    val additionalRateThreshold: Double = 125_140.0,
    val basicRate: Double = 0.20,
    val higherRate: Double = 0.40,
    val additionalRate: Double = 0.45,
    /** Personal allowance tapers away £1 for every £2 of income above this. */
    val allowanceTaperThreshold: Double = 100_000.0,

    // Employee National Insurance (Class 1, category A)
    val niPrimaryThreshold: Double = 12_570.0,   // £242/week
    val niUpperEarningsLimit: Double = 50_270.0,  // £967/week
    val niMainRate: Double = 0.08,
    val niAdditionalRate: Double = 0.02,

    // Statutory Sick Pay (2026/27): lower of the flat weekly rate or 80% of average
    // weekly earnings. No waiting days and no Lower Earnings Limit from 6 Apr 2026.
    val sspWeeklyRate: Double = 123.25,
    val sspPercentOfAwe: Double = 0.80
) {
    /** e.g. "2026/27". */
    val taxYearLabel: String get() = "$taxYearStart/${((taxYearStart + 1) % 100).toString().padStart(2, '0')}"

    /** Taxable income at which the higher rate begins (allowance + basic band). */
    val higherRateThreshold: Double get() = personalAllowance + basicRateLimit // £50,270
}

/**
 * The set of tax-year configs the app knows about. Income Tax and NI thresholds are frozen by
 * HMRC through 2030/31, so those years share the same figures; SSP is carried forward for future
 * years (provisional) until HMRC publishes it. The right year is chosen by date.
 */
data class TaxConfigSet(val configs: List<TaxYearConfig>) {
    fun forEpochDay(epochDay: Long): TaxYearConfig {
        val y = ukTaxYearStart(epochDay)
        return configs.firstOrNull { it.taxYearStart == y }
            ?: configs.maxByOrNull { it.taxYearStart }
            ?: TaxYearConfig()
    }

    fun forToday(): TaxYearConfig = forEpochDay(java.time.LocalDate.now().toEpochDay())

    /** Replace the config for its tax year (adds it if that year is missing), keeping order. */
    fun withUpdated(config: TaxYearConfig): TaxConfigSet {
        val others = configs.filterNot { it.taxYearStart == config.taxYearStart }
        return TaxConfigSet((others + config).sortedBy { it.taxYearStart })
    }

    companion object {
        /** Bundled years: 2026/27 … 2030/31, all on the frozen figures (SSP carried forward). */
        val DEFAULT = TaxConfigSet((2026..2030).map { TaxYearConfig(taxYearStart = it) })

        /** UK tax year start year for a date (tax year runs 6 April – 5 April). */
        fun ukTaxYearStart(epochDay: Long): Int {
            val d = java.time.LocalDate.ofEpochDay(epochDay)
            return if (d.monthValue > 4 || (d.monthValue == 4 && d.dayOfMonth >= 6)) d.year else d.year - 1
        }
    }
}

/** User's personal pay settings. */
data class PaySettings(
    val hourlyRate: Double = 12.21,          // default; editable
    val payFrequency: PayFrequency = PayFrequency.WEEKLY,
    val taxCode: String = "1257L",
    val pensionScheme: PensionScheme = PensionScheme.NET_PAY_ARRANGEMENT,
    val pensionPercent: Double = 5.0,        // % of gross pay
    /** Multiplier for hours worked beyond the day's scheduled hours. 1.0 = no overtime uplift. */
    val overtimeMultiplier: Double = 1.0,
    /** Employment start date as an epoch-day. 0 = not set (no restriction). Days before it are
     *  not pre-filled from the schedule, so past years stay empty. */
    val workStartEpochDay: Long = 0L,
    // Annual leave entitlement. Statutory minimum is 5.6 weeks (28 days for a 5-day week).
    val leaveEntitlementDays: Double = 28.0,
    val leaveYearStartMonth: Int = 1,        // 1 = January
    val leaveYearStartDay: Int = 1
)

/**
 * Expected contracted hours for each weekday, repeating every week.
 * 0.0 marks a non-working day. Index 0 = Monday … 6 = Sunday, matching
 * java.time.DayOfWeek.value - 1. Default: Mon–Fri 7.5h, weekend off.
 */
data class WeeklySchedule(
    val hours: List<Double> = listOf(7.5, 7.5, 7.5, 7.5, 7.5, 0.0, 0.0)
) {
    /** Expected hours for a day, where mondayIndex 0 = Monday … 6 = Sunday. */
    fun expectedFor(mondayIndex: Int): Double = hours.getOrElse(mondayIndex) { 0.0 }

    val weeklyTotal: Double get() = hours.sum()
    val workingDaysPerWeek: Int get() = hours.count { it > 0.0 }

    companion object {
        val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }
}
