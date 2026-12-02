# CrestLend System Architecture

- **Last Updated:** `02/12/2026`
- **Platform:** Android (Kotlin `2.4.21`, Jetpack Compose BoM `2024.09.00`, Material 3, `minSdk 24` – `targetSdk 36`)
- **Backend:** Firebase Firestore (Enterprise named database) + Firebase Auth (Google Sign-In via Jetpack Credential Manager)

---

## 1. High-Level System Architecture

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                       PRESENTATION LAYER (Compose)                      │
│  AuthScreen · DashboardScreen · CalculatorApplyScreen                   │
│  LoansAndLedgerScreen · ProfileKycOpsScreen · KycOnboardingWizard       │
│  BiometricGateOverlay (FragmentActivity + BiometricPrompt Guard)        │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ StateFlow / Events
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                    STATE & VIEWMODEL LAYER (MVVM)                       │
│  LoanAppViewModel (MutableStateFlow, lifecycle-aware collection,        │
│  biometric lock state, multi-step KYC draft state, webhook replay lab)  │
└──────────────┬────────────────────────────────────────┬─────────────────┘
               │ Pure Deterministic Engines             │ Cloud Repository
               ▼                                        ▼
┌────────────────────────────────────┐   ┌────────────────────────────────┐
│       DOMAIN LAYER (Pure JVM)      │   │     DATA & SECURITY LAYER      │
│  FinancialMathEngine (Long/BigDec) │   │ AuthManager (Credential Mgr)   │
│  LoanStateMachine (8-state guard)  │   │ BiometricAuthManager           │
│  UnderwritingEngine (DTI + Score)  │   │ KycDocumentInspector (SHA-256) │
│  KycValidationEngine (PII masking) │   │ AndroidKeystoreKeyProvider     │
│  DoubleEntryLedgerEngine           │   │ FirestoreLoanRepository        │
│  EnvelopeCryptoEngine (AES-256-GCM)│   │ FirestoreErrorHandler          │
└────────────────────────────────────┘   └───────────────┬────────────────┘
                                                         │ TLS 1.3 + Auth
                                                         ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                 FIREBASE CLOUD PLATFORM (Named Database)                │
│  Zero-Trust firestore.rules · borrower_profiles · kyc_documents         │
│  loan_applications · ledger_entries · idempotency_keys                  │
└─────────────────────────────────────────────────────────────────────────┘
```

## 2. Core Fintech Invariants

1. **Integer Minor-Unit Accounting:** Every currency value (principal, EMI, fees, interest, monthly income, ledger postings) is stored as a `Long` in minor units (paise/cents) and calculated using `BigDecimal` (`MathContext.DECIMAL128`, `RoundingMode.HALF_EVEN`). Floating-point types (`Float`/`Double`) are prohibited for monetary calculations.
2. **Dual-Enforced 8-State Loan Machine:** Transitions across `DRAFT`, `KYC_PENDING`, `UNDERWRITING`, `APPROVED`, `DISBURSED`, `ACTIVE`, `CLOSED`, and `DEFAULTED` are enforced in `LoanStateMachine.kt` and independently re-validated server-side by `firestore.rules`.
3. **Strict Idempotency:** Applications, disbursements, repayments, cooling-off reversals, and payment webhooks allocate deterministic `idempotency_keys/{uid}_{key}` documents inside atomic Firestore batches before mutating balances or ledger entries.
4. **Defense-in-Depth Security:** Cloud access is gated by Google Sign-In (`CredentialManager`), sensitive calculator/loan/repayment workflows are gated by Android `BiometricPrompt` with `ON_STOP` auto-lock, KYC documents are hashed client-side with SHA-256 via zero-permission Android SAF/Photo Picker, and application payloads use `EnvelopeCryptoEngine` (AES-256-GCM + HKDF-SHA256 + AAD context binding).

## 3. Documentation Map

- [Loan State Machine Specification](docs/architecture/STATE_MACHINE.md)
- [Domain Model & Data Dictionary](docs/architecture/DOMAIN_MODEL_AND_DATA_DICTIONARY.md)
- [Concurrency & Caching Strategy](docs/architecture/CONCURRENCY_AND_CACHING.md)
- [2026 Cryptography & E2EE Specification](docs/security/CRYPTOGRAPHY_SPEC.md)
- [Threat Model & Zero-Trust Policy](docs/security/THREAT_MODEL_AND_ZERO_TRUST.md)
- [Access Control, Auth & Biometrics](docs/security/ACCESS_CONTROL_AND_AUTH.md)
