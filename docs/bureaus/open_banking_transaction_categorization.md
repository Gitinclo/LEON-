# Open Banking Transaction Categorization

- **Document ID:** `LEND-0239`
- **Last Updated:** `02/12/2026`
- **Category:** Specialized Lending Domains (500-Spec Suite)
- **Domain:** 4. Credit Bureau & Alternative Data
- **Owner:** Credit Data & Bureau Integrations
- **Implementation Status:** `ENTERPRISE_BLUEPRINT`
- **Product Scope:** CONSUMER, SMB, MORTGAGE
- **Jurisdictions:** IN (TransUnion CIBIL/CRIF/Experian), US (FCRA/Metro 2), EU (Credit Registries), UK (Experian/Equifax/TransUnion)

---

## 1. Purpose & Scope

This specification defines the authoritative design, financial controls, and operational standards for **Open Banking Transaction Categorization** within **CrestLend (`loan-app`)**.

- **Current State:** Enterprise architecture & policy specification defining target multi-region production behavior for CrestLend expansion.
- **Domain Focus:** Soft/hard pull orchestration, tradeline parsing, Metro 2/CIBIL furnishing, open banking signals, and dispute handling.
- **Primary Codebase & Policy References:** `docs/lending/CREDIT_BUREAU_INTEGRATION.md, BorrowerProfile.consentBureauPull`

## 2. CrestLend Non-Negotiable Fintech Invariants

- Zero bureau pulls permitted without recorded `consentBureauPull == true` and permissible purpose.
- Live bureau APIs (CIBIL/Equifax/Experian) MUST run server-side with mTLS and secret-managed credentials—never in APK.
- Raw bureau reports encrypted via AES-256-GCM Envelope v1 with `uid:cir:loanId` AAD binding.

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
