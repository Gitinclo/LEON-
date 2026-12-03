package com.example.domain

class IllegalLoanStateTransitionException(
    val from: LoanStatus,
    val to: LoanStatus
) : IllegalStateException("Illegal loan status transition from ${from.code} to ${to.code}")

data class LoanStatusTrackingSnapshot(
    val loanId: String,
    val currentStatus: LoanStatus,
    val allowedNextStates: Set<LoanStatus>,
    val progressStep: Int,
    val totalSteps: Int,
    val nextActionSummary: String,
    val isTerminal: Boolean,
    val history: List<StatusTransitionLog>
)

/**
 * Explicit 8-state loan lifecycle state machine rejecting invalid jumps and terminal mutations.
 */
object LoanStateMachine {

    private val transitionTable: Map<LoanStatus, Set<LoanStatus>> = mapOf(
        LoanStatus.DRAFT to setOf(LoanStatus.KYC_PENDING, LoanStatus.UNDERWRITING, LoanStatus.CLOSED),
        LoanStatus.KYC_PENDING to setOf(LoanStatus.UNDERWRITING, LoanStatus.CLOSED),
        LoanStatus.UNDERWRITING to setOf(LoanStatus.APPROVED, LoanStatus.KYC_PENDING, LoanStatus.CLOSED),
        LoanStatus.APPROVED to setOf(LoanStatus.DISBURSED, LoanStatus.CLOSED),
        LoanStatus.DISBURSED to setOf(LoanStatus.ACTIVE, LoanStatus.CLOSED),
        LoanStatus.ACTIVE to setOf(LoanStatus.ACTIVE, LoanStatus.CLOSED, LoanStatus.DEFAULTED),
        LoanStatus.CLOSED to emptySet(),
        LoanStatus.DEFAULTED to emptySet()
    )

    val orderedLifecycleSteps: List<LoanStatus> = listOf(
        LoanStatus.DRAFT,
        LoanStatus.KYC_PENDING,
        LoanStatus.UNDERWRITING,
        LoanStatus.APPROVED,
        LoanStatus.DISBURSED,
        LoanStatus.ACTIVE,
        LoanStatus.CLOSED
    )

    fun canTransition(from: LoanStatus, to: LoanStatus): Boolean {
        return transitionTable[from]?.contains(to) == true
    }

    fun allowedNextStates(from: LoanStatus): Set<LoanStatus> {
        return transitionTable[from].orEmpty()
    }

    fun isTerminal(status: LoanStatus): Boolean {
        return status == LoanStatus.CLOSED || status == LoanStatus.DEFAULTED
    }

    fun validateTransition(from: LoanStatus, to: LoanStatus): Result<LoanStatus> {
        return if (canTransition(from, to)) {
            Result.success(to)
        } else {
            Result.failure(IllegalLoanStateTransitionException(from, to))
        }
    }

    /**
     * Balance-aware transition guard: closing an ACTIVE loan requires both
     * remainingPrincipalMinor == 0L and unpaidFeeMinor == 0L.
     */
    fun validateTransition(
        from: LoanStatus,
        to: LoanStatus,
        remainingPrincipalMinor: Long,
        unpaidFeeMinor: Long = 0L
    ): Result<LoanStatus> {
        val base = validateTransition(from, to)
        if (base.isFailure) return base
        if (from == LoanStatus.ACTIVE && to == LoanStatus.CLOSED &&
            (remainingPrincipalMinor != 0L || unpaidFeeMinor != 0L)
        ) {
            return Result.failure(
                IllegalStateException(
                    "Cannot close ACTIVE loan with non-zero balance (principal=$remainingPrincipalMinor, fees=$unpaidFeeMinor)"
                )
            )
        }
        return base
    }

    fun createTransitionLog(
        from: LoanStatus?,
        to: LoanStatus,
        actor: String,
        note: String,
        timestampEpochMs: Long = System.currentTimeMillis()
    ): StatusTransitionLog {
        return StatusTransitionLog(
            fromStatus = from?.code ?: "NONE",
            toStatus = to.code,
            actor = actor,
            note = note,
            timestampEpochMs = timestampEpochMs
        )
    }
}

/**
 * Status tracking service exposing deterministic application status snapshots and next-action guidance.
 */
object LoanStatusTrackingService {

    fun getApplicationStatus(loan: LoanApplication): LoanStatusTrackingSnapshot {
        val status = loan.statusEnum
        val nextAction = when (status) {
            LoanStatus.DRAFT -> "Complete borrower KYC details to move into underwriting."
            LoanStatus.KYC_PENDING -> "Verify KYC profile & consents, then run deterministic underwriting."
            LoanStatus.UNDERWRITING -> "Underwriting evaluation in progress."
            LoanStatus.APPROVED -> "Loan approved! Trigger fund disbursement to activate EMI schedule."
            LoanStatus.DISBURSED -> "Funds disbursed. Transitioning to active repayment."
            LoanStatus.ACTIVE -> {
                val remaining = (loan.tenureMonths - loan.paidInstallmentsCount).coerceAtLeast(0)
                "Active repayment: $remaining of ${loan.tenureMonths} installments remaining."
            }
            LoanStatus.CLOSED -> "Loan closed with zero remaining balance."
            LoanStatus.DEFAULTED -> "Loan marked defaulted. Contact operations for restructuring."
        }

        return LoanStatusTrackingSnapshot(
            loanId = loan.id,
            currentStatus = status,
            allowedNextStates = LoanStateMachine.allowedNextStates(status),
            progressStep = status.stepIndex,
            totalSteps = LoanStateMachine.orderedLifecycleSteps.size - 1,
            nextActionSummary = nextAction,
            isTerminal = LoanStateMachine.isTerminal(status),
            history = loan.statusHistory
        )
    }
}
