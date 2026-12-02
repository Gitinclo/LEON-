# Underwriting Rules & Deterministic Credit Decisioning

- **Last Updated:** `02/12/2026`
- **Source of Truth:** `app/src/main/java/com/example/domain/UnderwritingEngine.kt`

---

## 1. Decisioning Principles

CrestLend underwriting is **100% deterministic, auditable, and explainable**. Every evaluation accepts integer minor-unit financials and verified KYC signals, producing:
- `underwritingScore` (`0–900`)
- `creditGrade` (`A`, `B`, `C`, `D`, or `DECLINED`)
- `approvedPrincipalMinor` (`Long` minor units, capped by policy multipliers)
- `reasonCodes` (explicit machine-readable explanations persisted on `LoanApplication`)

## 2. Hard Eligibility & Knock-Out Rules

| Rule ID | Condition | Outcome | Reason Code |
| :--- | :--- | :--- | :--- |
| `UW-01` | `kycStatus != VERIFIED` | Hold in `KYC_PENDING` | `KYC_NOT_VERIFIED` |
| `UW-02` | `consentBureauPull != true` or `consentKfsTerms != true` | Block submission | `CONSENT_REQUIRED` |
| `UW-03` | `monthlyIncomeMinor <= 0` | Decline | `INSUFFICIENT_INCOME` |
| `UW-04` | Post-loan Debt-to-Income (DTI) ratio `> 60%` (`(monthlyObligationsMinor + emiMinor) / monthlyIncomeMinor`) | Decline or Haircut Principal | `DTI_EXCEEDS_POLICY_CAP` |
| `UW-05` | Requested principal outside product min/max bounds | Reject input | `PRINCIPAL_OUT_OF_RANGE` |

## 3. Scoring Factors & Credit Grade Mapping

| Credit Grade | Score Band | Risk Pricing / Approval Policy |
| :--- | :---: | :--- |
| **Grade A** | `760 – 900` | Prime rate tier; up to `100%` of eligible requested principal |
| **Grade B** | `680 – 759` | Standard rate tier; up to `90%` of eligible requested principal |
| **Grade C** | `600 – 679` | Risk-adjusted rate tier; capped DTI (`<= 45%`) and principal haircut |
| **Grade D** | `520 – 599` | Micro-credit / secured-limit tier with strict exposure cap |
| **DECLINED** | `< 520` | Application transitions `UNDERWRITING → CLOSED` with explicit adverse-action `reasonCodes` |

## 4. Auditability & Fairness

- Every underwriting decision records its exact `underwritingScore`, `creditGrade`, `approvedPrincipalMinor`, `reasonCodes`, and transition audit entry in `LoanApplication.statusHistory`.
- No protected demographic attributes are used as scoring features.
