# ADR-0001: Record Architecture Decisions & Core Fintech Guardrails

- **Date:** `2026-12-02`
- **Status:** Accepted

## Context

CrestLend (`loan-app`) is a regulated Android digital lending application managing borrower KYC profiles, amortization schedules, deterministic underwriting, 8-state loan lifecycles, double-entry financial ledgers, biometric gates, and 2026 cryptographic envelopes. Architectural choices directly affect financial accuracy, security, and regulatory compliance.

## Decision

1. We will record significant architectural decisions in `docs/adr/` using `docs/adr/TEMPLATE.md`.
2. Core non-negotiable baseline decisions locked at v1.x:
   - **Integer Minor-Unit Accounting (`Long` + `BigDecimal`):** Zero IEEE-754 float/double currency math.
   - **Dual-Enforced 8-State Loan Machine:** Validated in both `LoanStateMachine.kt` and `firestore.rules`.
   - **Firebase Firestore Named Database + Google Sign-In (`CredentialManager`):** Zero anonymous auth; zero-trust per-user/admin rules verified locally via `firestore.test.js`.
   - **2026 Cryptography:** AES-256-GCM Versioned Envelope v1 + HKDF-SHA256 + AAD binding (`EnvelopeCryptoEngine.kt`) and hardware-backed `AndroidKeystoreKeyProvider.kt` (no deprecated `EncryptedSharedPreferences`).

## Consequences

- Every structural change requires explicit rationale, migration/rollback planning, and automated verification tests before merging.
