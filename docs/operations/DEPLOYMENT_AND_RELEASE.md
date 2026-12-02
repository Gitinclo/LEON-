# Deployment Validation, Zero-Downtime Rollout & Rollback Procedures

- **Last Updated:** `02/12/2026`

---

## 1. Pre-Release Validation Gate (Zero-Error Requirement)

Before tagging or publishing any CrestLend release, execute and verify every check from a clean working tree:

1. **Kotlin Compilation:** `gradle :app:compileDebugKotlin` → exit code `0`.
2. **JVM & Robolectric Test Suite:** `gradle :app:testDebugUnitTest` → 100% pass (FinancialMath, LoanStateMachine, Underwriting, KYC, DoubleEntryLedger, EnvelopeCrypto, Compose CUJ tests).
3. **Firestore Security Rules Verification:** `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` → 100% pass.
4. **APK / Bundle Build:** `gradle :app:assembleDebug` (and signed `bundleRelease` in CI with protected keystore env vars).
5. **Security & Hygiene Scan:** Confirm zero hardcoded secrets, zero `Float`/`Double` currency fields, zero `signInAnonymously()` calls, and zero broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`) in `AndroidManifest.xml`.

## 2. Zero-Downtime Schema & Rules Rollout Order

To prevent breaking older installed Android clients during phased Google Play rollouts:

1. **Step 1 (Expand Rules & Blueprint):** Deploy additive, backward-compatible `firestore.rules` updates first (accepting both old and new optional fields).
2. **Step 2 (Staged Android Rollout):** Roll out the new Android AAB via Google Play staged percentages (`5% → 25% → 50% → 100%`) while monitoring Crashlytics and Firestore error rates.
3. **Step 3 (Contract / Enforce):** Only tighten rules to require new fields after older app versions fall below active traffic thresholds.

## 3. Rollback Procedures

- **Android Release Rollback:** Halt staged rollout in Google Play Console immediately; publish a hotfix with an incremented `versionCode` (never downgrade `versionCode`).
- **Firestore Rules Rollback:** Re-deploy the last known-good `firestore.rules` commit after confirming `firestore.test.js` passes cleanly. Never relax per-user ownership or immutable ledger constraints during an emergency rollback.
