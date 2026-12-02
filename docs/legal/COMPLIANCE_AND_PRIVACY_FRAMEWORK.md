# Regulatory Compliance, Privacy Frameworks, EULA & Subprocessors

- **Last Updated:** `02/12/2026`

---

## 1. Digital Lending Compliance Controls

| Requirement | CrestLend Implementation |
| :--- | :--- |
| **Key Fact Statement (KFS) & Effective APR** | Displayed transparently before application submission (`CalculatorApplyScreen`) with integer minor-unit EMI, processing fees, total interest, and Newton-Raphson effective APR. |
| **Cooling-Off / Look-Up Window** | Configurable `coolingOffHours` on every `LoanApplication`, enabling penalty-free principal reversal (`COOLING_OFF_REVERSAL`) during the statutory look-up period. |
| **Explicit Granular Consent** | Independent boolean consent flags (`consentBureauPull`, `consentKfsTerms`, `consentPrivacyPolicy`) persisted with server timestamps on `BorrowerProfile`. |
| **Zero-Permission Media / Document Selection (Google Play Policy)** | Uses Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) and Storage Access Framework (`OpenDocument`) exclusively; never requests `READ_EXTERNAL_STORAGE` or `READ_MEDIA_*`. |
| **No Dynamic Code Loading (Google Play Policy)** | All Kotlin code is compiled statically into the signed APK/AAB; no external `.dex`, `.jar`, or `.so` loading. |

## 2. GDPR & CCPA Borrower Data Rights

- **Right of Access & Portability:** Borrowers can inspect their KYC profile, attached income proof metadata, loan schedules, and complete double-entry ledger directly inside the app.
- **Right to Rectification:** Borrowers can update profile contact/address/income details through `ProfileKycOpsScreen` while retaining historical loan contract snapshots.
- **Right to Erasure (Balanced with Financial Statutory Retention):** Profile erasure requests remove optional personal metadata while preserving legally mandated anonymized accounting/AML ledger records for the statutory retention window.
- **No Sale of Personal Information:** CrestLend does not sell, rent, or share borrower PII with third-party advertising networks or data brokers.

## 3. Authorized Subprocessors

| Subprocessor | Role | Data Processed | Security Posture |
| :--- | :--- | :--- | :--- |
| **Google Cloud / Firebase Authentication** | Identity verification (Google Sign-In) | Firebase UID, verified email, OAuth ID token | SOC 2/3, ISO 27001, TLS 1.3 |
| **Google Cloud / Firebase Firestore** | Managed NoSQL database (Enterprise named DB) | Borrower profiles, KYC metadata, loans, immutable ledger, idempotency keys | Encryption at rest (Cloud KMS) & in transit (TLS 1.3), zero-trust `firestore.rules` |

## 4. End-User License Agreement (EULA) & Open-Source Notices

- Use of CrestLend is governed by [LICENSE.md](../../LICENSE.md), [TERMS.md](../../TERMS.md), and [PRIVACY.md](../../PRIVACY.md).
- Active third-party open-source libraries (AndroidX Core/Lifecycle/Activity/Biometric/Credentials, Jetpack Compose Material 3, Kotlin Coroutines, Firebase Android SDK, JUnit 4, Robolectric) are pinned in `gradle/libs.versions.toml` and licensed under Apache 2.0 / MIT / Eclipse Public License terms.
