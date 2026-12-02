package com.example.domain

data class LedgerPostingSpec(
    val entryType: LedgerEntryType,
    val debitAccount: String,
    val creditAccount: String,
    val amountMinor: Long,
    val note: String
)

data class LedgerAuditSummary(
    val totalEntries: Int,
    val totalDebitsMinor: Long,
    val totalCreditsMinor: Long,
    val isBalanced: Boolean
)

/**
 * Double-entry auditable ledger posting generator.
 * Every financial event produces explicit debit/credit account pairs in integer minor units.
 */
object DoubleEntryLedgerEngine {

    const val ACCOUNT_LOAN_RECEIVABLE = "ASSET:LOAN_RECEIVABLE"
    const val ACCOUNT_DISBURSEMENT_CLEARING = "LIABILITY:DISBURSEMENT_CLEARING"
    const val ACCOUNT_FEE_REVENUE = "INCOME:PROCESSING_FEE_REVENUE"
    const val ACCOUNT_INTEREST_INCOME = "INCOME:INTEREST_REVENUE"
    const val ACCOUNT_BORROWER_REPAYMENT_CASH = "ASSET:REPAYMENT_SETTLEMENT_CASH"

    fun buildDisbursementPostings(
        principalMinor: Long,
        processingFeeMinor: Long,
        loanId: String
    ): List<LedgerPostingSpec> {
        require(principalMinor > 0L) { "Disbursement principal must be positive" }
        val list = mutableListOf(
            LedgerPostingSpec(
                entryType = LedgerEntryType.DISBURSEMENT,
                debitAccount = ACCOUNT_LOAN_RECEIVABLE,
                creditAccount = ACCOUNT_DISBURSEMENT_CLEARING,
                amountMinor = principalMinor,
                note = "Direct lender-to-borrower principal disbursement for loan $loanId"
            )
        )
        if (processingFeeMinor > 0L) {
            list.add(
                LedgerPostingSpec(
                    entryType = LedgerEntryType.PROCESSING_FEE,
                    debitAccount = ACCOUNT_DISBURSEMENT_CLEARING,
                    creditAccount = ACCOUNT_FEE_REVENUE,
                    amountMinor = processingFeeMinor,
                    note = "Upfront processing fee recognized per KFS for loan $loanId"
                )
            )
        }
        return list
    }

    fun buildRepaymentPostings(
        installment: LoanInstallment,
        loanId: String,
        sourceLabel: String
    ): List<LedgerPostingSpec> {
        val list = mutableListOf<LedgerPostingSpec>()
        if (installment.principalComponentMinor > 0L) {
            list.add(
                LedgerPostingSpec(
                    entryType = LedgerEntryType.REPAYMENT_PRINCIPAL,
                    debitAccount = ACCOUNT_BORROWER_REPAYMENT_CASH,
                    creditAccount = ACCOUNT_LOAN_RECEIVABLE,
                    amountMinor = installment.principalComponentMinor,
                    note = "EMI #${installment.installmentNumber} principal settled ($sourceLabel) · $loanId"
                )
            )
        }
        if (installment.interestComponentMinor > 0L) {
            list.add(
                LedgerPostingSpec(
                    entryType = LedgerEntryType.REPAYMENT_INTEREST,
                    debitAccount = ACCOUNT_BORROWER_REPAYMENT_CASH,
                    creditAccount = ACCOUNT_INTEREST_INCOME,
                    amountMinor = installment.interestComponentMinor,
                    note = "EMI #${installment.installmentNumber} interest settled ($sourceLabel) · $loanId"
                )
            )
        }
        return list
    }

    fun buildCoolingOffReversalPostings(
        remainingPrincipalMinor: Long,
        loanId: String
    ): List<LedgerPostingSpec> {
        if (remainingPrincipalMinor <= 0L) return emptyList()
        return listOf(
            LedgerPostingSpec(
                entryType = LedgerEntryType.COOLING_OFF_REVERSAL,
                debitAccount = ACCOUNT_BORROWER_REPAYMENT_CASH,
                creditAccount = ACCOUNT_LOAN_RECEIVABLE,
                amountMinor = remainingPrincipalMinor,
                note = "Cooling-off exit principal return (zero penalty) for loan $loanId"
            )
        )
    }

    fun auditBalance(entries: List<LedgerEntry>): LedgerAuditSummary {
        var debits = 0L
        var credits = 0L
        for (entry in entries) {
            if (entry.debitAccount.isNotBlank() && entry.creditAccount.isNotBlank() && entry.amountMinor > 0L) {
                debits += entry.amountMinor
                credits += entry.amountMinor
            }
        }
        return LedgerAuditSummary(
            totalEntries = entries.size,
            totalDebitsMinor = debits,
            totalCreditsMinor = credits,
            isBalanced = debits == credits
        )
    }
}
