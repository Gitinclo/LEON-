# KYC & AML Compliance Specification

- **Last Updated:** `02/12/2026`
- **Implementation:** `KycValidationEngine.kt`, `KycDocumentInspector.kt`, `KycOnboardingWizard.kt`, `firestore.rules`

---

## 1. 4-Step Borrower KYC Onboarding Pipeline

| Step | Captured Fields | Validation & Compliance Safeguards |
| :--- | :--- | :--- |
| **Step 1: Identity Verification** | Legal full name, Date of Birth (`YYYY-MM-DD`), Government ID type (`PAN`, `PASSPORT`, `DRIVERS_LICENSE`, `NATIONAL_ID`), ID number, mobile number | Enforces legal minimum age (`>= 18` years), strict regex validation per document type (e.g., Indian PAN `[A-Z]{5}[0-9]{4}[A-Z]`), and **masks raw ID & phone immediately** (`kycIdMasked`, `phoneMasked`) before Firestore persistence. |
| **Step 2: Residential Address** | `addressLine1`, optional `addressLine2`, `city`, `stateProvince`, `postalCode`, `countryCode`, `residenceType` | Country-aware postal code format validation (`IN` 6-digit PIN, `US` 5/9-digit ZIP, `GB`/`DE`/`SG`), non-empty address enforcement. |
| **Step 3: Income & Proof Documents** | `employmentType`, `employerName`, `monthlyIncomeMinor`, `monthlyObligationsMinor`, attached income proofs (`PAYSLIP`, `BANK_STATEMENT`, `TAX_RETURN`, `EMPLOYMENT_LETTER`) | Zero-permission Android SAF (`OpenDocument`) & Photo Picker (`PickVisualMedia`); enforces `<= 10 MB` cap, sanitizes filename, computes streaming **SHA-256 digest** on `Dispatchers.IO`, and persists metadata to `/kyc_documents/{docId}`. |
| **Step 4: Regulatory Consents & Review** | `consentBureauPull`, `consentKfsTerms`, `consentPrivacyPolicy` | Requires explicit opt-in acknowledgment before transitioning `kycStatus` to `VERIFIED` and unlocking `UNDERWRITING`. |

## 2. AML & Anti-Fraud Controls

- **Immutable Document Fingerprints:** Every attached income proof records its SHA-256 hash and server timestamp (`FieldValue.serverTimestamp()`), preventing post-submission tampering.
- **Velocity & Replay Protection:** Duplicate KYC/application submissions are deduplicated via `idempotency_keys/{uid}_{key}`.
- **PII Minimization:** Raw unmasked national IDs and raw PDF/image binary files are never stored in unencrypted public storage or logged in diagnostics.
- **Biometric Session Re-Verification:** Accessing loan submission, disbursement, or repayment screens requires `BiometricPrompt` verification with automatic `ON_STOP` lock.
