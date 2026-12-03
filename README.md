# CrestLend (`loan-app`) — Android Loan Origination & Servicing Platform

- **Last Updated & Validated:** `03/12/2026`
- **Repository:** `Gitinclo/LEON-`
- **Status:** Active / Build, Lint, Unit, Robolectric & Firestore Rules Verified
- **Domain:** Global Multi-Region Digital Lending (Consumer, SMB & Mortgage | `INR`, `USD`, `EUR`, `GBP` Integer Minor Units)
- **Android Identity:** `applicationId = "com.aistudio.crestlend.kmpzqx"` | `namespace = "com.example"`

---

## AI Agent Context & FinTech Guardrails

If you are an engineer or AI coding agent working in this repository, strictly enforce these verified invariants:

1. **Monetary Math Precision (`Long` + `BigDecimal` Only):** NEVER use `Double` or `Float` for balances, principal, interest rates, fees, or EMI schedules. Store all monetary amounts as integer minor units (`Long` paise/cents, where `₹1.00 = 100L`) and rates as integer basis points (`Int`, where `1.00% = 100 bps`). Compute amortization, zero-interest (`0 bps` APR), and leap-year (`Actual/365` vs `Actual/366`) daily accrual exclusively via `java.math.BigDecimal` (`MathContext.DECIMAL128`, `RoundingMode.HALF_EVEN`).
2. **Dual-Enforced 8-State Loan Lifecycle:** Only valid transitions are permitted across `DRAFT` → `KYC_PENDING` → `UNDERWRITING` → `APPROVED` → `DISBURSED` → `ACTIVE` → `CLOSED` / `DEFAULTED`, validated in both `LoanStateMachine.kt` and `firestore.rules`. Active loans cannot enter `CLOSED` unless `remainingPrincipalMinor == 0L && unpaidFeeMinor == 0L`.
3. **Idempotent Double-Entry Ledger:** Every application submission, disbursement, repayment, cooling-off reversal, and payment webhook MUST reserve a unique `idempotency_keys/{uid}_{key}` guard inside an atomic Firestore batch before mutating balances or ledger entries. Never mutate or delete settled `/ledger_entries`; post offsetting balanced reversals (`SUM(debits) == SUM(credits)`).
4. **PII Redaction, Biometrics & 2026 Cryptography:**
   - Never log raw borrower PII (email, PAN, Aadhaar, IFSC, or JWT/OAuth tokens) to Logcat—`FirestoreErrorHandler.kt` masks emails and scrubs identity/token patterns automatically.
   - Protect sensitive Calculator, Loan, and Repayment flows with `BiometricPrompt` (`BiometricAuthManager.kt`, auto-locking on `ON_STOP`).
   - Use `EnvelopeCryptoEngine.kt` (AES-256-GCM Versioned Envelope v1 + RFC 5869 HKDF-SHA256 + strict AAD context binding) and hardware-backed `AndroidKeystoreKeyProvider.kt` (StrongBox/TEE). Never add deprecated `EncryptedSharedPreferences` or broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`).
5. **Firebase Auth, Named Database & Protected Files:**
   - Always initialize Firestore with `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`. Never call parameterless `Firebase.firestore` / `FirebaseFirestore.getInstance()`, `signInAnonymously()`, or `signInWithEmailAndPassword()`.
   - Never modify `signingConfigs` in `app/build.gradle.kts`, never edit `debug.keystore*`, and never commit `.env` or create `local.properties`.

### Verified Source of Truth
- **Financial Math & Amortization:** `app/src/main/java/com/example/domain/FinancialMathEngine.kt`
- **8-State Lifecycle & Status Tracker:** `app/src/main/java/com/example/domain/LoanStateMachine.kt`
- **Deterministic Underwriting & KYC Validation:** `app/src/main/java/com/example/domain/UnderwritingEngine.kt`, `KycValidationEngine.kt`
- **Double-Entry Ledger & 2026 Envelope Crypto:** `app/src/main/java/com/example/domain/DoubleEntryLedgerEngine.kt`, `EnvelopeCryptoEngine.kt`
- **Firestore Repository, Keystore, Auth & Biometrics:** `app/src/main/java/com/example/data/`
- **Firestore Zero-Trust Security Rules & Tests:** `firestore.rules`, `firestore.test.js`, `firebase-blueprint.json`
- **Enterprise Lending Documentation Hub (666 Cataloged Specs):** `docs/DOCUMENTATION_INDEX.md`

---

## Verified Tech Stack (`gradle/libs.versions.toml` & `gradle/wrapper/gradle-wrapper.properties`)

| Layer | Technology & Verified Pinned Version |
| :--- | :--- |
| **Language & Runtime** | Kotlin Compose Plugin `2.4.21` · Java `21` (bytecode target `11`) |
| **Build System & SDK** | Gradle `9.3.1` · Android Gradle Plugin (AGP) `9.1.1` · `compileSdk 36` (`minorApiLevel 1`), `targetSdk 36`, `minSdk 24` |
| **UI Framework** | Jetpack Compose BoM `2024.09.00` (Material 3, `material-icons-extended`) · `activity-compose 1.10.1` · `lifecycle 2.8.7` · `core-ktx 1.18.0` |
| **Backend & Persistence** | Firebase BoM `35.1.0` (`firebase-firestore`, `firebase-auth` — top-level imports only) |
| **Auth & Security** | Jetpack Credentials `1.5.0` (`credentials-play-services-auth 1.5.0`) · `googleid 1.1.1` · `androidx.biometric 1.1.0` · `AndroidKeyStore` |
| **Concurrency** | Kotlin Coroutines `1.10.2` (`kotlinx-coroutines-android`, `kotlinx-coroutines-core`, `kotlinx-coroutines-test`) |
| **Testing & Verification** | JUnit `4.13.2` · Robolectric `4.16.1` · `androidx.compose.ui:ui-test-junit4` · Node `node --test` + `@firebase/rules-unit-testing` |

---

## Repository Map

```text
LEON-/
├── app/
│   ├── build.gradle.kts                                   # App module config, SDK 36, pinned deps, protected signingConfigs
│   ├── google-services.json                               # Provisioned Firebase Android configuration
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml                        # INTERNET, ACCESS_NETWORK_STATE, USE_BIOMETRIC (zero storage perms)
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt                        # FragmentActivity root, Auth & BiometricPrompt gates, adaptive nav
│       │   │   ├── domain/
│       │   │   │   ├── DomainModels.kt                    # Enums & @Keep/@IgnoreExtraProperties Firestore models
│       │   │   │   ├── FinancialMathEngine.kt             # Long/BigDecimal EMI, 0%-APR, leap-year daily accrual engine
│       │   │   │   ├── LoanStateMachine.kt                # 8-state guard, zero-balance closure check & status tracker
│       │   │   │   ├── UnderwritingEngine.kt              # Deterministic credit scoring (0-900) & DTI policy rules
│       │   │   │   ├── KycValidationEngine.kt             # 4-step KYC identity, address, income & PII masking validator
│       │   │   │   ├── DoubleEntryLedgerEngine.kt         # Balanced debit/credit journal builder & auditor
│       │   │   │   └── EnvelopeCryptoEngine.kt            # 2026 AES-256-GCM Envelope v1 + RFC 5869 HKDF-SHA256 + AAD
│       │   │   ├── data/
│       │   │   │   ├── AuthManager.kt                     # Credential Manager Google Sign-In & NonCancellable sign-out
│       │   │   │   ├── BiometricAuthManager.kt            # Android BiometricPrompt, API 24-36 authenticators & session guard
│       │   │   │   ├── AndroidKeystoreKeyProvider.kt      # Hardware-backed AndroidKeyStore (StrongBox/TEE) KEK wrapper
│       │   │   │   ├── KycDocumentInspector.kt            # Zero-permission SAF/Photo Picker SHA-256 document inspector
│       │   │   │   ├── FirestoreErrorHandler.kt           # PII-redacted structured JSON Firestore error logger
│       │   │   │   └── FirestoreLoanRepository.kt         # Scoped listeners, atomic batches & idempotency guards
│       │   │   └── ui/
│       │   │       ├── LoanAppViewModel.kt                # StateFlow MVVM with biometric session state & error handling
│       │   │       ├── components/BiometricGateOverlay.kt # BiometricProtectedSection shield & security settings card
│       │   │       ├── components/KycOnboardingWizard.kt  # 4-step KYC form (Identity, Address, Income Proofs, Review)
│       │   │       ├── components/LoanComponents.kt       # Status chips, 8-state stepper, KFS card & schedule rows
│       │   │       ├── screens/AuthScreen.kt              # Branded Google Sign-In screen
│       │   │       ├── screens/DashboardScreen.kt         # Portfolio hero, live status lookup & loan overview
│       │   │       ├── screens/CalculatorApplyScreen.kt   # Real-time EMI/APR calculator & idempotent submit
│       │   │       ├── screens/LoansAndLedgerScreen.kt    # Loan detail lifecycle controls & double-entry ledger
│       │   │       ├── screens/ProfileKycOpsScreen.kt     # KYC onboarding, consents, themes & webhook replay lab
│       │   │       └── theme/{Color,Theme,Type}.kt        # 3 Material 3 presets + bundled Google Fonts
│       │   └── res/
│       │       ├── font/                                  # space_grotesk.ttf, plus_jakarta_sans.ttf, jetbrains_mono.ttf
│       │       ├── drawable/                              # Adaptive launcher layers & CrestLend hero artwork
│       │       ├── mipmap-*/                              # Custom adaptive & raster PNG launcher icons
│       │       └── values/{strings,themes,firebase_applet_config}.xml
│       └── test/java/com/example/
│           ├── FintechCoreUnitTest.kt                     # Minor-unit math, 0%-APR, leap-year, closure, KYC, PII redaction
│           ├── EnvelopeCryptoEngineTest.kt                # RFC 5869 HKDF vectors, AES-256-GCM wire layout, AAD & rotation
│           ├── ExampleRobolectricTest.kt                  # Robolectric Compose CUJ tests for calculator & resources
│           └── ExampleUnitTest.kt                         # Baseline JVM unit test
├── docs/                                                  # 666 cataloged enterprise & multi-region lending specifications
│   ├── DOCUMENTATION_INDEX.md                             # Master index across all pillars & 25 specialized lending domains
│   ├── catalog/                                           # documentation_catalog.json & documentation_catalog.csv
│   ├── governance/                                        # Vision, principles, onboarding, glossary, FAQ & release governance
│   ├── lending/                                           # Underwriting, amortization/fees, KYC/AML, bureau & servicing specs
│   ├── architecture/                                      # State machine, domain model, concurrency, API & tech debt specs
│   ├── security/                                          # 2026 Cryptography/E2EE spec, threat model, RBAC & audit/retention
│   ├── sre/                                               # SRE runbooks, DR, SLOs, monitoring, backups & key rotation
│   ├── operations/                                        # Incident runbooks, DR/SLOs, release rollout & 20 lending ops SOPs
│   ├── qa/                                                # Test strategy, math invariants, API 24-36 matrix & UAT checklist
│   ├── legal/                                             # Regulatory compliance, GDPR/CCPA, Play Policy & subprocessors
│   ├── adr/                                               # Architecture Decision Records (ADR-0001 & template)
│   ├── rfcs/                                              # Engineering RFC template
│   └── {origination,kyc,underwriting,bureaus,risk_fraud,products,pricing,amortization,contracts,disbursement,servicing,payments,delinquency,collections,restructuring,collateral,escrow,accounting,compliance,borrower_ux,partners,capital_markets,analytics,engineering}/ # 25 lending domains (500 specs)
├── scripts/
│   └── generate_lending_docs.mjs                          # Non-destructive documentation generator, catalog exporter & verifier
├── .github/                                               # Filtered fintech issue/PR templates & CI/security workflows
│   ├── CODE_OF_CONDUCT_ENFORCEMENT.md                     # Community enforcement tiers
│   ├── ISSUE_TEMPLATE/                                    # Bug, feature, security, incident, perf, tech debt, docs & release
│   ├── PULL_REQUEST_TEMPLATE.md                           # Default fintech PR verification checklist
│   ├── PULL_REQUEST_TEMPLATE/                             # Architecture, breaking-change & hotfix PR checklists
│   └── workflows/                                         # android-ci.yml, firestore-rules-ci.yml, security-audit.yml
├── ARCHITECTURE.md                                        # Root system architecture overview
├── LOCAL_DEVELOPMENT.md                                   # Local JDK/Gradle/Firestore emulator setup guide
├── CONTRIBUTING.md                                        # Fintech coding standards & PR verification rules
├── CHANGELOG.md                                           # Semantic release changelog
├── SECURITY.md                                            # Vulnerability disclosure policy & 2026 security controls
├── GOVERNANCE.md                                          # Maintainer roles & fintech approval gates
├── ROADMAP.md                                             # Completed milestones & 2027 PQC/E2EE roadmap
├── SUPPORT.md                                             # Issue routing & support channels
├── CODE_OF_CONDUCT.md                                     # Community standards
├── PRIVACY.md                                             # Borrower privacy & PII minimization policy
├── TERMS.md                                               # Digital lending terms, KFS & cooling-off disclosures
├── LICENSE.md                                             # MIT license & open-source attribution
├── gradle/
│   ├── libs.versions.toml                                 # Centralized pinned Version Catalog
│   └── wrapper/gradle-wrapper.properties                  # Gradle 9.3.1 distribution configuration
├── build.gradle.kts                                       # Root Gradle plugin declarations
├── settings.gradle.kts                                    # Root project name ("CrestLend") & module include
├── firebase.json                                          # Local Firestore emulator configuration (port 8085)
├── firebase-blueprint.json                                # Firestore entity & collection schema blueprint
├── firestore.rules                                        # Zero-trust per-user/admin rules, state & immutability guards
├── firestore.test.js                                      # Node + @firebase/rules-unit-testing rules verification suite
├── metadata.json                                          # AI Studio platform identity metadata
└── .env.example                                           # Dummy secret placeholder template (no live secrets)
```

---

## Quickstart & Validated Commands (`03/12/2026`)

> **Environment Note:** Invoke `gradle` directly in this cloud container environment (do **not** use `./gradlew`, and do **not** create `local.properties`).

| Validation / Build Task | Exact Verified Command |
| :--- | :--- |
| **Kotlin Type-Check / Compile** | `gradle :app:compileDebugKotlin` |
| **Android Lint & Static Checks** | `gradle :app:lintDebug` |
| **JVM Financial, Crypto & Robolectric UI Tests** | `gradle :app:testDebugUnitTest` |
| **Firestore Security Rules (Emulator)** | `firebase emulators:exec --only firestore --project demo-no-project 'FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js'` |
| **Documentation Catalog & Zero-Game Check** | `node scripts/generate_lending_docs.mjs --verify` |
| **Build Debug APK** | `gradle :app:assembleDebug` |

---

## Configuration & Secrets

> **Secret Safety:** Manage any sensitive credentials exclusively via the **AI Studio Secrets panel** / CI secret stores (mirrored as dummy placeholders in `.env.example`). Never commit `.env`, live API keys, or `local.properties`.

| File / Key | Required | Description | Example / Dummy Format |
| :--- | :--- | :--- | :--- |
| `app/google-services.json` | Yes | Provisioned Firebase Android config for Auth & Firestore | Standard Firebase JSON |
| `app/src/main/res/values/firebase_applet_config.xml` | Yes | Provisioned named Firestore database ID (`firestore_database_id`) and Web Client ID | XML string resources |
| `AndroidKeystoreKeyProvider` alias | Built-in | Hardware-backed `AndroidKeyStore` AES-256-GCM wrapping key alias (StrongBox preferred) | `crestlend_kek_aes256_gcm_v1` |
| `FIRESTORE_EMULATOR_HOST` | Tests only | Local Firestore emulator host/port for `node --test firestore.test.js` | `127.0.0.1:8085` |
| `GEMINI_API_KEY` (`.env.example`) | No (commented) | Optional template placeholder unused by CrestLend | `MY_GEMINI_API_KEY` |
| `KEYSTORE_PATH` / `STORE_PASSWORD` / `KEY_PASSWORD` | Release CI only | Upload keystore signing variables consumed by `app/build.gradle.kts` `release` config | `/path/to/upload-key.jks`, `dummy_password` |
