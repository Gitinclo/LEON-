# Changelog

All notable changes to **CrestLend (`loan-app`)** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and Semantic Versioning.

---

## [1.3.0] — 2026-12-02

### Added
- **2026 Authenticated Envelope Encryption Engine (`EnvelopeCryptoEngine.kt`):** Implemented NIST SP 800-38D AES-256-GCM Versioned Envelope v1 (`[Ver:1B][KeyID:4B][Nonce:12B][CT][Tag:16B]`), RFC 5869 HKDF-SHA256 domain separation, strict AAD context binding, multi-key rotation, memory zeroization, and API 24–36 pure-Kotlin RFC 4648 Base64url codec (fixing cross-runtime Python/Node.js padding incompatibility).
- **Hardware-Backed Key Provider (`AndroidKeystoreKeyProvider.kt`):** Added Android Keystore AES-256-GCM wrapping key management with opportunistic StrongBox HSM support on API 28+, avoiding deprecated `EncryptedSharedPreferences`.
- **Cryptographic Test Suite (`EnvelopeCryptoEngineTest.kt`):** Added RFC 5869 test vector verification, wire-format assertions, key-rotation checks, confused-deputy AAD rejection, and tamper-detection tests.
- **Enterprise Fintech Documentation & GitHub Governance Suite:** Added curated root docs, structured `docs/{architecture,security,operations,qa,legal}/` specifications, filtered `.github/` issue/PR templates, and GitHub Actions CI/rules/security workflows (excluding all non-fintech templates).

## [1.2.0] — 2026-12-01

### Added
- **4-Step KYC Onboarding Wizard (`KycOnboardingWizard.kt`, `KycValidationEngine.kt`, `KycDocumentInspector.kt`):** Full identity verification, residential address capture, zero-permission SAF/Photo Picker income proof inspection with SHA-256 integrity digests, and direct Firestore persistence to `/borrower_profiles` and `/kyc_documents`.
- **Android BiometricPrompt Security Layer (`BiometricAuthManager.kt`, `BiometricGateOverlay.kt`):** Fingerprint/facial recognition and device-credential fallback gating sensitive Calculator, Loan, and Repayment actions with `ON_STOP` auto-lock.
- **Expanded Firestore Security Rules & Tests:** Added strict per-user/admin rules and null-safe `get`/`delete` guards for `/kyc_documents/{docId}` verified against local Firestore emulator (`6/6` tests passing).

## [1.1.0] — 2026-12-01

### Added
- **Core CrestLend Digital Lending MVP:** Provisioned Enterprise named Firebase Firestore database and Google Sign-In via Jetpack Credential Manager.
- **Deterministic Financial Engines:** Integer minor-unit `FinancialMathEngine`, 8-state `LoanStateMachine` (`DRAFT` through `CLOSED`/`DEFAULTED`), deterministic `UnderwritingEngine`, and balanced `DoubleEntryLedgerEngine`.
- **Idempotency & Webhook Replay Lab:** Atomic Firestore batches guarded by `idempotency_keys/{uid}_{key}` preventing duplicate applications, disbursements, repayments, and webhooks.
