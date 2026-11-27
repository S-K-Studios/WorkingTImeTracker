package com.worktracker.domain

import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxYearConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (b) Optional UK take-home estimate: tax, employee NI and pension across payslip cadences. */
class TakeHomeEstimateTest {
    private val config = TaxYearConfig()
    private fun settings(f: PayFrequency, pension: Double = 5.0) = PaySettings(
        payslipFrequency = f, pensionPercent = pension, pensionScheme = PensionScheme.NET_PAY_ARRANGEMENT
    )

    @Test fun weeklyFigures() {
        val e = TakeHome.estimate(500.0, settings(PayFrequency.WEEKLY), config)!!
        assertEquals(500.0, e.gross, 0.001)
        assertEquals(25.00, e.pension, 0.01)           // 5% of gross
        assertEquals(20.66, e.nationalInsurance, 0.02) // (500 - 12,570/52) x 8%
        assertEquals(46.65, e.incomeTax, 0.02)         // (475 - 12,570/52) x 20%
        assertEquals(500.0 - 25.0 - 20.66 - 46.65, e.takeHome, 0.05)
    }

    @Test fun sameAnnualPayGivesSameAnnualDeductionsOnEveryCadence() {
        val annual = 26_000.0
        val cadences = listOf(PayFrequency.WEEKLY to 52, PayFrequency.FORTNIGHTLY to 26, PayFrequency.FOUR_WEEKLY to 13, PayFrequency.MONTHLY to 12)
        val reference = TakeHome.estimate(annual / 52, settings(PayFrequency.WEEKLY), config)!!
        for ((f, n) in cadences) {
            val e = TakeHome.estimate(annual / n, settings(f), config)!!
            assertEquals("$f tax", reference.incomeTax * 52, e.incomeTax * n, 2.0)
            assertEquals("$f NI", reference.nationalInsurance * 52, e.nationalInsurance * n, 2.0)
            assertEquals("$f pension", reference.pension * 52, e.pension * n, 2.0)
            assertEquals("$f take-home", reference.takeHome * 52, e.takeHome * n, 6.0)
        }
    }

    @Test fun belowThresholdsPaysNoTaxOrNi() {
        val e = TakeHome.estimate(100.0, settings(PayFrequency.WEEKLY, pension = 0.0), config)!!
        assertEquals(0.0, e.incomeTax, 0.001); assertEquals(0.0, e.nationalInsurance, 0.001)
        assertEquals(100.0, e.takeHome, 0.001)
    }

    @Test fun toggleOffReturnsNothingSoGrossStaysTheOnlyFigure() {
        assertNull(TakeHome.estimate(500.0, settings(PayFrequency.WEEKLY).copy(showTakeHome = false), config))
        assertNotNull(TakeHome.estimate(500.0, settings(PayFrequency.WEEKLY).copy(showTakeHome = true), config))
    }

    @Test fun employeeNiToggleAndRate() {
        val base = settings(PayFrequency.MONTHLY, pension = 0.0)
        val on = TakeHome.estimate(2_500.0, base, config)!!
        val off = TakeHome.estimate(2_500.0, base.copy(employeeNiEnabled = false), config)!!
        val ten = TakeHome.estimate(2_500.0, base.copy(employeeNiRate = 10.0), config)!!
        assertEquals(0.0, off.nationalInsurance, 0.001)
        assertTrue(on.nationalInsurance > 0.0)
        val monthlyPt = 12_570.0 / 12
        assertEquals((2_500.0 - monthlyPt) * 0.08, on.nationalInsurance, 0.02)
        assertEquals((2_500.0 - monthlyPt) * 0.10, ten.nationalInsurance, 0.02)
        assertEquals(on.takeHome + on.nationalInsurance, off.takeHome, 0.02)
    }

    @Test fun pensionPercentAndTaxCodeAreRespected() {
        val a = TakeHome.estimate(800.0, settings(PayFrequency.WEEKLY, pension = 3.0), config)!!
        val b = TakeHome.estimate(800.0, settings(PayFrequency.WEEKLY, pension = 6.0), config)!!
        assertEquals(24.0, a.pension, 0.01); assertEquals(48.0, b.pension, 0.01)
        val br = TakeHome.estimate(800.0, settings(PayFrequency.WEEKLY).copy(taxCode = "BR"), config)!!
        val normal = TakeHome.estimate(800.0, settings(PayFrequency.WEEKLY), config)!!
        assertTrue("BR taxes all pay at the basic rate", br.incomeTax > normal.incomeTax)
    }

    @Test fun zeroOrNegativeGrossIsSafe() {
        assertEquals(0.0, TakeHome.estimate(0.0, settings(PayFrequency.WEEKLY), config)!!.takeHome, 0.0)
        assertEquals(0.0, TakeHome.estimate(-50.0, settings(PayFrequency.WEEKLY), config)!!.takeHome, 0.0)
    }
}
