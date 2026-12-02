# Project Governance & Maintainers

- **Last Updated:** `02/12/2026`

## 1. Governance Model

CrestLend (`loan-app`) follows a maintainer-led governance model designed for high-integrity financial software. Changes affecting financial math, loan state transitions, KYC validation, cryptography, or Firestore security rules require explicit technical review before merging.

## 2. Roles & Responsibilities

| Role | Scope & Authority |
| :--- | :--- |
| **Core Maintainers** | Architecture direction, release sign-off, Firestore security rule deployment, and dependency approval. |
| **Security & Compliance Reviewers** | Review changes touching `firestore.rules`, `AuthManager`, `BiometricAuthManager`, `EnvelopeCryptoEngine`, `AndroidKeystoreKeyProvider`, and `KycValidationEngine`. |
| **Contributors** | Submit issues, bug fixes, tests, UI enhancements, and documentation improvements via Pull Requests. |

## 3. Mandatory Approval Gates

1. **Financial Math & Ledger Changes:** Must include unit tests verifying integer minor-unit (`Long`/`BigDecimal`) precision and balanced double-entry debit/credit invariants.
2. **State Machine or Firestore Rules Changes:** Must update both `LoanStateMachine.kt` and `firestore.rules`, plus pass `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`.
3. **Cryptographic Changes:** Must conform to [docs/security/CRYPTOGRAPHY_SPEC.md](docs/security/CRYPTOGRAPHY_SPEC.md) (no weak KDFs, no unversioned ciphertexts, no deprecated `EncryptedSharedPreferences`, strict AAD context binding).
4. **Protected Configuration:** Changes must never alter `signingConfigs`, commit `debug.keystore` modifications, commit `.env`, or add `local.properties`.

## 4. Release & Deprecation Policy

- Releases follow Semantic Versioning (`MAJOR.MINOR.PATCH`).
- Firestore schema changes must be **forward-only and backward-compatible** so active Android clients do not break during staged rollouts.
- Cryptographic envelope versions (`0x01`, future `0x02`) must remain decryptable during active key-rotation windows until all historical records are re-wrapped.
