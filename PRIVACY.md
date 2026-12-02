# Privacy Policy (CrestLend)

- **Effective Date:** `02/12/2026`

## 1. Data Minimization & Purpose Limitation

CrestLend collects only the minimum borrower data strictly required to evaluate creditworthiness, comply with Know Your Customer (KYC) verification, generate Key Fact Statement (KFS) disclosures, and maintain an auditable repayment ledger:

- **Account Identity:** Google Sign-In UID, verified email address, and display name via Jetpack Credential Manager.
- **KYC & Income Profile:** Legal name, date of birth, masked government ID reference (`kycIdMasked` — only masked digits are persisted, never raw unmasked ID strings), masked mobile number, residential address, employment classification, and monthly income/obligations in integer minor units.
- **Income Proof Metadata:** Document type, sanitized filename, MIME type, file size (max 10 MB), reference period, and client-computed **SHA-256 integrity digest** via Android zero-permission SAF (`OpenDocument`) and Photo Picker (`PickVisualMedia`). CrestLend **never** requests `READ_EXTERNAL_STORAGE` or `READ_MEDIA_*` permissions.
- **Explicit Consents:** Separate opt-in flags for credit underwriting checks (`consentBureauPull`), Key Fact Statement disclosures (`consentKfsTerms`), and privacy policy acknowledgment (`consentPrivacyPolicy`).

## 2. Storage, Encryption & Access Control

- All borrower records are persisted in an isolated Enterprise Firebase Firestore database protected by strict per-user ownership and admin-scoped `firestore.rules`.
- Data in transit is protected by TLS 1.3; data at rest is encrypted by Google Cloud KMS and application-layer AES-256-GCM Versioned Envelopes (`EnvelopeCryptoEngine.kt`) with hardware-backed `AndroidKeyStore` wrapping keys.
- Local sensitive screens are protected by Android `BiometricPrompt` with automatic re-lock when the app moves to the background (`ON_STOP`).

## 3. Borrower Rights (GDPR / CCPA Alignment)

Borrowers may request access, correction, portability, or deletion of personal profile data subject to statutory financial-ledger and anti-money-laundering (AML) retention obligations. See [docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md](docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md) and [docs/security/DATA_CLASSIFICATION_AND_AUDIT.md](docs/security/DATA_CLASSIFICATION_AND_AUDIT.md) for retention schedules and subprocessors.
