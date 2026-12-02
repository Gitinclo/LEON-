# Android Compatibility Matrix, Accessibility QA & UAT Checklist

- **Last Updated:** `02/12/2026`

---

## 1. Android Platform Compatibility Matrix

| Android API Range | Android Version | Auth & Biometrics | Cryptography & Keystore | Document Picker |
| :--- | :--- | :--- | :--- | :--- |
| **API 33–36** (`targetSdk 36`) | Android 13–16 | Credential Manager + `BIOMETRIC_STRONG \| DEVICE_CREDENTIAL` | `AndroidKeyStore` (StrongBox preferred) + `EnvelopeCryptoEngine` | Android Photo Picker (`PickVisualMedia`) + SAF (`OpenDocument`) |
| **API 30–32** | Android 11–12L | Credential Manager + `BIOMETRIC_STRONG \| DEVICE_CREDENTIAL` | `AndroidKeyStore` (StrongBox preferred) + `EnvelopeCryptoEngine` | Backported Photo Picker + SAF |
| **API 28–29** | Android 9–10 | Credential Manager + `BIOMETRIC_WEAK \| DEVICE_CREDENTIAL` | `AndroidKeyStore` (StrongBox with TEE fallback) + `EnvelopeCryptoEngine` | SAF (`OpenDocument`) |
| **API 24–27** (`minSdk 24`) | Android 7.0–8.1 | Credential Manager + `BIOMETRIC_WEAK` (negative button fallback) | `AndroidKeyStore` (TEE) + pure-Kotlin RFC 4648 Base64url codec | SAF (`OpenDocument`) |

## 2. Accessibility QA Standards (Material 3 & TalkBack)

- **Touch Target Minimum:** All interactive buttons, chips, switches, and navigation items meet `>= 48.dp × 48.dp`.
- **Screen Reader Semantics:** Every non-decorative `Icon`, `Image`, and `IconButton` defines a meaningful `contentDescription`.
- **Dynamic Font Scaling:** Typography uses `sp` units and responsive `Column`/`Row` layouts without fixed pixel heights so text stays readable up to `200%` system font scale.
- **Color Contrast:** All three Material 3 theme presets (`EMERALD_SLATE`, `MIDNIGHT_TEAL`, `ROYAL_COBALT`) maintain WCAG AA contrast ratios for primary text, status chips, and KFS figures.
- **UI Testability:** Primary interactive controls carry unique `Modifier.testTag("snake_case")` identifiers.

## 3. UAT (User Acceptance Testing) & Bug Triage Checklist

- [ ] Sign in with Google via Credential Manager; verify unauthenticated state hides all borrower data.
- [ ] Complete all 4 steps of the KYC Onboarding Wizard (Identity, Address, Income Proof SHA-256 attachment, Consent Review) and verify persistence across app restart.
- [ ] Calculate loan terms in `CalculatorApplyScreen`, inspect Key Fact Statement (APR, EMI, total interest, cooling-off window), and submit with biometric confirmation.
- [ ] Advance loan lifecycle through `UNDERWRITING → APPROVED → DISBURSED → ACTIVE → CLOSED`, verify invalid state jumps are blocked, and confirm double-entry ledger entries balance.
- [ ] Background app (`ON_STOP`) and resume; verify biometric lock overlay re-engages automatically.
- [ ] Trigger duplicate webhook replay in Ops Lab and verify idempotency guard blocks double-crediting.
