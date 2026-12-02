package com.example.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class UnderwritingDecision(
    val approved: Boolean,
    val score: Int,
    val creditGrade: CreditGrade,
    val approvedPrincipalMinor: Long,
    val offeredRateBps: Int,
    val dtiBps: Int,
    val reasonCodes: List<String>
)

/**
 * Deterministic underwriting & credit decisioning engine.
 * Evaluates KYC verification, consent compliance, income floors, DTI ratio (in basis points),
 * employment stability, and product caps without non-deterministic randomness.
 */
object UnderwritingEngine {

    private val MC = MathContext.DECIMAL128
    private val BPS_SCALE = BigDecimal("10000")

    fun evaluate(
        profile: BorrowerProfile,
        product: LoanProductType,
        currency: CurrencyRegion,
        requestedPrincipalMinor: Long,
        tenureMonths: Int,
        requestedRateBps: Int
    ): UnderwritingDecision {
        val reasons = mutableListOf<String>()
        var score = 580

        // 1. Hard compliance gates: KYC, OTP, Consents
        if (profile.kycStatusEnum != KycStatus.VERIFIED) {
            reasons.add("KYC_NOT_VERIFIED")
            return UnderwritingDecision(
                approved = false,
                score = 350,
                creditGrade = CreditGrade.DECLINED,
                approvedPrincipalMinor = 0L,
                offeredRateBps = requestedRateBps,
                dtiBps = 10000,
                reasonCodes = reasons
            )
        }
        score += 70
        reasons.add("KYC_VERIFIED")

        if (!profile.allConsentsGranted) {
            reasons.add("MISSING_REGULATORY_CONSENT")
            return UnderwritingDecision(
                approved = false,
                score = 390,
                creditGrade = CreditGrade.DECLINED,
                approvedPrincipalMinor = 0L,
                offeredRateBps = requestedRateBps,
                dtiBps = 10000,
                reasonCodes = reasons
            )
        }
        reasons.add("CONSENTS_RECORDED")

        if (profile.otpVerified && profile.emailVerified) {
            score += 35
            reasons.add("IDENTITY_OTP_VERIFIED")
        }

        // 2. Minimum income floor check
        val income = profile.monthlyIncomeMinor
        if (income < currency.minIncomeFloorMinor) {
            reasons.add("INCOME_BELOW_MINIMUM_FLOOR")
            return UnderwritingDecision(
                approved = false,
                score = 440,
                creditGrade = CreditGrade.DECLINED,
                approvedPrincipalMinor = 0L,
                offeredRateBps = requestedRateBps,
                dtiBps = 10000,
                reasonCodes = reasons
            )
        }
        if (income >= currency.minIncomeFloorMinor * 3L) {
            score += 65
            reasons.add("STRONG_INCOME_BUFFER")
        } else {
            score += 30
            reasons.add("INCOME_MEETS_FLOOR")
        }

        // 3. Employment stability scoring
        when (profile.employmentEnum) {
            EmploymentType.SALARIED -> {
                score += 45
                reasons.add("EMPLOYMENT_SALARIED_STABLE")
            }
            EmploymentType.BUSINESS_OWNER -> {
                score += 30
                reasons.add("EMPLOYMENT_BUSINESS_CASHFLOW")
            }
            EmploymentType.SELF_EMPLOYED -> {
                score += 20
                reasons.add("EMPLOYMENT_SELF_EMPLOYED")
            }
        }

        // 4. Projected EMI & exact DTI in basis points
        val clampedPrincipal = requestedPrincipalMinor.coerceIn(
            product.minPrincipalMinor(currency),
            product.maxPrincipalMinor(currency)
        )
        val initialQuote = FinancialMathEngine.calculateLoanQuote(
            principalMinor = clampedPrincipal,
            tenureMonths = tenureMonths,
            annualRateBps = requestedRateBps,
            processingFeeBps = product.processingFeeBps
        )
        val totalObligations = profile.monthlyObligationsMinor + initialQuote.emiMinor
        val dtiBps = BigDecimal.valueOf(totalObligations)
            .multiply(BPS_SCALE, MC)
            .divide(BigDecimal.valueOf(income), 0, RoundingMode.HALF_EVEN)
            .toInt()
            .coerceIn(0, 10000)

        var approvedPrincipal = clampedPrincipal

        if (dtiBps <= 3000) {
            score += 55
            reasons.add("DTI_EXCELLENT_UNDER_30PCT")
        } else if (dtiBps <= product.maxDtiBps) {
            score += 20
            reasons.add("DTI_WITHIN_POLICY_LIMIT")
        } else {
            // Check if partial counter-offer principal brings DTI inside policy limit
            val maxAllowableEmi = BigDecimal.valueOf(income)
                .multiply(BigDecimal.valueOf(product.maxDtiBps.toLong()), MC)
                .divide(BPS_SCALE, 0, RoundingMode.DOWN)
                .longValueExact() - profile.monthlyObligationsMinor

            if (maxAllowableEmi <= 0L || initialQuote.emiMinor <= 0L) {
                reasons.add("DTI_EXCEEDS_MAX_THRESHOLD")
                return UnderwritingDecision(
                    approved = false,
                    score = (score - 120).coerceAtLeast(320),
                    creditGrade = CreditGrade.DECLINED,
                    approvedPrincipalMinor = 0L,
                    offeredRateBps = requestedRateBps,
                    dtiBps = dtiBps,
                    reasonCodes = reasons
                )
            }

            val scaledPrincipal = BigDecimal.valueOf(clampedPrincipal)
                .multiply(BigDecimal.valueOf(maxAllowableEmi), MC)
                .divide(BigDecimal.valueOf(initialQuote.emiMinor), 0, RoundingMode.DOWN)
                .longValueExact()

            if (scaledPrincipal < product.minPrincipalMinor(currency)) {
                reasons.add("DTI_EXCEEDS_MAX_THRESHOLD")
                return UnderwritingDecision(
                    approved = false,
                    score = (score - 100).coerceAtLeast(350),
                    creditGrade = CreditGrade.DECLINED,
                    approvedPrincipalMinor = 0L,
                    offeredRateBps = requestedRateBps,
                    dtiBps = dtiBps,
                    reasonCodes = reasons
                )
            }

            approvedPrincipal = scaledPrincipal
            score -= 25
            reasons.add("PRINCIPAL_ADJUSTED_FOR_DTI_CAP")
        }

        val finalScore = score.coerceIn(300, 850)
        val (grade, rateAdjustmentBps) = when {
            finalScore >= 760 -> CreditGrade.A to -75
            finalScore >= 700 -> CreditGrade.B to 0
            finalScore >= 640 -> CreditGrade.C to 100
            finalScore >= 580 -> CreditGrade.D to 225
            else -> CreditGrade.DECLINED to 0
        }

        if (grade == CreditGrade.DECLINED) {
            reasons.add("SCORE_BELOW_CUTOFF")
            return UnderwritingDecision(
                approved = false,
                score = finalScore,
                creditGrade = CreditGrade.DECLINED,
                approvedPrincipalMinor = 0L,
                offeredRateBps = requestedRateBps,
                dtiBps = dtiBps,
                reasonCodes = reasons
            )
        }

        val offeredRate = (requestedRateBps + rateAdjustmentBps)
            .coerceIn(product.minRateBps, product.maxRateBps)

        return UnderwritingDecision(
            approved = true,
            score = finalScore,
            creditGrade = grade,
            approvedPrincipalMinor = approvedPrincipal,
            offeredRateBps = offeredRate,
            dtiBps = dtiBps,
            reasonCodes = reasons
        )
    }
}
