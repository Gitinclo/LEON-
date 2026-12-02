package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BiometricSecurityState
import com.example.data.BiometricSessionGuard
import com.example.data.FirestoreLoanRepository
import com.example.data.IdempotentOutcome
import com.example.domain.BorrowerProfile
import com.example.domain.CurrencyRegion
import com.example.domain.EmploymentType
import com.example.domain.FinancialMathEngine
import com.example.domain.IdempotencyOperationType
import com.example.domain.IdempotencyRecord
import com.example.domain.KycDocumentRecord
import com.example.domain.KycOnboardingSubmission
import com.example.domain.KycStatus
import com.example.domain.LedgerEntry
import com.example.domain.LoanApplication
import com.example.domain.LoanProductType
import com.example.domain.LoanQuote
import com.example.domain.LoanStatusTrackingSnapshot
import com.example.domain.ThemePreset
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CalculatorState(
    val product: LoanProductType = LoanProductType.PERSONAL,
    val currency: CurrencyRegion = CurrencyRegion.INR,
    val principalMinor: Long = LoanProductType.PERSONAL.defaultPrincipalMinor(CurrencyRegion.INR),
    val annualRateBps: Int = LoanProductType.PERSONAL.defaultRateBps,
    val tenureMonths: Int = LoanProductType.PERSONAL.defaultTenureMonths,
    val quote: LoanQuote = FinancialMathEngine.calculateLoanQuote(
        principalMinor = LoanProductType.PERSONAL.defaultPrincipalMinor(CurrencyRegion.INR),
        tenureMonths = LoanProductType.PERSONAL.defaultTenureMonths,
        annualRateBps = LoanProductType.PERSONAL.defaultRateBps,
        processingFeeBps = LoanProductType.PERSONAL.processingFeeBps
    )
)

data class ActionBanner(
    val message: String,
    val isError: Boolean = false
)

