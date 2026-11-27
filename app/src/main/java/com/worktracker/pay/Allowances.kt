package com.worktracker.pay

/** How an allowance rate is applied. */
enum class AllowanceMode(val label: String, val unit: String) {
    PER_HOUR("£ per hour", "£/hr"),
    PER_SHIFT("£ per shift", "£/shift"),
    PERCENT("% uplift", "%")
}

/** One built-in allowance (Sunday premium / night shift). Off by default; a zero rate pays nothing. */
data class AllowanceRule(
    val enabled: Boolean = false,
    val mode: AllowanceMode = AllowanceMode.PER_HOUR,
    val rate: Double = 0.0
) {
    /** Amount earned for one shift of [paidHours] at base [baseRate]. Never negative, never NaN. */
    fun amount(paidHours: Double, baseRate: Double): Double {
        if (!enabled || rate.isNaN() || rate <= 0.0 || paidHours <= 0.0) return 0.0
        return when (mode) {
            AllowanceMode.PER_HOUR -> paidHours * rate
            AllowanceMode.PER_SHIFT -> rate
            AllowanceMode.PERCENT -> paidHours * baseRate * rate / 100.0
        }
    }
}

/** A user-named allowance (e.g. Bank Holiday, On-Call) that can be ticked on individual shifts. */
data class CustomAllowance(val name: String, val mode: AllowanceMode = AllowanceMode.PER_SHIFT, val rate: Double = 0.0) {
    fun amount(paidHours: Double, baseRate: Double) =
        AllowanceRule(true, mode, rate).amount(paidHours, baseRate)
}

data class AllowanceConfig(
    val sunday: AllowanceRule = AllowanceRule(),
    val night: AllowanceRule = AllowanceRule(),
    /** Night window, 24h clock; informational (shown beside the per-shift "Night shift" flag). */
    val nightStartHour: Int = 22,
    val nightEndHour: Int = 6,
    val custom: List<CustomAllowance> = emptyList()
) {
    val anyEnabled: Boolean get() = sunday.enabled || night.enabled || custom.isNotEmpty()

    companion object {
        private const val REC = '\u001e'
        private const val FLD = '\u001f'

        fun encodeCustom(list: List<CustomAllowance>): String =
            list.filter { it.name.isNotBlank() }.joinToString(REC.toString()) {
                "${it.name.replace(REC, ' ').replace(FLD, ' ').trim()}$FLD${it.mode.name}$FLD${it.rate}"
            }

        fun decodeCustom(s: String): List<CustomAllowance> = try {
            s.split(REC).filter { it.isNotBlank() }.mapNotNull { rec ->
                val p = rec.split(FLD)
                if (p.size < 3 || p[0].isBlank()) null else CustomAllowance(
                    p[0],
                    runCatching { AllowanceMode.valueOf(p[1]) }.getOrDefault(AllowanceMode.PER_SHIFT),
                    p[2].toDoubleOrNull()?.takeIf { it >= 0.0 } ?: 0.0
                )
            }
        } catch (_: Throwable) { emptyList() }

        /** Names of custom allowances ticked on a shift, stored as one string. */
        fun encodeNames(names: List<String>): String = names.joinToString(FLD.toString())
        fun decodeNames(s: String): List<String> = s.split(FLD).filter { it.isNotBlank() }
    }
}
