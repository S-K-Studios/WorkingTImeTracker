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

enum class PayFrequency(val periodsPerYear: Int, val label: String, val cycleDays: Int) {
    WEEKLY(52, "Weekly", 7),
    FORTNIGHTLY(26, "Bi-weekly (fortnightly)", 14),
    FOUR_WEEKLY(13, "Every 4 weeks", 28),
    MONTHLY(12, "Monthly", 0)
}

/** How a monthly payday is chosen. */
enum class PaydayRule { FIXED_DAY, LAST_WORKING_DAY }

/** How the payroll cut-off is chosen: a fixed weekday / day of month, or N days before payday. */
enum class CutOffRule { FIXED_DATE, DAYS_BEFORE_PAYDAY }

/** UK student loan repayment plan. Rates/thresholds live on [TaxYearConfig]. */
enum class StudentLoanPlan { NONE, PLAN_1, PLAN_2, PLAN_4, PLAN_5 }

/**
 * How Income Tax is calculated period to period.
 * - [PERIOD]: annualise this period's pay in isolation, tax it, divide back. Simple and steady.
 * - [CUMULATIVE]: the basis most real payslips use — tax due is based on total taxable pay so
 *   far this tax year, so it self-corrects (including refunds) when hours vary week to week.
 */
enum class TaxBasis { PERIOD, CUMULATIVE }

/** UK nation for bank holiday purposes — the three regions gov.uk publishes separate lists for. */
enum class UkNation(val label: String) {
    ENGLAND_WALES("England & Wales"),
    SCOTLAND("Scotland"),
    NORTHERN_IRELAND("Northern Ireland")
}

/** Age band for the National Minimum / Living Wage check. Rates live on [TaxYearConfig]. */
enum class AgeBand {
    UNDER_18, AGE_18_TO_20, AGE_21_PLUS;

    fun minimumWage(config: TaxYearConfig): Double = when (this) {
        UNDER_18 -> config.nmwUnder18
        AGE_18_TO_20 -> config.nmw18To20
        AGE_21_PLUS -> config.nmw21Plus
    }
}

/** What a pension contribution percentage is calculated on. */
enum class PensionBasis {
    /** % of full gross pay (simplest, and what most small payroll setups use). */
    GROSS,
    /** % of "qualifying earnings" — gross between the lower and upper qualifying-earnings
     *  band, per auto-enrolment rules (Pensions Act 2008). */
    QUALIFYING_EARNINGS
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
    val sspPercentOfAwe: Double = 0.80,

    // Student loan repayment thresholds (annual, gov.uk 2026/27 figures) — 9% above threshold
    // for undergraduate plans, 6% above threshold for the Postgraduate Loan.
    val studentLoanPlan1Threshold: Double = 26_065.0,
    val studentLoanPlan2Threshold: Double = 28_470.0,
    val studentLoanPlan4Threshold: Double = 32_745.0,
    val studentLoanPlan5Threshold: Double = 25_000.0,
    val studentLoanRate: Double = 0.09,
    val postgradLoanThreshold: Double = 21_000.0,
    val postgradLoanRate: Double = 0.06,

    // Auto-enrolment qualifying earnings band (annual) — used when a job's pension is
    // calculated on qualifying earnings rather than full gross pay.
    val qualifyingEarningsLower: Double = 6_240.0,
    val qualifyingEarningsUpper: Double = 50_270.0,

    // National Minimum / Living Wage, by age band (gov.uk figures).
    val nmwUnder18: Double = 7.55,
    val nmw18To20: Double = 10.00,
    val nmw21Plus: Double = 12.21 // National Living Wage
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
    val pensionPercent: Double = 5.0,        // % of gross pay (or qualifying earnings — see pensionBasis)
    val pensionBasis: PensionBasis = PensionBasis.GROSS,
    /** Multiplier for hours worked beyond the day's scheduled hours. 1.0 = no overtime uplift. */
    val overtimeMultiplier: Double = 1.0,
    /** Multiplier for scheduled (non-overtime) hours worked on a Saturday or Sunday. */
    val weekendMultiplier: Double = 1.0,
    /** Multiplier for bank holiday hours, on top of the normal rate. */
    val bankHolidayMultiplier: Double = 1.0,
    /**
     * When set, WORKED days that fall on this nation's actual bank holiday calendar
     * automatically get [bankHolidayMultiplier] instead of the weekend multiplier — for shift
     * workers who are scheduled to work bank holidays rather than getting them off. Null (the
     * default) leaves WORKED days unaffected; only explicit BANK_HOLIDAY-type days are affected.
     */
    val bankHolidayNation: UkNation? = null,
    /** Employment start date as an epoch-day. 0 = not set (no restriction). Days before it are
     *  not pre-filled from the schedule, so past years stay empty. */
    val workStartEpochDay: Long = 0L,
    // Annual leave entitlement. Statutory minimum is 5.6 weeks (28 days for a 5-day week).
    val leaveEntitlementDays: Double = 28.0,
    val leaveYearStartMonth: Int = 1,        // 1 = January
    val leaveYearStartDay: Int = 1,
    val studentLoanPlan: StudentLoanPlan = StudentLoanPlan.NONE,
    val hasPostgradLoan: Boolean = false,
    val ageBand: AgeBand = AgeBand.AGE_21_PLUS,
    val taxBasis: TaxBasis = TaxBasis.PERIOD,
    /** Payslip cadence for grouping. Separate from [payFrequency], which drives the tax maths. */
    val payslipFrequency: PayFrequency = PayFrequency.WEEKLY,
    /** Payday: weekday 1–7 (weekly) or day of month (monthly). 0 = default. */
    val paydayValue: Int = 0,
    /** Payroll cut-off: weekday 1–7 (weekly) or day of month (monthly). 0 = default. */
    val cutOffValue: Int = 0,
    val paydayRule: PaydayRule = PaydayRule.FIXED_DAY,
    val cutOffRule: CutOffRule = CutOffRule.FIXED_DATE,
    /** For [CutOffRule.DAYS_BEFORE_PAYDAY]: 0 = cut-off on payday, 7 = a week before, 14 = two weeks before… */
    val cutOffDaysBefore: Int = 0,
    /** A known payday (epoch-day) that fixes the cycle for fortnightly / 4-weekly pay. 0 = default. */
    val cycleAnchorEpochDay: Long = 0L,
    /** Monthly: a payday on a weekend is paid on the previous Friday. */
    val weekendAdjust: Boolean = true,
    /** Region whose bank holidays are badged and used for payday shifting. Default England & Wales. */
    val bankHolidayRegion: UkNation = UkNation.ENGLAND_WALES,
    /** Monthly paydays that land on a bank holiday are paid on the preceding working day. */
    val paydaySkipBankHolidays: Boolean = true,
    /** Show the optional estimated take-home figures (Gross + allowances is always shown). */
    val showTakeHome: Boolean = true,
    val employeeNiEnabled: Boolean = true,
    /** Employee NI main rate override in percent; 0 = use the tax-year rate (8% in 2026/27). */
    val employeeNiRate: Double = 0.0,
    /** Optional Sunday / night / custom allowances. All off by default. */
    val allowances: AllowanceConfig = AllowanceConfig()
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
