package com.example.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class LoanQuote(
    val principalMinor: Long,
    val tenureMonths: Int,
    val annualRateBps: Int,
    val processingFeeBps: Int,
    val processingFeeMinor: Long,
    val netDisbursedMinor: Long,
    val emiMinor: Long,
    val totalInterestMinor: Long,
    val totalRepaymentMinor: Long,
    val totalPayableIncludingFeesMinor: Long,
    val effectiveAprBps: Int,
    val schedule: List<LoanInstallment>
)

/**
 * Exact fixed-point financial calculation engine.
 * All currency amounts are represented in integer minor units (paise/cents) and computed
 * with BigDecimal (DECIMAL128, HALF_EVEN) — never IEEE-754 floating-point math.
 */
object FinancialMathEngine {

    private val MC = MathContext.DECIMAL128
    private val BPS_DIVISOR = BigDecimal("10000")
    private val MONTHS_PER_YEAR = BigDecimal("12")
    private val ONE = BigDecimal.ONE
    private val ZERO = BigDecimal.ZERO

    fun calculateLoanQuote(
        principalMinor: Long,
        tenureMonths: Int,
        annualRateBps: Int,
        processingFeeBps: Int = 0
    ): LoanQuote {
        require(principalMinor > 0L) { "Principal must be positive minor units" }
        require(tenureMonths in 1..120) { "Tenure must be between 1 and 120 months" }
        require(annualRateBps in 0..6000) { "Annual rate must be between 0 and 6000 bps" }
        require(processingFeeBps in 0..1000) { "Processing fee must be between 0 and 1000 bps" }

        val principalDec = BigDecimal.valueOf(principalMinor)
        val feeMinor = principalDec
            .multiply(BigDecimal.valueOf(processingFeeBps.toLong()), MC)
            .divide(BPS_DIVISOR, 0, RoundingMode.HALF_EVEN)
            .longValueExact()

        val monthlyRate = BigDecimal.valueOf(annualRateBps.toLong())
            .divide(BPS_DIVISOR, MC)
            .divide(MONTHS_PER_YEAR, MC)

        val standardEmiMinor = if (annualRateBps == 0) {
            principalDec.divide(BigDecimal.valueOf(tenureMonths.toLong()), 0, RoundingMode.HALF_EVEN)
                .longValueExact()
        } else {
            val onePlusR = ONE.add(monthlyRate, MC)
            val powN = onePlusR.pow(tenureMonths, MC)
            val numerator = principalDec.multiply(monthlyRate, MC).multiply(powN, MC)
            val denominator = powN.subtract(ONE, MC)
            numerator.divide(denominator, 0, RoundingMode.HALF_EVEN).longValueExact()
        }.coerceAtLeast(1L)

        // Generate exact amortization schedule with final-month principal reconciliation
        val schedule = mutableListOf<LoanInstallment>()
        var remaining = principalMinor
        var totalInterest = 0L

        for (month in 1..tenureMonths) {
            val opening = remaining
            val interestComponent = if (annualRateBps == 0) {
                0L
            } else {
                BigDecimal.valueOf(opening)
                    .multiply(monthlyRate, MC)
                    .setScale(0, RoundingMode.HALF_EVEN)
                    .longValueExact()
            }

            val principalComponent: Long
            val actualEmi: Long
            if (month == tenureMonths) {
                principalComponent = opening
                actualEmi = principalComponent + interestComponent
            } else {
                val tentativePrincipal = (standardEmiMinor - interestComponent).coerceAtLeast(0L)
                principalComponent = tentativePrincipal.coerceAtMost(opening)
                actualEmi = principalComponent + interestComponent
            }

            val closing = (opening - principalComponent).coerceAtLeast(0L)
            remaining = closing
            totalInterest += interestComponent

            schedule.add(
                LoanInstallment(
                    installmentNumber = month,
                    dueDateLabel = "Month $month",
                    openingPrincipalMinor = opening,
                    principalComponentMinor = principalComponent,
                    interestComponentMinor = interestComponent,
                    emiMinor = actualEmi,
                    closingPrincipalMinor = closing,
                    status = "PENDING"
                )
            )
        }

        val totalRepayment = principalMinor + totalInterest
        val totalPayableIncludingFees = totalRepayment + feeMinor
        val netDisbursed = (principalMinor - feeMinor).coerceAtLeast(1L)

        val effectiveAprBps = if (annualRateBps == 0 && processingFeeBps == 0) {
            0
        } else {
            computeEffectiveAprBps(
                netDisbursedMinor = netDisbursed,
                schedule = schedule,
                fallbackRateBps = annualRateBps
            )
        }

        return LoanQuote(
            principalMinor = principalMinor,
            tenureMonths = tenureMonths,
            annualRateBps = annualRateBps,
            processingFeeBps = processingFeeBps,
            processingFeeMinor = feeMinor,
            netDisbursedMinor = netDisbursed,
            emiMinor = standardEmiMinor,
            totalInterestMinor = totalInterest,
            totalRepaymentMinor = totalRepayment,
            totalPayableIncludingFeesMinor = totalPayableIncludingFees,
            effectiveAprBps = effectiveAprBps,
            schedule = schedule
        )
    }

