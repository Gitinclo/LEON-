# CrestLend (`loan-app`) — Android Digital Lending Application

- **Last Updated:** `01/12/2026`
- **Platform:** Android (Kotlin + Jetpack Compose + Material 3)
- **Gradle:** `9.3.1` | **AGP:** `9.1.1` | **Kotlin Plugin:** `2.4.21` | **JVM:** Java `21` (Target `11`)
- **Android SDK:** `compileSdk 36` (minor API level 1), `targetSdk 36`, `minSdk 24`
- **Backend & Persistence:** Firebase Firestore (Enterprise named database) + Firebase Auth (Google Sign-In via Jetpack Credential Manager)

---

## Project Architecture Map

```text
.
├── app/
│   ├── build.gradle.kts                                   # App build config, applicationId, dependencies
│   ├── google-services.json                               # Provisioned Firebase Android config
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml                        # Network & USE_BIOMETRIC permissions, MainActivity
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt                        # FragmentActivity root, Auth & BiometricPrompt gates, adaptive nav
│       │   │   ├── domain/
│       │   │   │   ├── DomainModels.kt                    # Enums & @Keep/@IgnoreExtraProperties Firestore models
│       │   │   │   ├── FinancialMathEngine.kt             # Integer minor-unit Long & BigDecimal EMI/APR engine
│       │   │   │   ├── LoanStateMachine.kt                # 8-state transition guard & status tracking service
│       │   │   │   ├── UnderwritingEngine.kt              # Deterministic credit scoring & DTI policy rules
│       │   │   │   ├── KycValidationEngine.kt             # Multi-step KYC identity, address, income & PII masking validator
│       │   │   │   └── DoubleEntryLedgerEngine.kt         # Balanced debit/credit journal builder & auditor
│       │   │   ├── data/
│       │   │   │   ├── AuthManager.kt                     # Credential Manager Google Sign-In & NonCancellable sign-out
│       │   │   │   ├── BiometricAuthManager.kt            # Android BiometricPrompt, API-safe authenticators & session guard
│       │   │   │   ├── KycDocumentInspector.kt            # Zero-permission SAF/Photo Picker SHA-256 document inspector
│       │   │   │   ├── FirestoreErrorHandler.kt           # Structured JSON Firestore error logger
│       │   │   │   └── FirestoreLoanRepository.kt         # Scoped listeners, atomic batches, idempotency guards
│       │   │   └── ui/
│       │   │       ├── LoanAppViewModel.kt                # StateFlow MVVM with biometric session state & Flow error unwrapping
│       │   │       ├── components/BiometricGateOverlay.kt # BiometricProtectedSection shield & security settings card
│       │   │       ├── components/KycOnboardingWizard.kt  # 4-step KYC form (Identity, Address, Income Proofs, Review)
│       │   │       ├── components/LoanComponents.kt       # Status chips, 8-state stepper, KFS card, schedule rows
│       │   │       ├── screens/AuthScreen.kt              # Branded Google Sign-In screen
│       │   │       ├── screens/DashboardScreen.kt         # Portfolio hero, live status lookup, loan overview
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
│           ├── FintechCoreUnitTest.kt                     # Minor-unit EMI, state transitions, underwriting & ledger tests
│           ├── ExampleRobolectricTest.kt                  # Robolectric Compose CUJ tests for calculator & resources
│           └── ExampleUnitTest.kt                         # Baseline JVM unit test
├── gradle/
│   ├── libs.versions.toml                                 # Version catalog (pinned compatible dependency set)
│   └── wrapper/gradle-wrapper.properties                  # Gradle 9.3.1 distribution config
├── build.gradle.kts                                       # Root Gradle plugin declarations
├── settings.gradle.kts                                    # Root project name ("CrestLend") & module include
├── firebase.json                                          # Single-database Firestore emulator config (port 8085)
├── firebase-blueprint.json                                # Firestore entity & collection IR blueprint
├── firestore.rules                                        # Zero-trust security rules (owner/admin/state/schema)
├── firestore.test.js                                      # Node + @firebase/rules-unit-testing rules verification suite
├── metadata.json                                          # AI Studio platform identity metadata
└── .env.example                                           # Dummy secret placeholder template (no live secrets)
```