class LoanAppViewModel(
    private val repository: FirestoreLoanRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    val isAdminUser: Boolean = currentUserEmail.equals(ADMIN_EMAIL, ignoreCase = true)

    val profileState: StateFlow<UiState<BorrowerProfile?>> = repository
        .observeBorrowerProfile(currentUserId)
        .map<BorrowerProfile?, UiState<BorrowerProfile?>> { profile ->
            if (profile != null) {
                _selectedTheme.value = profile.themePresetEnum
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Profile observation failed", root)
            emit(UiState.Error(root.message ?: "Failed to load borrower profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val loansState: StateFlow<UiState<List<LoanApplication>>> = repository
        .observeUserLoans(currentUserId)
        .map<List<LoanApplication>, UiState<List<LoanApplication>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Loans observation failed", root)
            emit(UiState.Error(root.message ?: "Failed to load loan applications"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val adminLoansState: StateFlow<UiState<List<LoanApplication>>> = if (isAdminUser) {
        repository.observeAllLoansForAdmin(currentUserId)
            .map<List<LoanApplication>, UiState<List<LoanApplication>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreOrThrowCancellation(error)
                Log.w(TAG, "Admin loans observation failed", root)
                emit(UiState.Error(root.message ?: "Failed to load admin loan queue"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    } else {
        loansState
    }

    val ledgerState: StateFlow<UiState<List<LedgerEntry>>> = repository
        .observeUserLedger(currentUserId)
        .map<List<LedgerEntry>, UiState<List<LedgerEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Ledger observation failed", root)
            emit(UiState.Error(root.message ?: "Failed to load financial ledger"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val idempotencyRecordsState: StateFlow<UiState<List<IdempotencyRecord>>> = repository
        .observeIdempotencyRecords(currentUserId)
        .map<List<IdempotencyRecord>, UiState<List<IdempotencyRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "Idempotency observation failed", root)
            emit(UiState.Error(root.message ?: "Failed to load idempotency keys"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val kycDocumentsState: StateFlow<UiState<List<KycDocumentRecord>>> = repository
        .observeUserKycDocuments(currentUserId)
        .map<List<KycDocumentRecord>, UiState<List<KycDocumentRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreOrThrowCancellation(error)
            Log.w(TAG, "KYC documents observation failed", root)
            emit(UiState.Error(root.message ?: "Failed to load income proof documents"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _calculator = MutableStateFlow(CalculatorState())
    val calculator: StateFlow<CalculatorState> = _calculator.asStateFlow()

    private val _selectedTheme = MutableStateFlow(ThemePreset.EMERALD_SLATE)
    val selectedTheme: StateFlow<ThemePreset> = _selectedTheme.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _banner = MutableStateFlow<ActionBanner?>(null)
    val banner: StateFlow<ActionBanner?> = _banner.asStateFlow()

    private val _statusLookupResult = MutableStateFlow<LoanStatusTrackingSnapshot?>(null)
    val statusLookupResult: StateFlow<LoanStatusTrackingSnapshot?> = _statusLookupResult.asStateFlow()

    private val _lastWebhookKey = MutableStateFlow(
        "WHK_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
    )
    val lastWebhookKey: StateFlow<String> = _lastWebhookKey.asStateFlow()

    private val _biometricSecurity = MutableStateFlow(BiometricSecurityState())
    val biometricSecurity: StateFlow<BiometricSecurityState> = _biometricSecurity.asStateFlow()

    fun dismissBanner() {
        _banner.value = null
    }

    fun selectThemePreset(preset: ThemePreset) {
        _selectedTheme.value = preset
    }

    // --- BIOMETRIC SECURITY SESSION CONTROLS ---

    fun onBiometricSessionUnlocked() {
        _biometricSecurity.update { BiometricSessionGuard.markUnlocked(it) }
        _banner.value = ActionBanner("Biometric identity verified.")
    }

    fun onBiometricAuthError(message: String) {
        _biometricSecurity.update { BiometricSessionGuard.recordAuthError(it, message) }
        _banner.value = ActionBanner(message = message, isError = true)
    }

    fun lockBiometricSession(reason: String? = "Sensitive screens locked.") {
        _biometricSecurity.update { current ->
            if (current.isSessionUnlocked) {
                BiometricSessionGuard.lock(current, reason)
            } else {
                current
            }
        }
    }

    fun setRequireBiometricLock(enabled: Boolean) {
        _biometricSecurity.update { current ->
            current.copy(
                requireBiometricLock = enabled,
                lastAuthFeedback = if (enabled) {
                    "Biometric lock enabled for loan applications & repayments."
                } else {
                    "Biometric screen lock disabled."
                },
                lastAuthIsError = false
            )
        }
    }

    fun setRequirePerTransactionPrompt(enabled: Boolean) {
        _biometricSecurity.update { current ->
            current.copy(requirePerTransactionPrompt = enabled)
        }
    }

    // --- REAL-TIME LOAN CALCULATOR MUTATORS ---

    fun selectProduct(product: LoanProductType) {
        _calculator.update { cur ->
            val principal = product.defaultPrincipalMinor(cur.currency)
            val rate = product.defaultRateBps
            val tenure = product.defaultTenureMonths
            cur.copy(
                product = product,
                principalMinor = principal,
                annualRateBps = rate,
                tenureMonths = tenure,
                quote = FinancialMathEngine.calculateLoanQuote(
                    principalMinor = principal,
                    tenureMonths = tenure,
                    annualRateBps = rate,
                    processingFeeBps = product.processingFeeBps
                )
            )
        }
    }

    fun selectCurrency(currency: CurrencyRegion) {
        _calculator.update { cur ->
            val principal = cur.product.defaultPrincipalMinor(currency)
            cur.copy(
                currency = currency,
                principalMinor = principal,
                quote = FinancialMathEngine.calculateLoanQuote(
                    principalMinor = principal,
                    tenureMonths = cur.tenureMonths,
                    annualRateBps = cur.annualRateBps,
                    processingFeeBps = cur.product.processingFeeBps
                )
            )
        }
    }

    fun updatePrincipalMinor(principalMinor: Long) {
        _calculator.update { cur ->
            val clamped = principalMinor.coerceIn(
                cur.product.minPrincipalMinor(cur.currency),
                cur.product.maxPrincipalMinor(cur.currency)
            )
            cur.copy(
                principalMinor = clamped,
                quote = FinancialMathEngine.calculateLoanQuote(
                    principalMinor = clamped,
                    tenureMonths = cur.tenureMonths,
                    annualRateBps = cur.annualRateBps,
                    processingFeeBps = cur.product.processingFeeBps
                )
            )
        }
    }

    fun updateAnnualRateBps(rateBps: Int) {
        _calculator.update { cur ->
            val clamped = rateBps.coerceIn(cur.product.minRateBps, cur.product.maxRateBps)
            cur.copy(
                annualRateBps = clamped,
                quote = FinancialMathEngine.calculateLoanQuote(
                    principalMinor = cur.principalMinor,
                    tenureMonths = cur.tenureMonths,
                    annualRateBps = clamped,
                    processingFeeBps = cur.product.processingFeeBps
                )
            )
        }
    }

    fun updateTenureMonths(months: Int) {
        _calculator.update { cur ->
            val clamped = months.coerceIn(cur.product.minTenureMonths, cur.product.maxTenureMonths)
            cur.copy(
                tenureMonths = clamped,
                quote = FinancialMathEngine.calculateLoanQuote(
                    principalMinor = cur.principalMinor,
                    tenureMonths = clamped,
                    annualRateBps = cur.annualRateBps,
                    processingFeeBps = cur.product.processingFeeBps
                )
            )
        }
    }

    // --- MULTI-STEP KYC & BORROWER PROFILE ---

    fun saveKycOnboarding(submission: KycOnboardingSubmission) {
        viewModelScope.launch {
            _busy.value = true
            val existing = (profileState.value as? UiState.Success)?.data
            val addressReady = submission.addressLine1.isNotBlank() &&
                submission.city.isNotBlank() &&
                submission.stateProvince.isNotBlank() &&
                submission.postalCode.isNotBlank()
            val hasProofDocs = submission.incomeProofDocuments.isNotEmpty()

            val kycStatus = when {
                submission.otpVerified &&
                    submission.kycIdMasked.trim().length >= 4 &&
                    submission.dateOfBirth.isNotBlank() &&
                    addressReady &&
                    submission.monthlyIncomeMinor > 0L &&
                    hasProofDocs &&
                    submission.consentBureauPull &&
                    submission.consentKfsTerms &&
                    submission.consentPrivacyPolicy -> KycStatus.VERIFIED
                submission.kycIdMasked.trim().isNotEmpty() -> KycStatus.SUBMITTED
                else -> KycStatus.NOT_STARTED
            }

            val result = repository.saveBorrowerProfile(
                existingProfile = existing,
                submission = submission.copy(
                    fullName = submission.fullName.ifBlank {
                        currentUserName.ifBlank { "CrestLend Borrower" }
                    }
                ),
                email = currentUserEmail,
                emailVerified = true,
                kycStatus = kycStatus
            )
            _busy.value = false
            result.onSuccess {
                _selectedTheme.value = submission.themePreset
                selectCurrency(submission.currencyRegion)
                _banner.value = ActionBanner(
                    message = if (kycStatus == KycStatus.VERIFIED) {
                        "KYC Verified! Identity, address & ${submission.incomeProofDocuments.size} income proof doc(s) persisted to Firestore."
                    } else {
                        "KYC profile saved to Firestore (Status: ${kycStatus.label})."
                    }
                )
            }.onFailure { err ->
                _banner.value = ActionBanner(
                    message = err.message ?: "Failed to persist KYC onboarding profile",
                    isError = true
                )
            }
        }
    }

    // --- APPLICATION SUBMISSION, UNDERWRITING, DISBURSEMENT, REPAYMENT ---

    fun submitCurrentLoanApplication(onSubmitted: (String) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val calc = _calculator.value
            val profile = (profileState.value as? UiState.Success)?.data
            val idemKey = "APP_${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
            val result = repository.submitLoanApplication(
                profile = profile,
                product = calc.product,
                currency = calc.currency,
                principalMinor = calc.principalMinor,
                tenureMonths = calc.tenureMonths,
                annualRateBps = calc.annualRateBps,
                rawIdempotencyKey = idemKey
            )
            _busy.value = false
            result.onSuccess { outcome ->
                when (outcome) {
                    is IdempotentOutcome.Processed -> {
                        _banner.value = ActionBanner(
                            "Application ${outcome.data} created (Key: ${outcome.idempotencyKey})."
                        )
                        onSubmitted(outcome.data)
                    }
                    is IdempotentOutcome.DuplicateReplay -> {
                        _banner.value = ActionBanner(outcome.message)
                    }
                }
            }.onFailure { err ->
                _banner.value = ActionBanner(
                    message = err.message ?: "Could not submit loan application",
                    isError = true
                )
            }
        }
    }

    fun runUnderwritingForLoan(loan: LoanApplication) {
        viewModelScope.launch {
            val profile = (profileState.value as? UiState.Success)?.data
            if (profile == null) {
                _banner.value = ActionBanner(
                    message = "Complete Borrower Onboarding & KYC first before running underwriting.",
                    isError = true
                )
                return@launch
            }
            _busy.value = true
            val result = repository.runUnderwriting(loan, profile)
            _busy.value = false
            result.onSuccess { decision ->
                if (decision.approved) {
                    val amt = FinancialMathEngine.formatMoney(decision.approvedPrincipalMinor, loan.currencyRegion)
                    _banner.value = ActionBanner(
                        "Approved! Grade ${decision.creditGrade.code} (Score ${decision.score}) · $amt @ ${FinancialMathEngine.formatBps(decision.offeredRateBps)}"
                    )
                } else {
                    _banner.value = ActionBanner(
                        message = "Underwriting declined (${decision.reasonCodes.joinToString(", ")}). Update KYC/income to retry.",
                        isError = true
                    )
                }
            }.onFailure { err ->
                _banner.value = ActionBanner(
                    message = err.message ?: "Underwriting transition failed",
                    isError = true
                )
            }
        }
    }

    fun disburseLoan(loan: LoanApplication) {
        viewModelScope.launch {
            _busy.value = true
            val idemKey = "DISB_${loan.id}_${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"
            val result = repository.disburseLoan(loan, idemKey)
            _busy.value = false
            result.onSuccess { outcome ->
                when (outcome) {
                    is IdempotentOutcome.Processed -> _banner.value = ActionBanner(
                        "Disbursed ${loan.id} & posted balanced double-entry ledger entries (${outcome.idempotencyKey})."
                    )
                    is IdempotentOutcome.DuplicateReplay -> _banner.value = ActionBanner(outcome.message)
                }
            }.onFailure { err ->
                _banner.value = ActionBanner(
                    message = err.message ?: "Disbursement failed",
                    isError = true
                )
            }
        }
    }

    fun payNextInstallment(loan: LoanApplication) {
        viewModelScope.launch {
            _busy.value = true
            val nextInst = loan.installments.firstOrNull { it.status != "PAID" }
            val idemKey = "EMI_${loan.id}_M${nextInst?.installmentNumber ?: 0}_${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"
            val result = repository.recordRepayment(
                loan = loan,
                rawIdempotencyKey = idemKey,
                operationType = IdempotencyOperationType.REPAYMENT,
                sourceLabel = "BORROWER_AUTOPAY"
            )
            _busy.value = false
            result.onSuccess { outcome ->
                when (outcome) {
                    is IdempotentOutcome.Processed -> _banner.value = ActionBanner(
                        "EMI #${nextInst?.installmentNumber ?: ""} settled! Status: ${outcome.data.label} (${outcome.idempotencyKey})"
                    )
                    is IdempotentOutcome.DuplicateReplay -> _banner.value = ActionBanner(outcome.message)
                }
            }.onFailure { err ->
                _banner.value = ActionBanner(
                    message = err.message ?: "Repayment failed",
                    isError = true
                )
            }
        }
    }

    fun triggerPaymentWebhook(loan: LoanApplication, webhookKey: String) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.recordRepayment(
                loan = loan,
                rawIdempotencyKey = webhookKey,
                operationType = IdempotencyOperationType.WEBHOOK,
                sourceLabel = "PAYMENT_WEBHOOK"
            )
            _busy.value = false
            result.onSuccess { outcome ->
                when (outcome) {
                    is IdempotentOutcome.Processed -> _banner.value = ActionBanner(
                        "Webhook accepted & ledger credited (Idempotency-Key: ${outcome.idempotencyKey}). Replay same key to verify guard!"
                    )
                    is IdempotentOutcome.DuplicateReplay -> _banner.value = ActionBanner(
                        "IDEMPOTENCY GUARD HIT: ${outcome.message}"
                    )
                }
            }.onFailure { err ->
                _banner.value = ActionBanner(
                    message = err.message ?: "Webhook delivery failed",
                    isError = true
                )
            }
        }
    }

    fun generateFreshWebhookKey() {
        _lastWebhookKey.value = "WHK_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
    }

    fun exerciseCoolingOff(loan: LoanApplication) {
        viewModelScope.launch {
            _busy.value = true
            val idemKey = "COOL_${loan.id}"
            val result = repository.exerciseCoolingOffExit(loan, idemKey)
            _busy.value = false
            result.onSuccess { outcome ->
                when (outcome) {
                    is IdempotentOutcome.Processed -> _banner.value = ActionBanner(
                        "Cooling-off exit completed for ${loan.id} with zero penalty."
                    )
                    is IdempotentOutcome.DuplicateReplay -> _banner.value = ActionBanner(outcome.message)
                }
            }.onFailure { err ->
                _banner.value = ActionBanner(err.message ?: "Cooling-off exit failed", isError = true)
            }
        }
    }

    fun markLoanDefaulted(loan: LoanApplication) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.markLoanDefaulted(loan)
            _busy.value = false
            result.onSuccess {
                _banner.value = ActionBanner("Loan ${loan.id} marked DEFAULTED (NPA).")
            }.onFailure { err ->
                _banner.value = ActionBanner(err.message ?: "Default transition failed", isError = true)
            }
        }
    }

    fun lookupStatusByLoanId(loanId: String) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.fetchLoanStatusById(loanId)
            _busy.value = false
            result.onSuccess { snapshot ->
                _statusLookupResult.value = snapshot
                _banner.value = ActionBanner("Status fetched: ${snapshot.loanId} is ${snapshot.currentStatus.label}")
            }.onFailure { err ->
                _statusLookupResult.value = null
                _banner.value = ActionBanner(err.message ?: "Status lookup failed", isError = true)
            }
        }
    }

    private fun unwrapFirestoreOrThrowCancellation(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "LoanAppVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val ADMIN_EMAIL = "creatergame31@gmail.com"
    }
}
