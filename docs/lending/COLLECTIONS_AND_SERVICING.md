# Loan Servicing, Repayment Waterfall & Collections Policy

- **Last Updated:** `02/12/2026`
- **Source of Truth:** `DoubleEntryLedgerEngine.kt`, `LoanStateMachine.kt`, `FirestoreLoanRepository.kt`

---

## 1. Active Loan Servicing Lifecycle

1. **Disbursement (`APPROVED → DISBURSED`):**
   - Requires biometric confirmation and atomic `idempotency_keys/{uid}_{key}` reservation (`DISBURSEMENT`).
   - Posts balanced double-entry entries (`DISBURSEMENT` and `PROCESSING_FEE`) to `/ledger_entries`.
2. **Schedule Activation (`DISBURSED → ACTIVE`):**
   - Activates monthly EMI schedule with exact `remainingPrincipalMinor` and `paidInstallmentsCount = 0`.
3. **EMI Repayment Waterfall (`ACTIVE`):**
   - Each verified payment or webhook allocates funds deterministically:
     1. Accrued installment interest (`REPAYMENT_INTEREST`)
     2. Scheduled installment principal (`REPAYMENT_PRINCIPAL`)
     3. Any applicable overdue penalty (`PENALTY`, only after grace period)
   - Updates `remainingPrincipalMinor`, increments `paidInstallmentsCount`, and automatically transitions `ACTIVE → CLOSED` when `remainingPrincipalMinor == 0L`.
4. **Cooling-Off Reversal (`DISBURSED → CLOSED`):**
   - Reverses disbursed principal via `COOLING_OFF_REVERSAL` with zero prepayment penalty during `coolingOffHours`.

## 2. Delinquency & Collections Buckets

| Bucket | Days Past Due (DPD) | State | Fair Servicing Action |
| :--- | :---: | :--- | :--- |
| **Current** | `0 DPD` | `ACTIVE` | Automated pre-due reminder; standard EMI servicing |
| **SMA-0 (Grace)** | `1 – 30 DPD` | `ACTIVE` | Soft digital reminders, payment retry link, hardship check-in |
| **SMA-1 / SMA-2** | `31 – 89 DPD` | `ACTIVE` | Structured restructuring / partial repayment options; clear fee disclosure |
| **Default (NPA)** | `>= 90 DPD` | `DEFAULTED` | Formal default transition (`ACTIVE → DEFAULTED`), transparent settlement offer; upon full recovery transitions `DEFAULTED → CLOSED` |

## 3. Fair Collections & Regulatory Ethics

- Zero unauthorized contact-list scraping, zero background storage access, and zero coercive notifications (strict Google Play Personal Loan Policy compliance).
- Every repayment, reversal, and settlement posts an immutable double-entry record in `/ledger_entries` visible to the borrower in real time.
