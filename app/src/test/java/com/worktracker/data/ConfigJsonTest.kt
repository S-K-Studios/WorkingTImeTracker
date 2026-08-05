package com.worktracker.data

import com.worktracker.pay.TaxYearConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class ConfigJsonTest {

    @Test
    fun toJson_fromJson_roundTripsEveryField() {
        // Every field set away from its default, so a field silently missing from (de)serialisation
        // — and therefore reset to its default on the next app launch or backup restore — shows up
        // as a failing assertion instead of passing unnoticed.
        val config = TaxYearConfig(
            taxYearStart = 2027,
            personalAllowance = 13_000.0,
            basicRateLimit = 38_000.0,
            additionalRateThreshold = 126_000.0,
            basicRate = 0.21,
            higherRate = 0.41,
            additionalRate = 0.46,
            allowanceTaperThreshold = 101_000.0,
            niPrimaryThreshold = 13_000.0,
            niUpperEarningsLimit = 51_000.0,
            niMainRate = 0.09,
            niAdditionalRate = 0.03,
            sspWeeklyRate = 130.0,
            sspPercentOfAwe = 0.81,
            studentLoanPlan1Threshold = 27_000.0,
            studentLoanPlan2Threshold = 29_000.0,
            studentLoanPlan4Threshold = 33_000.0,
            studentLoanPlan5Threshold = 26_000.0,
            studentLoanRate = 0.10,
            postgradLoanThreshold = 22_000.0,
            postgradLoanRate = 0.07,
            qualifyingEarningsLower = 6_500.0,
            qualifyingEarningsUpper = 51_000.0,
            nmwUnder18 = 8.0,
            nmw18To20 = 10.5,
            nmw21Plus = 12.5
        )

        val restored = ConfigJson.fromJson(ConfigJson.toJson(config))

        assertEquals(config, restored)
    }
}