    /**
     * Exact per-diem interest accrual using Actual/365 (standard year) or Actual/366 (leap year)
     * in integer minor units with HALF_EVEN banker's rounding.
     */
    fun calculateDailyAccrualMinor(
        principalMinor: Long,
        annualRateBps: Int,
        days: Int,
        isLeapYear: Boolean = false
    ): Long {
        require(principalMinor >= 0L) { "Principal must be non-negative minor units" }
        require(annualRateBps in 0..6000) { "Annual rate must be between 0 and 6000 bps" }
        require(days >= 0) { "Accrual days must be non-negative" }
        if (principalMinor == 0L || annualRateBps == 0 || days == 0) return 0L

        val dayCountBasis = if (isLeapYear) BigDecimal("366") else BigDecimal("365")
        return BigDecimal.valueOf(principalMinor)
            .multiply(BigDecimal.valueOf(annualRateBps.toLong()), MC)
            .multiply(BigDecimal.valueOf(days.toLong()), MC)
            .divide(BPS_DIVISOR, MC)
            .divide(dayCountBasis, 0, RoundingMode.HALF_EVEN)
            .longValueExact()
    }

    /**
     * Solves for monthly IRR using BigDecimal bisection where PV(cashflows) == netDisbursedMinor,
     * then converts to annualized effective APR in basis points.
     */
    private fun computeEffectiveAprBps(
        netDisbursedMinor: Long,
        schedule: List<LoanInstallment>,
        fallbackRateBps: Int
    ): Int {
        if (schedule.isEmpty() || netDisbursedMinor <= 0L) return fallbackRateBps
        val targetPv = BigDecimal.valueOf(netDisbursedMinor)
        if (presentValue(schedule, ZERO) <= targetPv) return 0

        var low = ZERO
        var high = BigDecimal("0.15") // 180% nominal annual upper bound

        repeat(48) {
            val mid = low.add(high, MC).divide(BigDecimal("2"), MC)
            val pv = presentValue(schedule, mid)
            if (pv > targetPv) {
                low = mid
            } else {
                high = mid
            }
        }

        val monthlyIrr = low.add(high, MC).divide(BigDecimal("2"), MC)
        val annualizedNominalBps = monthlyIrr
            .multiply(MONTHS_PER_YEAR, MC)
            .multiply(BPS_DIVISOR, MC)
            .setScale(0, RoundingMode.HALF_EVEN)
            .toInt()
        return annualizedNominalBps.coerceIn(0, 7500)
    }

    private fun presentValue(schedule: List<LoanInstallment>, monthlyRate: BigDecimal): BigDecimal {
        var sum = ZERO
        var discount = ONE
        val factor = ONE.add(monthlyRate, MC)
        for (inst in schedule) {
            discount = discount.multiply(factor, MC)
            sum = sum.add(BigDecimal.valueOf(inst.emiMinor).divide(discount, MC), MC)
        }
        return sum
    }

    fun formatMoney(amountMinor: Long, currency: CurrencyRegion, showDecimals: Boolean = true): String {
        val isNegative = amountMinor < 0L
        val absMinor = kotlin.math.abs(amountMinor)
        val major = absMinor / 100L
        val minor = absMinor % 100L

        val majorFormatted = if (currency == CurrencyRegion.INR) {
            formatIndianGrouping(major)
        } else {
            formatInternationalGrouping(major)
        }

        val prefix = if (isNegative) "-${currency.symbol}" else currency.symbol
        return if (showDecimals) {
            "$prefix$majorFormatted.${minor.toString().padStart(2, '0')}"
        } else {
            "$prefix$majorFormatted"
        }
    }

    fun formatBps(bps: Int): String {
        val whole = bps / 100
        val frac = kotlin.math.abs(bps % 100)
        return "$whole.${frac.toString().padStart(2, '0')}%"
    }

    fun parseMajorInputToMinor(rawInput: String): Long? {
        val cleaned = rawInput.replace(",", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return null
        return try {
            val dec = BigDecimal(cleaned)
            if (dec < ZERO) return null
            dec.multiply(BigDecimal("100"), MC)
                .setScale(0, RoundingMode.HALF_EVEN)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun parsePercentInputToBps(rawInput: String): Int? {
        val cleaned = rawInput.replace("%", "").trim()
        if (cleaned.isEmpty()) return null
        return try {
            val dec = BigDecimal(cleaned)
            if (dec < ZERO) return null
            dec.multiply(BigDecimal("100"), MC)
                .setScale(0, RoundingMode.HALF_EVEN)
                .toInt()
        } catch (_: Exception) {
            null
        }
    }

    private fun formatIndianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val remaining = s.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            sb.append(remaining[i])
            count++
            if (count == 2 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return "${sb.reverse()},$lastThree"
    }

    private fun formatInternationalGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            sb.append(s[i])
            count++
            if (count == 3 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString()
    }
}
