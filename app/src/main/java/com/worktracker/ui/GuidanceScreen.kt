package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Format

/**
 * A plain-English reference for everything the app calculates — tax, NI, pension, student loan,
 * minimum wage, sick pay, leave — with the actual figures currently in use, live from Settings.
 * Doubles as a quick "what does this mean" lookup and a payroll-basics primer.
 */
@Composable
fun GuidanceScreen(vm: AppViewModel) {
    val configSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    val config = configSet.forToday()

    IosScreen(title = "Guide") {
        Text(
            "How your pay is estimated, in plain English — with the actual rates this app is " +
                "currently using for ${config.taxYearLabel}. Everything here is editable in " +
                "Settings → Tax year rates and Pay.",
            style = MaterialTheme.typography.bodyLarge,
            color = LocalIos.current.secondaryLabel,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Spacer(Modifier.height(10.dp))

        GuideTopic(
            title = "Income Tax",
            intro = "Everyone gets a tax-free Personal Allowance each year. Above that, income is " +
                "taxed in bands — the rate only applies to the slice of income within that band, " +
                "not your whole pay."
        ) {
            InsetGroup(rows = listOf(
                { ValueRow("Personal Allowance", "${Format.money(config.personalAllowance)}/yr") },
                { ValueRow("Basic rate (20%) up to", Format.money(config.personalAllowance + config.basicRateLimit)) },
                { ValueRow("Higher rate (40%) up to", Format.money(config.additionalRateThreshold)) },
                { ValueRow("Additional rate (45%) above that", Format.money(config.additionalRateThreshold)) }
            ))
            GuideParagraph(
                "Your tax code (e.g. \"1257L\") tells your employer how much tax-free allowance " +
                    "you get — 1257 means £12,570/yr, the standard allowance. \"BR\" taxes everything " +
                    "at basic rate (common for a second job), and \"K\" codes add to your taxable pay " +
                    "instead of reducing it."
            )
            GuideParagraph(
                "Period vs Cumulative (Settings → Pay): Period taxes each week on its own — simple " +
                    "and steady. Cumulative bases tax on your total pay so far this tax year, which is " +
                    "how most real payslips work — it self-corrects, including refunds after a quiet " +
                    "week following a busy one. Period is the default; switch to Cumulative if you want " +
                    "the app to match a real payslip more closely when your hours vary a lot."
            )
        }

        GuideTopic(
            title = "National Insurance",
            intro = "A separate deduction from Income Tax, funding state pension and benefits. " +
                "Always calculated per pay period — never cumulative, even if your Income Tax is."
        ) {
            InsetGroup(rows = listOf(
                { ValueRow("Starts above", "${Format.money(config.niPrimaryThreshold)}/yr") },
                { ValueRow("Main rate (up to upper limit)", "${(config.niMainRate * 100).let { Format.plain(it) }}%") },
                { ValueRow("Upper earnings limit", "${Format.money(config.niUpperEarningsLimit)}/yr") },
                { ValueRow("Rate above that", "${(config.niAdditionalRate * 100).let { Format.plain(it) }}%") }
            ))
        }

        GuideTopic(
            title = "Pension",
            intro = "Three ways a workplace pension contribution can interact with tax and NI — " +
                "pick the one your employer actually uses (check your payslip if unsure)."
        ) {
            InsetGroup(rows = listOf(
                { ValueRow("Net pay arrangement", "Before tax, not before NI", bold = false) },
                { ValueRow("Relief at source", "After tax; provider reclaims basic-rate relief") },
                { ValueRow("Salary sacrifice", "Before both tax and NI") }
            ))
            GuideParagraph(
                "Contribution basis (Settings → Pay): \"% of gross pay\" applies your percentage to " +
                    "everything you earn. \"% of qualifying earnings\" — the standard auto-enrolment " +
                    "basis — only applies it to pay between the lower and upper qualifying-earnings " +
                    "band below, which usually means a smaller contribution."
            )
            InsetGroup(rows = listOf(
                { ValueRow("Qualifying earnings band", "${Format.money(config.qualifyingEarningsLower)} – ${Format.money(config.qualifyingEarningsUpper)}/yr") }
            ))
        }

        GuideTopic(
            title = "Student loan repayments",
            intro = "Repaid automatically through payroll once your income passes your plan's " +
                "threshold — 9% of everything above it (6% for the Postgraduate Loan). You can be " +
                "on one undergraduate plan plus the Postgraduate Loan at the same time."
        ) {
            InsetGroup(
                header = "Which plan?",
                rows = listOf(
                    { ValueRow("Plan 1", "Pre-2012 English/Welsh students; most Scottish/NI students") },
                    { ValueRow("Plan 2", "English/Welsh students, 2012–2023 start") },
                    { ValueRow("Plan 4", "Scottish students (SAAS-funded)") },
                    { ValueRow("Plan 5", "English students starting Aug 2023 onward") },
                    { ValueRow("Postgraduate Loan", "Master's or Doctoral loan, any nation") }
                )
            )
            InsetGroup(
                header = "Repayment thresholds (${config.taxYearLabel})",
                rows = listOf(
                    { ValueRow("Plan 1", "${Format.money(config.studentLoanPlan1Threshold)}/yr") },
                    { ValueRow("Plan 2", "${Format.money(config.studentLoanPlan2Threshold)}/yr") },
                    { ValueRow("Plan 4", "${Format.money(config.studentLoanPlan4Threshold)}/yr") },
                    { ValueRow("Plan 5", "${Format.money(config.studentLoanPlan5Threshold)}/yr") },
                    { ValueRow("Postgraduate Loan", "${Format.money(config.postgradLoanThreshold)}/yr") }
                )
            )
            GuideParagraph("Not sure which plan you're on? Check the Student Loans Company (gov.uk) or your P60/payslip — the app can't determine this for you.")
        }

        GuideTopic(
            title = "National Minimum / Living Wage",
            intro = "The legal minimum hourly rate, by age. The app warns you in Settings → Pay if " +
                "your hourly rate is below the minimum for the age band you've selected."
        ) {
            InsetGroup(rows = listOf(
                { ValueRow("Under 18", "${Format.money(config.nmwUnder18)}/h") },
                { ValueRow("18–20", "${Format.money(config.nmw18To20)}/h") },
                { ValueRow("21 and over (National Living Wage)", "${Format.money(config.nmw21Plus)}/h") }
            ))
        }

        GuideTopic(
            title = "Statutory Sick Pay",
            intro = "The minimum your employer must pay when you're off sick and record a Sick day — " +
                "the lower of the flat weekly rate or 80% of your average weekly earnings, spread " +
                "across your normal working days that week."
        ) {
            InsetGroup(rows = listOf(
                { ValueRow("Weekly rate (cap)", Format.money(config.sspWeeklyRate)) },
                { ValueRow("Or, if lower", "${(config.sspPercentOfAwe * 100).let { Format.plain(it) }}% of average weekly earnings") }
            ))
        }

        GuideTopic(
            title = "Annual leave",
            intro = "Statutory minimum holiday entitlement in the UK is 5.6 weeks a year — 28 days " +
                "for someone working a standard 5-day week. Set your own entitlement, and when your " +
                "leave year starts, per job in Settings."
        ) { }

        GuideTopic(
            title = "Bank holidays & premium pay",
            intro = "Two different situations, handled two different ways:"
        ) {
            InsetGroup(rows = listOf(
                { ValueRow("Office-style: day off, still paid", "Mark the day \"Bank holiday\" type") },
                { ValueRow("Retail/shift-style: required to work it", "Settings → Pay → \"If you're required to work bank holidays\"") }
            ))
            GuideParagraph(
                "If you get bank holidays off but are still paid, mark that day's entry as type " +
                    "\"Bank holiday\" — it's paid at your Bank holiday × rate without needing to be " +
                    "logged as worked. \"Fill bank holidays…\" in Settings → Jobs does this for a " +
                    "whole tax year in one go, computed from the real calendar (England & Wales / " +
                    "Scotland / Northern Ireland each have a slightly different list)."
            )
            GuideParagraph(
                "If you're instead scheduled to actually work on bank holidays, set your region under " +
                    "\"If you're required to work bank holidays\" in Settings → Pay. Any day logged as " +
                    "normal \"Worked\" that falls on that region's bank holiday then automatically gets " +
                    "the Bank holiday × rate instead of the usual weekend rate — no need to mark " +
                    "individual days."
            )
        }

        GuideTopic(
            title = "Your data & privacy",
            intro = "Fully offline. No account, no ads, no analytics, no tracking of any kind — " +
                "everything lives only on this device. Back up to a JSON file you control any time " +
                "in Settings, optionally encrypted with a password of your choice."
        ) { }

        Spacer(Modifier.height(10.dp))
        SectionFooter(
            "All figures here are estimates, not a payslip — real PAYE depends on things this app " +
                "can't see, like your employer's exact tax code handling and any other income you have."
        )
    }
}

@Composable
private fun GuideTopic(title: String, intro: String, content: @Composable () -> Unit) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    SectionBox {
        CollapsibleHeader(title, expanded) { expanded = !expanded }
        if (expanded) {
            GuideParagraph(intro)
            Spacer(Modifier.height(6.dp))
            content()
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun GuideParagraph(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalIos.current.label,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
    )
}
