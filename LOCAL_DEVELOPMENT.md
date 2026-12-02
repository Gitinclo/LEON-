# Local Development Guide

- **Last Updated:** `02/12/2026`
- **Build Tooling:** Gradle `9.3.1` | AGP `9.1.1` | Kotlin `2.4.21` | Java `21` (Target `11`)

---

## 1. Prerequisites

| Tool | Required Version | Purpose |
| :--- | :--- | :--- |
| JDK | Java `21` | Compiles Kotlin/Android sources (targets Java 11 bytecode) |
| Gradle | `9.3.1` | Builds APKs, compiles Kotlin, runs JVM & Robolectric unit tests |
| Android SDK | `compileSdk 36` (`minSdk 24`, `targetSdk 36`) | Android platform compilation & Robolectric test resources |
| Node.js + Firebase CLI | Node `20+` / `firebase-tools` | Runs local Firestore emulator for `firestore.test.js` security rule verification |

## 2. Environment Setup

1. Review `.env.example` — no live secrets or API keys are required to build or test CrestLend locally.
2. **Never create or edit `local.properties`** in cloud/container environments (`ANDROID_SDK_ROOT` is pre-configured).
3. **Never modify `debug.keystore*`, `signingConfigs` in `app/build.gradle.kts`, or `app/google-services.json`**.

## 3. Core CLI Commands

> Use `gradle` directly in this container environment (do not invoke `./gradlew`).

```bash
# 1. Compile Kotlin & verify type-safety
gradle :app:compileDebugKotlin

# 2. Run all JVM domain tests (FinancialMath, StateMachine, Underwriting, KYC, EnvelopeCrypto) + Robolectric Compose UI tests
gradle :app:testDebugUnitTest

# 3. Build Debug APK
gradle :app:assembleDebug

# 4. Run Android Lint (optional deep check)
gradle :app:lintDebug
```

## 4. Running Firestore Security Rules Tests Locally

Start the local Firestore emulator on port `8085` (configured in `firebase.json`), then run the Node.js rules suite:

```bash
firebase emulators:start --only firestore --project demo-no-project
# In a second terminal:
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## 5. Debugging Checklist

- **Firestore Permission Denied:** Inspect structured JSON logs emitted by `FirestoreErrorHandler.kt` and confirm `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))` is used everywhere.
- **BiometricPrompt on Emulator:** Enroll a virtual fingerprint or device PIN in Android Settings → Security to test hardware biometric unlock vs. fallback device credential mode.
- **Robolectric Offline Cache:** `app/build.gradle.kts` automatically points Robolectric to `/home/appuser/.m2/repository` when present for fast deterministic offline test runs.
