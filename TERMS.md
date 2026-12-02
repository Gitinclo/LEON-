# Terms of Service & Digital Lending Disclosures

- **Effective Date:** `02/12/2026`

## 1. Scope of Service

CrestLend (`loan-app`) provides digital loan estimation, borrower KYC onboarding, deterministic credit underwriting, Key Fact Statement (KFS) disclosure generation, loan lifecycle tracking, and double-entry repayment ledger management.

## 2. Transparent Pricing & Key Fact Statement (KFS)

Before any loan application is submitted, CrestLend displays an itemized Key Fact Statement computed in exact integer minor units (`Long` / `BigDecimal`):
- Principal amount requested and approved principal amount
- Nominal annual interest rate (basis points) and effective **Annual Percentage Rate (APR)** incorporating upfront processing fees
- Exact monthly Equated Monthly Installment (EMI), full amortization schedule, total interest payable, and total amount payable
- Regulatory look-up / cooling-off period (`coolingOffHours`)

## 3. Cooling-Off / Look-Up Exit Window

Disbursed loans include an explicit cooling-off window (`coolingOffHours`) during which borrowers may exit the loan by returning principal plus proportionate APR without prepayment penalty, recorded as an auditable `COOLING_OFF_REVERSAL` double-entry ledger transaction.

## 4. Borrower Obligations & Security

- Borrowers must provide accurate, truthful KYC and income information during the 4-step onboarding process.
- Borrowers are responsible for securing their Google account and device biometric/screen-lock credentials.
- Duplicate submission attempts, payment retries, and webhook deliveries are deterministically deduplicated using unique idempotency keys (`idempotency_keys`).

## 5. Additional Legal Terms

See [docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md](docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md) for EULA, regulatory disclosures, and open-source notices.
