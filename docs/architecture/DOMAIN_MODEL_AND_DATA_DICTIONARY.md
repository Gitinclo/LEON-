# Domain Model, Data Dictionary & Schema Evolution

- **Last Updated:** `02/12/2026`
- **Schema Blueprint:** `firebase-blueprint.json` | **Models:** `app/src/main/java/com/example/domain/DomainModels.kt`

---

## 1. Firestore Collections Overview

CrestLend persists all durable borrower and lending records in an Enterprise named Firebase Firestore database (`R.string.firestore_database_id`).

| Collection Path | Ownership / Mutability | Purpose |
| :--- | :--- | :--- |
| `/borrower_profiles/{userId}` | Owner read/write; Admin read/write | KYC profile, masked IDs, residential address, income/obligations, explicit regulatory consents, currency & theme preferences. |
| `/kyc_documents/{docId}` | Owner create/read/delete; Immutable updates | Income proof document metadata (`PAYSLIP`, `BANK_STATEMENT`, `TAX_RETURN`, `EMPLOYMENT_LETTER`) with client-computed SHA-256 integrity hash. |
| `/loan_applications/{loanId}` | Owner create/read/guarded update; Admin full | Loan terms in integer minor units, underwriting score/grade/reason codes, 8-state status history, and amortization installments. |
| `/ledger_entries/{entryId}` | Append-only immutable (create + read only; no update/delete) | Balanced double-entry general ledger postings grouped by `transactionGroupId`. |
| `/idempotency_keys/{uid}_{key}` | Create-once immutable (no update/delete) | Prevents duplicate applications, disbursements, repayments, cooling-off reversals, and webhook replays. |

## 2. Monetary Representation & Units

- **Currency Amounts (`*Minor`):** `Long` integer minor units (e.g., `₹1,50,000.00` = `15000000L` paise; `$2,500.00` = `250000L` cents). Supported ISO codes: `INR`, `USD`, `EUR`, `GBP`.
- **Interest & APR Rates (`*Bps`):** `Int` basis points (`100 bps = 1.00%`, e.g., `1250` = `12.50%`).
- **Amortization & APR Engine:** `FinancialMathEngine.kt` computes reducing-balance EMIs and Newton-Raphson effective APR using `BigDecimal` (`MathContext.DECIMAL128`, `RoundingMode.HALF_EVEN`), adjusting the final installment so total principal repaid equals `approvedPrincipalMinor` to the exact minor unit.

## 3. Double-Entry Ledger Chart of Accounts (`DoubleEntryLedgerEngine.kt`)

| Event (`entryType`) | Debit Account | Credit Account |
| :--- | :--- | :--- |
| `DISBURSEMENT` | `LOAN_RECEIVABLE_PRINCIPAL` | `DISBURSEMENT_SETTLEMENT_CASH` |
| `PROCESSING_FEE` | `BORROWER_FEE_RECEIVABLE` | `FEE_REVENUE_ORIGINATION` |
| `REPAYMENT_PRINCIPAL` | `REPAYMENT_CLEARING_CASH` | `LOAN_RECEIVABLE_PRINCIPAL` |
| `REPAYMENT_INTEREST` | `REPAYMENT_CLEARING_CASH` | `INTEREST_REVENUE_EARNED` |
| `COOLING_OFF_REVERSAL` | `DISBURSEMENT_SETTLEMENT_CASH` | `LOAN_RECEIVABLE_PRINCIPAL` |
| `PENALTY` | `BORROWER_PENALTY_RECEIVABLE` | `PENALTY_FEE_REVENUE` |

Every transaction group must satisfy: `SUM(debit amounts) == SUM(credit amounts)` and `amountMinor > 0`.

## 4. Schema Evolution Policy

1. **Additive Forward-Only Fields:** New fields on `BorrowerProfile` or `LoanApplication` MUST be optional with safe defaults in `DomainModels.kt` (`@IgnoreExtraProperties`) so older Android APKs never crash when deserializing newer documents.
2. **Never Mutate Applied Ledger Records:** Corrections to historical ledger postings MUST be recorded as offsetting reversal entries, never via in-place document edits or deletes.
3. **Rule & Blueprint Sync:** Every schema addition MUST update `firebase-blueprint.json`, `firestore.rules`, and `firestore.test.js` in the same pull request.
