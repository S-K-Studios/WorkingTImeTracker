package com.worktracker.data

import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import org.json.JSONArray
import org.json.JSONObject

/** JSON (de)serialisation for tax-year configs, shared by settings storage and backups. */
object ConfigJson {

    fun toJson(c: TaxYearConfig): JSONObject = JSONObject().apply {
        put("taxYearStart", c.taxYearStart)
        put("personalAllowance", c.personalAllowance)
        put("basicRateLimit", c.basicRateLimit)
        put("additionalRateThreshold", c.additionalRateThreshold)
        put("basicRate", c.basicRate)
        put("higherRate", c.higherRate)
        put("additionalRate", c.additionalRate)
        put("allowanceTaperThreshold", c.allowanceTaperThreshold)
        put("niPrimaryThreshold", c.niPrimaryThreshold)
        put("niUpperEarningsLimit", c.niUpperEarningsLimit)
        put("niMainRate", c.niMainRate)
        put("niAdditionalRate", c.niAdditionalRate)
        put("sspWeeklyRate", c.sspWeeklyRate)
        put("sspPercentOfAwe", c.sspPercentOfAwe)
        put("studentLoanPlan1Threshold", c.studentLoanPlan1Threshold)
        put("studentLoanPlan2Threshold", c.studentLoanPlan2Threshold)
        put("studentLoanPlan4Threshold", c.studentLoanPlan4Threshold)
        put("studentLoanPlan5Threshold", c.studentLoanPlan5Threshold)
        put("studentLoanRate", c.studentLoanRate)
        put("postgradLoanThreshold", c.postgradLoanThreshold)
        put("postgradLoanRate", c.postgradLoanRate)
        put("qualifyingEarningsLower", c.qualifyingEarningsLower)
        put("qualifyingEarningsUpper", c.qualifyingEarningsUpper)
        put("nmwUnder18", c.nmwUnder18)
        put("nmw18To20", c.nmw18To20)
        put("nmw21Plus", c.nmw21Plus)
    }

    fun fromJson(o: JSONObject): TaxYearConfig {
        val d = TaxYearConfig()
        return TaxYearConfig(
            taxYearStart = o.optInt("taxYearStart", d.taxYearStart),
            personalAllowance = o.optDouble("personalAllowance", d.personalAllowance),
            basicRateLimit = o.optDouble("basicRateLimit", d.basicRateLimit),
            additionalRateThreshold = o.optDouble("additionalRateThreshold", d.additionalRateThreshold),
            basicRate = o.optDouble("basicRate", d.basicRate),
            higherRate = o.optDouble("higherRate", d.higherRate),
            additionalRate = o.optDouble("additionalRate", d.additionalRate),
            allowanceTaperThreshold = o.optDouble("allowanceTaperThreshold", d.allowanceTaperThreshold),
            niPrimaryThreshold = o.optDouble("niPrimaryThreshold", d.niPrimaryThreshold),
            niUpperEarningsLimit = o.optDouble("niUpperEarningsLimit", d.niUpperEarningsLimit),
            niMainRate = o.optDouble("niMainRate", d.niMainRate),
            niAdditionalRate = o.optDouble("niAdditionalRate", d.niAdditionalRate),
            sspWeeklyRate = o.optDouble("sspWeeklyRate", d.sspWeeklyRate),
            sspPercentOfAwe = o.optDouble("sspPercentOfAwe", d.sspPercentOfAwe),
            studentLoanPlan1Threshold = o.optDouble("studentLoanPlan1Threshold", d.studentLoanPlan1Threshold),
            studentLoanPlan2Threshold = o.optDouble("studentLoanPlan2Threshold", d.studentLoanPlan2Threshold),
            studentLoanPlan4Threshold = o.optDouble("studentLoanPlan4Threshold", d.studentLoanPlan4Threshold),
            studentLoanPlan5Threshold = o.optDouble("studentLoanPlan5Threshold", d.studentLoanPlan5Threshold),
            studentLoanRate = o.optDouble("studentLoanRate", d.studentLoanRate),
            postgradLoanThreshold = o.optDouble("postgradLoanThreshold", d.postgradLoanThreshold),
            postgradLoanRate = o.optDouble("postgradLoanRate", d.postgradLoanRate),
            qualifyingEarningsLower = o.optDouble("qualifyingEarningsLower", d.qualifyingEarningsLower),
            qualifyingEarningsUpper = o.optDouble("qualifyingEarningsUpper", d.qualifyingEarningsUpper),
            nmwUnder18 = o.optDouble("nmwUnder18", d.nmwUnder18),
            nmw18To20 = o.optDouble("nmw18To20", d.nmw18To20),
            nmw21Plus = o.optDouble("nmw21Plus", d.nmw21Plus)
        )
    }

    fun setToJsonArray(set: TaxConfigSet): JSONArray = JSONArray().apply { set.configs.forEach { put(toJson(it)) } }

    fun setToString(set: TaxConfigSet): String = setToJsonArray(set).toString()

    fun setFromJsonArray(arr: JSONArray): TaxConfigSet {
        val list = (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        return if (list.isEmpty()) TaxConfigSet.DEFAULT else TaxConfigSet(list.sortedBy { it.taxYearStart })
    }

    fun setFromString(s: String?): TaxConfigSet =
        if (s.isNullOrBlank()) TaxConfigSet.DEFAULT else runCatching { setFromJsonArray(JSONArray(s)) }.getOrDefault(TaxConfigSet.DEFAULT)
}
