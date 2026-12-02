## Summary
Describe what this PR changes and why.

## Related Issues
Closes #

## Financial & Security Verification Checklist
- [ ] **Minor-Unit Currency Math:** All currency fields use `Long` minor units and `BigDecimal` (zero `Float`/`Double` monetary math).
- [ ] **State Machine & Firestore Rules:** State transitions respect `LoanStateMachine.kt` and `firestore.rules`; `firestore.test.js` passes.
- [ ] **Idempotency:** Any new/modified financial write enforces `idempotency_keys/{uid}_{key}`.
- [ ] **Security & Privacy:** Zero hardcoded secrets, zero raw unmasked KYC IDs, zero broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`), zero deprecated `EncryptedSharedPreferences`.
- [ ] **Cryptography (if applicable):** Uses `EnvelopeCryptoEngine` (AES-256-GCM + HKDF-SHA256 + AAD binding) / `AndroidKeystoreKeyProvider`.
- [ ] **Accessibility & Compose:** Touch targets `>= 48.dp`, `contentDescription` set, `Modifier.testTag` assigned.

## Validation Commands Executed
- [ ] `gradle :app:compileDebugKotlin`
- [ ] `gradle :app:testDebugUnitTest`
- [ ] `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`
- [ ] `gradle :app:assembleDebug`
