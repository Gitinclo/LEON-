# Contributing to CrestLend

- **Last Updated:** `02/12/2026`

Thank you for contributing to CrestLend (`loan-app`). Because this repository implements financial lending math, regulated KYC workflows, and cryptographic controls, every pull request must meet strict correctness and security standards.

---

## 1. Non-Negotiable Engineering Rules

1. **Integer Minor-Unit Monetary Math:** All currency fields MUST use `Long` minor units (paise/cents) and exact `BigDecimal` arithmetic (`MathContext.DECIMAL128`, `RoundingMode.HALF_EVEN`). PRs introducing `Double` or `Float` for balances, interest, EMIs, or ledger entries will be rejected.
2. **State Machine Integrity:** Never bypass `LoanStateMachine.kt` or weaken state transition guards in `firestore.rules`.
3. **Mandatory Idempotency:** Every financial mutation (application submit, disbursement, repayment, cooling-off reversal, webhook replay) must guard against duplicate execution using `idempotency_keys/{uid}_{key}`.
4. **Zero Hardcoded Secrets & PII Minimization:** Never commit `.env`, API keys, tokens, or raw national IDs. Mask sensitive identity fields via `KycValidationEngine` and verify documents via zero-permission Android SAF/Photo Picker + SHA-256 hashing.
5. **Named Firestore Database Only:** Always access Firestore via `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`. Never call parameterless `Firebase.firestore` or `signInAnonymously()`.
6. **2026 Cryptographic Standards:** Use `EnvelopeCryptoEngine` (AES-256-GCM + HKDF-SHA256 + AAD context binding) and `AndroidKeystoreKeyProvider`. Do not add deprecated `EncryptedSharedPreferences`.

## 2. Pull Request Workflow

1. Create a focused branch from `main` (`feat/...`, `fix/...`, `sec/...`, `docs/...`).
2. Write or update JVM unit tests (`app/src/test/java/com/example/`) and Firestore rules tests (`firestore.test.js`) for any schema or logic change.
3. Run the full verification gate locally before opening a PR:
   - `gradle :app:compileDebugKotlin`
   - `gradle :app:testDebugUnitTest`
   - `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`
   - `gradle :app:assembleDebug`
4. Complete the appropriate PR checklist in `.github/PULL_REQUEST_TEMPLATE.md`.

## 3. Code Style & Accessibility

- Follow Kotlin official conventions and Material 3 Jetpack Compose guidelines.
- Keep all Compose screens modular (target `< 500` lines per file).
- Assign `Modifier.testTag("snake_case_id")` on interactive elements, enforce `>= 48.dp` touch targets, and provide meaningful `contentDescription` labels for TalkBack.
- Place user-facing copy in `app/src/main/res/values/strings.xml`.
