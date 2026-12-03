package com.example

import androidx.biometric.BiometricManager
import com.example.data.BiometricAuthManager
import com.example.data.BiometricAvailability
import com.example.data.BiometricSecurityState
import com.example.data.BiometricSessionGuard
import com.example.data.maskEmailForLogs
import com.example.data.redactSensitivePii
import com.example.domain.BorrowerProfile
import com.example.domain.CountryOption
import com.example.domain.CreditGrade
import com.example.domain.CurrencyRegion
import com.example.domain.DoubleEntryLedgerEngine
import com.example.domain.EmploymentType
import com.example.domain.FinancialMathEngine
import com.example.domain.IdDocumentType
import com.example.domain.IllegalLoanStateTransitionException
import com.example.domain.IncomeProofDocType
import com.example.domain.KycAddressInput
import com.example.domain.KycIdentityInput
import com.example.domain.KycIncomeInput
import com.example.domain.KycStatus
import com.example.domain.KycValidationEngine
import com.example.domain.LedgerEntry
import com.example.domain.LoanApplication
import com.example.domain.LoanProductType
import com.example.domain.LoanStateMachine
import com.example.domain.LoanStatus
import com.example.domain.LoanStatusTrackingService
import com.example.domain.ResidenceType
import com.example.domain.UnderwritingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FintechCoreUnitTest {

    @Test
    fun `exact minor-unit EMI and amortization schedule reconcile principal to zero drift`() {
        // ₹1,00,000.00 (10,000,000 paise) at 12.00% p.a. (1200 bps) for 12 months, 2% fee
        val quote = FinancialMathEngine.calculateLoanQuote(
            principalMinor = 10_000_000L,
            tenureMonths = 12,
            annualRateBps = 1200,
            processingFeeBps = 200
        )

        // Exact monthly EMI for ₹1,00,000 @ 12% for 12m is ₹8,884.88 -> 888,488 paise
        assertEquals(888_488L, quote.emiMinor)
        assertEquals(200_000L, quote.processingFeeMinor)
        assertEquals(9_800_000L, quote.netDisbursedMinor)
        assertEquals(12, quote.schedule.size)

        // Exact sum of principal components must equal original principal down to the single paisa
        val sumPrincipal = quote.schedule.sumOf { it.principalComponentMinor }
        assertEquals(10_000_000L, sumPrincipal)
        assertEquals(0L, quote.schedule.last().closingPrincipalMinor)

        // Effective APR including 2% upfront fee must be strictly greater than nominal 12.00%
        assertTrue(quote.effectiveAprBps > 1200)
        assertEquals(quote.principalMinor + quote.totalInterestMinor, quote.totalRepaymentMinor)
    }

    @Test
    fun `USD currency formatting and zero-interest amortization work accurately`() {
        val quote = FinancialMathEngine.calculateLoanQuote(
            principalMinor = 120_000L, // $1,200.00
            tenureMonths = 12,
            annualRateBps = 0,
            processingFeeBps = 0
        )
        assertEquals(10_000L, quote.emiMinor)
        assertEquals(0L, quote.totalInterestMinor)
        assertEquals(120_000L, quote.totalRepaymentMinor)
        assertEquals("$1,200.00", FinancialMathEngine.formatMoney(120_000L, CurrencyRegion.USD))
        assertEquals("₹2,50,000.00", FinancialMathEngine.formatMoney(25_000_000L, CurrencyRegion.INR))
    }

    @Test
    fun `loan state machine enforces valid 8-state transitions and rejects illegal jumps`() {
        assertTrue(LoanStateMachine.canTransition(LoanStatus.DRAFT, LoanStatus.KYC_PENDING))
        assertTrue(LoanStateMachine.canTransition(LoanStatus.KYC_PENDING, LoanStatus.UNDERWRITING))
        assertTrue(LoanStateMachine.canTransition(LoanStatus.UNDERWRITING, LoanStatus.APPROVED))
        assertTrue(LoanStateMachine.canTransition(LoanStatus.APPROVED, LoanStatus.DISBURSED))
        assertTrue(LoanStateMachine.canTransition(LoanStatus.DISBURSED, LoanStatus.ACTIVE))
        assertTrue(LoanStateMachine.canTransition(LoanStatus.ACTIVE, LoanStatus.CLOSED))
        assertTrue(LoanStateMachine.canTransition(LoanStatus.ACTIVE, LoanStatus.DEFAULTED))

        // Illegal jumps must fail
        val illegalJump = LoanStateMachine.validateTransition(LoanStatus.DRAFT, LoanStatus.DISBURSED)
        assertTrue(illegalJump.isFailure)
        assertTrue(illegalJump.exceptionOrNull() is IllegalLoanStateTransitionException)

        // Terminal states cannot transition
        assertFalse(LoanStateMachine.canTransition(LoanStatus.CLOSED, LoanStatus.ACTIVE))
        assertFalse(LoanStateMachine.canTransition(LoanStatus.DEFAULTED, LoanStatus.ACTIVE))
    }

    @Test
    fun `status tracking service reports accurate progress and next action`() {
        val loan = LoanApplication(
            id = "LN_TEST001",
            status = LoanStatus.UNDERWRITING.code,
            tenureMonths = 12
        )
        val snapshot = LoanStatusTrackingService.getApplicationStatus(loan)
        assertEquals("LN_TEST001", snapshot.loanId)
        assertEquals(LoanStatus.UNDERWRITING, snapshot.currentStatus)
        assertTrue(snapshot.allowedNextStates.contains(LoanStatus.APPROVED))
        assertFalse(snapshot.isTerminal)
    }

    @Test
    fun `deterministic underwriting approves verified low-DTI borrower and declines unverified KYC`() {
        val verifiedProfile = BorrowerProfile(
            userId = "u1",
            fullName = "Priya Nair",
            email = "priya@example.com",
            emailVerified = true,
            otpVerified = true,
            employmentType = EmploymentType.SALARIED.code,
            monthlyIncomeMinor = 15_000_000L, // ₹1,50,000
            monthlyObligationsMinor = 1_500_000L, // ₹15,000
            kycIdMasked = "ABCDE1234F",
            kycStatus = KycStatus.VERIFIED.code,
            consentBureauPull = true,
            consentKfsTerms = true,
            consentPrivacyPolicy = true
        )

        val approved = UnderwritingEngine.evaluate(
            profile = verifiedProfile,
            product = LoanProductType.PERSONAL,
            currency = CurrencyRegion.INR,
            requestedPrincipalMinor = 20_000_000L, // ₹2,00,000
            tenureMonths = 24,
            requestedRateBps = 1250
        )
        assertTrue(approved.approved)
        assertEquals(CreditGrade.A, approved.creditGrade)
        assertTrue(approved.reasonCodes.contains("KYC_VERIFIED"))
        assertEquals(20_000_000L, approved.approvedPrincipalMinor)

        val unverifiedProfile = verifiedProfile.copy(kycStatus = KycStatus.NOT_STARTED.code)
        val declined = UnderwritingEngine.evaluate(
            profile = unverifiedProfile,
            product = LoanProductType.PERSONAL,
            currency = CurrencyRegion.INR,
            requestedPrincipalMinor = 20_000_000L,
            tenureMonths = 24,
            requestedRateBps = 1250
        )
        assertFalse(declined.approved)
        assertEquals(CreditGrade.DECLINED, declined.creditGrade)
        assertTrue(declined.reasonCodes.contains("KYC_NOT_VERIFIED"))
    }

    @Test
    fun `double-entry ledger engine creates balanced disbursement and repayment entries`() {
        val quote = FinancialMathEngine.calculateLoanQuote(10_000_000L, 12, 1200, 200)
        val disbPostings = DoubleEntryLedgerEngine.buildDisbursementPostings(
            principalMinor = quote.principalMinor,
            processingFeeMinor = quote.processingFeeMinor,
            loanId = "LN_LEDGER1"
        )
        val repPostings = DoubleEntryLedgerEngine.buildRepaymentPostings(
            installment = quote.schedule.first(),
            loanId = "LN_LEDGER1",
            sourceLabel = "PAYMENT_WEBHOOK"
        )

        val allEntries = (disbPostings + repPostings).mapIndexed { idx, spec ->
            LedgerEntry(
                id = "LED_$idx",
                userId = "u1",
                loanId = "LN_LEDGER1",
                transactionGroupId = "TXN_1",
                idempotencyKey = "IDEM_0001",
                entryType = spec.entryType.code,
                debitAccount = spec.debitAccount,
                creditAccount = spec.creditAccount,
                amountMinor = spec.amountMinor,
                currencyCode = "INR",
                note = spec.note
            )
        }

        val audit = DoubleEntryLedgerEngine.auditBalance(allEntries)
        assertTrue(audit.isBalanced)
        assertEquals(4, audit.totalEntries)
        assertEquals(audit.totalDebitsMinor, audit.totalCreditsMinor)
    }

    @Test
    fun `biometric session guard enforces lock, timeout expiry, and per-transaction prompts`() {
        val initial = BiometricSecurityState()
        val t0 = 1_700_000_000_000L

        // Locked initially when biometric hardware is ready
        assertFalse(BiometricSessionGuard.isScreenUnlocked(initial, BiometricAvailability.AVAILABLE, t0))
        assertTrue(BiometricSessionGuard.shouldPromptForTransaction(initial, BiometricAvailability.AVAILABLE))

        // Unlocked after BiometricPrompt verification
        val unlocked = BiometricSessionGuard.markUnlocked(initial, t0)
        assertTrue(BiometricSessionGuard.isScreenUnlocked(unlocked, BiometricAvailability.AVAILABLE, t0 + 60_000L))

        // Expires automatically after 5-minute timeout
        assertFalse(
            BiometricSessionGuard.isScreenUnlocked(
                unlocked,
                BiometricAvailability.AVAILABLE,
                t0 + BiometricSessionGuard.DEFAULT_SESSION_TIMEOUT_MS + 1L
            )
        )

        // Manual or background lock immediately revokes access
        val relocked = BiometricSessionGuard.lock(unlocked, "Backgrounded")
        assertFalse(BiometricSessionGuard.isScreenUnlocked(relocked, BiometricAvailability.AVAILABLE, t0 + 1_000L))

        // API-level authenticator selection stays safe across API 24-36
        val api30Auth = BiometricAuthManager.allowedAuthenticators(sdkInt = 30)
        assertEquals(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            api30Auth
        )
        assertTrue(BiometricAuthManager.includesDeviceCredential(api30Auth))

        val api29Auth = BiometricAuthManager.allowedAuthenticators(sdkInt = 29)
        assertEquals(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            api29Auth
        )

        val api26Auth = BiometricAuthManager.allowedAuthenticators(sdkInt = 26)
        assertEquals(BiometricManager.Authenticators.BIOMETRIC_WEAK, api26Auth)
        assertFalse(BiometricAuthManager.includesDeviceCredential(api26Auth))
    }

    @Test
    fun `KYC validation engine enforces identity age, PAN format, postal codes, income bounds, and doc hashes`() {
        // Underage & invalid PAN rejected
        val invalidId = KycValidationEngine.validateIdentity(
            input = KycIdentityInput(
                fullName = "A",
                dateOfBirth = "2015-05-10",
                phoneInput = "12345",
                idDocumentType = IdDocumentType.PAN,
                idNumberInput = "BADPAN",
                otpVerified = false
            ),
            nowYear = 2026,
            nowMonth = 12,
            nowDay = 2
        )
        assertFalse(invalidId.isValid)
        assertTrue(invalidId.fullNameError != null)
        assertTrue(invalidId.dateOfBirthError != null)
        assertTrue(invalidId.phoneError != null)
        assertTrue(invalidId.idNumberError != null)
        assertTrue(invalidId.otpError != null)

        // Valid identity passes & PII masking redacts middle chars
        val validId = KycValidationEngine.validateIdentity(
            input = KycIdentityInput(
                fullName = "Aarav Sharma",
                dateOfBirth = "1994-06-15",
                phoneInput = "+919876543210",
                idDocumentType = IdDocumentType.PAN,
                idNumberInput = "ABCDE1234F",
                otpVerified = true
            ),
            nowYear = 2026,
            nowMonth = 12,
            nowDay = 2
        )
        assertTrue(validId.isValid)
        assertEquals("AB*****34F", KycValidationEngine.maskIdentityNumber("ABCDE1234F"))
        assertEquals("+91 ••••••3210", KycValidationEngine.maskPhoneNumber("+919876543210"))

        // Regional postal validation
        val badPin = KycValidationEngine.validateAddress(
            KycAddressInput(
                addressLine1 = "42 MG Road",
                addressLine2 = "",
                city = "Bengaluru",
                stateProvince = "Karnataka",
                postalCode = "012345",
                country = CountryOption.IN,
                residenceType = ResidenceType.RENTED
            )
        )
        assertFalse(badPin.isValid)
        assertTrue(badPin.postalCodeError != null)

        val goodPin = KycValidationEngine.validateAddress(
            KycAddressInput(
                addressLine1 = "42 MG Road, Indiranagar",
                addressLine2 = "Apt 4B",
                city = "Bengaluru",
                stateProvince = "Karnataka",
                postalCode = "560038",
                country = CountryOption.IN,
                residenceType = ResidenceType.RENTED
            )
        )
        assertTrue(goodPin.isValid)

        // Income proof requirement & SHA-256 hash generation
        val noDocIncome = KycValidationEngine.validateIncome(
            KycIncomeInput(
                employmentType = EmploymentType.SALARIED,
                employerName = "CrestTech Systems",
                currency = CurrencyRegion.INR,
                monthlyIncomeMajorText = "120000",
                monthlyObligationsMajorText = "15000",
                incomeProofDocuments = emptyList()
            )
        )
        assertFalse(noDocIncome.isValid)
        assertTrue(noDocIncome.documentsError != null)

        val proofDoc = KycValidationEngine.buildReferenceIncomeDocument(
            docType = IncomeProofDocType.PAYSLIP,
            referenceNumber = "PAY-2026-11",
            employerName = "CrestTech Systems"
        )
        assertEquals(64, proofDoc.sha256Digest.length)
        assertTrue(KycValidationEngine.isValidDocumentMetadata(proofDoc))

        val validIncome = KycValidationEngine.validateIncome(
            KycIncomeInput(
                employmentType = EmploymentType.SALARIED,
                employerName = "CrestTech Systems",
                currency = CurrencyRegion.INR,
                monthlyIncomeMajorText = "120000",
                monthlyObligationsMajorText = "15000",
                incomeProofDocuments = listOf(proofDoc)
            )
        )
        assertTrue(validIncome.isValid)
        assertEquals(12_000_000L, validIncome.parsedIncomeMinor)
        assertEquals(1_500_000L, validIncome.parsedObligationsMinor)
    }

    @Test
    fun `zero-interest APR, leap-year daily accrual, and fractional paise rounding stay exact`() {
        // Zero-interest & zero-fee loan must report 0 bps effective APR (never clamped to 100 bps)
        val zeroRateQuote = FinancialMathEngine.calculateLoanQuote(
            principalMinor = 100_001L, // odd minor units to test fractional paise reconciliation
            tenureMonths = 3,
            annualRateBps = 0,
            processingFeeBps = 0
        )
        assertEquals(0, zeroRateQuote.effectiveAprBps)
        assertEquals(0L, zeroRateQuote.totalInterestMinor)
        assertEquals(100_001L, zeroRateQuote.schedule.sumOf { it.principalComponentMinor })
        assertEquals(0L, zeroRateQuote.schedule.last().closingPrincipalMinor)

        // Leap-year (Actual/366) vs standard-year (Actual/365) daily accrual
        val stdYearAccrual = FinancialMathEngine.calculateDailyAccrualMinor(
            principalMinor = 10_000_000L, // ₹1,00,000.00
            annualRateBps = 1200,         // 12.00%
            days = 365,
            isLeapYear = false
        )
        val leapYearAccrual = FinancialMathEngine.calculateDailyAccrualMinor(
            principalMinor = 10_000_000L,
            annualRateBps = 1200,
            days = 366,
            isLeapYear = true
        )
        val leapYearOneDay = FinancialMathEngine.calculateDailyAccrualMinor(
            principalMinor = 10_000_000L,
            annualRateBps = 1200,
            days = 1,
            isLeapYear = true
        )
        val stdYearOneDay = FinancialMathEngine.calculateDailyAccrualMinor(
            principalMinor = 10_000_000L,
            annualRateBps = 1200,
            days = 1,
            isLeapYear = false
        )
        assertEquals(1_200_000L, stdYearAccrual)
        assertEquals(1_200_000L, leapYearAccrual)
        assertTrue(leapYearOneDay < stdYearOneDay)
    }

    @Test
    fun `balance-aware state machine blocks ACTIVE closure until principal and fees are zero`() {
        assertTrue(
            LoanStateMachine.validateTransition(
                from = LoanStatus.ACTIVE,
                to = LoanStatus.CLOSED,
                remainingPrincipalMinor = 50_000L,
                unpaidFeeMinor = 0L
            ).isFailure
        )
        assertTrue(
            LoanStateMachine.validateTransition(
                from = LoanStatus.ACTIVE,
                to = LoanStatus.CLOSED,
                remainingPrincipalMinor = 0L,
                unpaidFeeMinor = 500L
            ).isFailure
        )
        assertTrue(
            LoanStateMachine.validateTransition(
                from = LoanStatus.ACTIVE,
                to = LoanStatus.CLOSED,
                remainingPrincipalMinor = 0L,
                unpaidFeeMinor = 0L
            ).isSuccess
        )
        // Pre-funding withdrawal from DRAFT -> CLOSED still allowed cleanly
        assertTrue(
            LoanStateMachine.validateTransition(
                from = LoanStatus.DRAFT,
                to = LoanStatus.CLOSED,
                remainingPrincipalMinor = 100_000L,
                unpaidFeeMinor = 0L
            ).isSuccess
        )
    }

    @Test
    fun `error handler redacts emails, PAN, Aadhaar, IFSC, and JWT tokens from Logcat payloads`() {
        assertEquals("a***v@crestlend.in", maskEmailForLogs("aarav@crestlend.in"))
        val rawMsg = "Denied for aarav@crestlend.in PAN ABCDE1234F Aadhaar 1234 5678 9012 IFSC HDFC0001234 token eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signaturePayload123"
        val redacted = redactSensitivePii(rawMsg)
        assertFalse(redacted.contains("ABCDE1234F"))
        assertFalse(redacted.contains("1234 5678 9012"))
        assertFalse(redacted.contains("HDFC0001234"))
        assertFalse(redacted.contains("eyJhbGciOiJSUzI1NiJ9"))
        assertFalse(redacted.contains("aarav@crestlend.in"))
        assertTrue(redacted.contains("[REDACTED_PAN]"))
        assertTrue(redacted.contains("[REDACTED_AADHAAR]"))
        assertTrue(redacted.contains("[REDACTED_IFSC]"))
        assertTrue(redacted.contains("[REDACTED_TOKEN]"))
        assertTrue(redacted.contains("a***v@crestlend.in"))
    }
}