---

## Tech Stack & Agent Coding Constraints

### Verified Dependency Versions (`gradle/libs.versions.toml`)
- **Android Gradle Plugin (AGP):** `9.1.1` | **Gradle:** `9.3.1` | **Kotlin Compose Plugin:** `2.4.21`
- **Jetpack Compose BoM:** `2024.09.00` (`material3`, `ui`, `material-icons-extended`)
- **AndroidX Lifecycle / Activity / Core:** `lifecycle 2.8.7`, `activity-compose 1.10.1`, `core-ktx 1.18.0`
- **Firebase BoM:** `35.1.0` (`firebase-firestore`, `firebase-auth` — top-level imports only, no `.ktx`)
- **Authentication & Biometrics:** `androidx-credentials 1.5.0`, `credentials-play-services-auth 1.5.0`, `googleid 1.1.1`, `androidx-biometric 1.1.0`
- **Coroutines:** `1.10.2` (`kotlinx-coroutines-android`, `kotlinx-coroutines-core`, `kotlinx-coroutines-test`)
- **Testing:** `junit 4.13.2`, `robolectric 4.16.1`, `androidx.compose.ui:ui-test-junit4`

### Strict Coding & Compliance Rules
1. **Integer Minor-Unit Currency Only:** All monetary amounts are stored as `Long` minor units (paise/cents) and calculated with `BigDecimal` (`MathContext.DECIMAL128`, `RoundingMode.HALF_EVEN`). Never use `Double` or `Float` for balances, EMIs, interest, or ledger postings.
2. **Explicit 8-State Lifecycle:** Loan states are strictly `DRAFT`, `KYC_PENDING`, `UNDERWRITING`, `APPROVED`, `DISBURSED`, `ACTIVE`, `CLOSED`, `DEFAULTED`, validated in both `LoanStateMachine.kt` and `firestore.rules`.
3. **Mandatory Idempotency:** Loan applications, disbursements, repayments, cooling-off exits, and payment webhooks enforce unique `idempotency_keys/{uid}_{key}` guards before mutating balances or ledger entries.
4. **Firebase Auth & Named Database:** Always initialize Firestore with `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`. Never call parameterless `Firebase.firestore` / `FirebaseFirestore.getInstance()`, `signInAnonymously()`, or `signInWithEmailAndPassword()`.
5. **Protected Files:** Never modify `signingConfigs` in `app/build.gradle.kts`, never edit `debug.keystore*`, and never commit `.env` or `local.properties`.

---

## Zero-Friction Setup & CLI Commands

> Note: Use `gradle` directly in this container environment (do not use `./gradlew`).

| Action | Command |
| :--- | :--- |
| **Install / Resolve Dependencies** | `gradle :app:dependencies` (resolved automatically on compile/build) |
| **Kotlin Type-Check / Compile** | `gradle :app:compileDebugKotlin` |
| **Unit & Robolectric Tests** | `gradle :app:testDebugUnitTest` |
| **Firestore Security Rules Tests** | `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` |
| **Production / Debug APK Build** | `gradle :app:assembleDebug` |
| **Android Lint** | `gradle :app:lintDebug` |

---

## Environment Variables

| Variable | Required | Description | Example / Dummy Format |
| :--- | :--- | :--- | :--- |
| `GEMINI_API_KEY` | No (commented) | Optional template placeholder in `.env.example` (unused by CrestLend; keep commented unless enabling Gemini API). | `MY_GEMINI_API_KEY` |
| `FIRESTORE_EMULATOR_HOST` | Tests only | Host and port for local Firestore rules emulator during `node --test firestore.test.js`. | `127.0.0.1:8085` |
| `KEYSTORE_PATH` | Release CI only | Optional upload keystore path used by `app/build.gradle.kts` release signing config. | `/path/to/upload-key.jks` |
| `STORE_PASSWORD` | Release CI only | Keystore password injected by CI for release signing. | `dummy_store_password` |
| `KEY_PASSWORD` | Release CI only | Key password injected by CI for release signing. | `dummy_key_password` |
