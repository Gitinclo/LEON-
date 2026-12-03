# EVENT CATALOG

- **Document ID:** `DOC-0042`
- **Last Updated:** `02/12/2026`
- **Category:** Architecture, Data & Engineering Specs
- **Domain:** Architecture, Data & Engineering Specs
- **Owner:** Principal Mobile & Backend Architecture
- **Implementation Status:** `PARTIAL_FOUNDATION`
- **Product Scope:** ALL
- **Jurisdictions:** GLOBAL (IN, US, EU, UK)

---

## 1. Purpose & Scope

This specification defines the authoritative design, financial controls, and operational standards for **EVENT CATALOG** within **CrestLend (`loan-app`)**.

- **Current State:** Core primitives exist in CrestLend today (minor-unit math, 8-state machine, KYC wizard, Firestore rules); this document specifies enterprise expansion requirements.
- **Domain Focus:** System boundaries, Firestore data schemas, concurrency isolation, dependency pinning, and engineering blueprints.
- **Primary Codebase & Policy References:** `ARCHITECTURE.md, firebase-blueprint.json, app/src/main/java/com/example/domain/`

## 2. CrestLend Non-Negotiable Fintech Invariants

- Android MVVM + Jetpack Compose (`StateFlow` + `collectAsStateWithLifecycle`) backed by Enterprise named Firebase Firestore.
- Forward-only additive Firestore schema evolution (`@IgnoreExtraProperties`) preventing crashes on older APK versions.
- Deterministic pure-JVM financial and cryptographic engines verified via JUnit 4 and Robolectric.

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
