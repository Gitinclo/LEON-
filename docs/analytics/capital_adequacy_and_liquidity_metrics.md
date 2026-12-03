# Capital Adequacy And Liquidity Metrics

- **Document ID:** `LEND-0637`
- **Last Updated:** `02/12/2026`
- **Category:** Specialized Lending Domains (500-Spec Suite)
- **Domain:** 24. Portfolio Analytics, Reporting & Stress Testing
- **Owner:** Risk Analytics & Data Engineering
- **Implementation Status:** `ENTERPRISE_BLUEPRINT`
- **Product Scope:** CONSUMER, SMB, MORTGAGE
- **Jurisdictions:** GLOBAL (IN, US, EU, UK)

---

## 1. Purpose & Scope

This specification defines the authoritative design, financial controls, and operational standards for **Capital Adequacy And Liquidity Metrics** within **CrestLend (`loan-app`)**.

- **Current State:** Enterprise architecture & policy specification defining target multi-region production behavior for CrestLend expansion.
- **Domain Focus:** Vintage performance, NCL/charge-off KPIs, yield/NIM, stress testing, warehouse marts, and model backtesting.
- **Primary Codebase & Policy References:** `FinancialMathEngine.kt, UnderwritingEngine.kt`

## 2. CrestLend Non-Negotiable Fintech Invariants

- Analytical marts strip or hash direct PII (`kycIdMasked`, UID pseudonyms) before ad-hoc querying.
- Vintage loss curves, NIM, and stress scenarios aggregate exact minor-unit ledger postings without float drift.

## 3. Multi-Product & Multi-Region Specification Matrix

| Dimension | Specification & Control Requirement |
| :--- | :--- |
| **Consumer Lending (Personal, Auto, Micro-Credit, BNPL)** | Enforces integer minor-unit (`Long`/`BigDecimal`) calculations, upfront Key Fact Statement (KFS) / APR transparency, explicit consents, and deterministic state transitions. |
| **SMB & Commercial Lending (Working Capital, Invoice, LOC)** | Extends borrower onboarding with KYB/UBO verification, cash-flow underwriting checks, concentration risk limits, and maker-checker approval matrices. |
| **Secured & Mortgage Lending** | Incorporates LTV haircuts, collateral valuation/lien perfection tracking, escrow accounting separation, and statutory payoff/lien-release rules. |
| **India (RBI Digital Lending / CIBIL / PAN / NACH)** | Requires explicit `consentBureauPull`, KFS + effective APR disclosure, penalty-free `coolingOffHours` exit, masked PAN storage, and server-mediated CIBIL integration. |
| **United States (TILA / ECOA / FCRA / FDCPA / CFPB)** | Enforces Reg Z APR disclosures, Reg B adverse-action `reasonCodes`, FCRA permissible purpose, FDCPA contact limits, and NACHA/ACH idempotent settlement. |
| **EU & UK (GDPR / SEPA / IFRS 9 / FCA / BACS)** | Enforces data minimization, borrower privacy rights, SEPA/BACS direct debit reconciliation, and IFRS 9 expected credit loss (ECL) alignment. |

## 4. Controls, Verification & Auditability

1. **Data Integrity & Precision:** Monetary values use `Long` minor units; rates use `Int` basis points; ledger postings require `SUM(debits) == SUM(credits)`.
2. **Security & Cryptography (2026 Standard):** Protect sensitive payloads with `EnvelopeCryptoEngine` (AES-256-GCM Versioned Envelope v1 + RFC 5869 HKDF-SHA256 + AAD context binding), hardware-backed `AndroidKeystoreKeyProvider`, and `BiometricPrompt` session guards.
3. **Idempotency & Replay Safety:** All state-mutating financial workflows reserve unique `idempotency_keys/{uid}_{key}` guards inside atomic transactions.
4. **Verification Gate:** Changes impacting this specification must keep `gradle :app:compileDebugKotlin`, `gradle :app:testDebugUnitTest`, `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`, and `gradle :app:assembleDebug` green.

## 5. Related Specifications

- [Master Documentation Index](../DOCUMENTATION_INDEX.md)
- [Root System Architecture](../../ARCHITECTURE.md)
- [2026 Cryptography & E2EE Specification](../security/CRYPTOGRAPHY_SPEC.md)
- [Loan Lifecycle State Machine](../architecture/STATE_MACHINE.md)
