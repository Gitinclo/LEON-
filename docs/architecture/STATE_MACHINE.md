# Loan Lifecycle State Machine Specification

- **Last Updated:** `02/12/2026`
- **Source of Truth:** `app/src/main/java/com/example/domain/LoanStateMachine.kt` and `firestore.rules`

---

## 1. Explicit 8-State Lifecycle Model

```text
  ┌───────┐      ┌─────────────┐      ┌──────────────┐      ┌──────────┐
  │ DRAFT │─────▶│ KYC_PENDING │─────▶│ UNDERWRITING │─────▶│ APPROVED │
  └───┬───┘      └──────┬──────┘      └──────┬───────┘      └────┬─────┘
      │                 │                    │                   │
      │                 │ (cancelled)        │ (declined)        ▼
      │                 └────────────────────┴──────────┐   ┌───────────┐
      └─────────────────────────────────────────────────┼──▶│  CLOSED   │◀──┐
                                                        │   └─────▲─────┘   │
                                                        │         │         │
                                              ┌─────────┴──┐      │   (paid /
                                              │  DISBURSED │──────┘   cooling
                                              └─────┬──────┘           off)
                                                    ▼
                                              ┌───────────┐     ┌───────────┐
                                              │  ACTIVE   │────▶│ DEFAULTED │
                                              └─────┬─────┘     └─────┬─────┘
                                                    │                 │
                                                    └─────────────────┘
                                                       (settled/recovered -> CLOSED)
```

## 2. Validated Transition Table

Every transition is strictly checked by `LoanStateMachine.validateTransition(from, to)` on the client and independently enforced server-side in `firestore.rules`:

| Current State | Allowed Next States | Trigger / Guard Conditions |
| :--- | :--- | :--- |
| `DRAFT` | `KYC_PENDING`, `UNDERWRITING`, `CLOSED` | Application saved (`DRAFT`) → submitted for KYC or underwriting (if KYC already verified), or withdrawn (`CLOSED`). |
| `KYC_PENDING` | `UNDERWRITING`, `CLOSED` | 4-step KYC wizard completed (`kycStatus == VERIFIED`), or applicant withdraws. |
| `UNDERWRITING` | `APPROVED`, `CLOSED` | `UnderwritingEngine` produces score, grade (`A`–`D` → `APPROVED`, `DECLINED` → `CLOSED`), and reason codes. |
| `APPROVED` | `DISBURSED`, `CLOSED` | Borrower biometric confirmation + atomic disbursement batch + `idempotency_keys` lock (`DISBURSEMENT`). |
| `DISBURSED` | `ACTIVE`, `CLOSED` | Repayment schedule activated (`ACTIVE`) or borrower exercises regulatory cooling-off exit (`COOLING_OFF_REVERSAL` → `CLOSED`). |
| `ACTIVE` | `CLOSED`, `DEFAULTED` | Remaining principal reaches `0` (`CLOSED`) or delinquency crosses default threshold (`DEFAULTED`). |
| `DEFAULTED` | `CLOSED` | Recovery settlement posted to double-entry ledger (`CLOSED`). |
| `CLOSED` | *(Terminal — none)* | Terminal immutable state; no further state transitions permitted. |

## 3. Audit Trail (`statusHistory`) & Status Lookup

- Every state transition appends an immutable entry (`fromStatus`, `toStatus`, `actor`, `reason`, `timestampEpochMs`) to `LoanApplication.statusHistory`.
- Users can query live status, next valid actions, and transition timestamps via `DashboardScreen` status tracking lookup and `LoansAndLedgerScreen` detail stepper.
- Invalid jumps (e.g., `DRAFT → DISBURSED` or `CLOSED → ACTIVE`) throw `IllegalStateException` in Kotlin and return `PERMISSION_DENIED` from `firestore.rules`.
