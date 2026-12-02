# Data Classification, Retention, Audit Logging & Secrets Management

- **Last Updated:** `02/12/2026`

---

## 1. Data Classification Tiers

| Tier | Classification | Examples in CrestLend | Storage & Protection Controls |
| :--- | :--- | :--- | :--- |
| **Tier 1** | **Restricted / Cryptographic** | Android Keystore KEK, derived AES-256-GCM subkeys, Google OAuth ID tokens, release signing keystore | Hardware Keystore (`StrongBox` / TEE) or CI Secret Manager; never logged or committed to Git. |
| **Tier 2** | **Confidential Financial & KYC PII** | `borrower_profiles` (DOB, address, income, `kycIdMasked`, `phoneMasked`), `kyc_documents` (SHA-256 digests), `loan_applications` | Owner-isolated Firestore database, masked ID storage, `BiometricPrompt` gate, `EnvelopeCryptoEngine` AES-256-GCM AAD protection. |
| **Tier 3** | **Auditable Financial Ledger** | `ledger_entries`, `idempotency_keys`, `statusHistory` | Append-only immutable Firestore documents (`allow update, delete: if false`), server timestamps (`FieldValue.serverTimestamp()`). |
| **Tier 4** | **Public / Non-Sensitive** | Loan product catalogs, APR formula definitions, UI theme presets, documentation | Public repository / bundled app resources. |

## 2. Data Retention & Purge Policy

| Record Category | Minimum Retention | Rationale | Deletion Mechanics |
| :--- | :--- | :--- | :--- |
| **Active & Closed Loan Contracts + Ledger Entries** | 7 years post-closure (regulatory baseline) | Financial accounting, tax audit, and AML/KYC statutory retention | Append-only immutable; anonymize non-statutory profile metadata upon verified deletion request after retention expiry. |
| **KYC Profile & Document Metadata** | 5–7 years post-relationship end | Statutory KYC/AML verification trail | Only masked IDs and SHA-256 digests are retained; raw source files remain solely on the borrower's device. |
| **Idempotency Keys** | 90 days minimum (or lifetime of associated loan) | Prevents replay attacks and duplicate payment postings | Immutable create-once records. |
| **Diagnostic / Error Logs** | 30 days | Incident triage | Structured JSON logs (`FirestoreErrorHandler.kt`) MUST never emit raw PII, tokens, or key buffers. |

## 3. Secrets Management & Key Rotation

1. **Zero Secrets in Repository:** `.env` and `local.properties` are excluded from version control; `.env.example` contains only commented/dummy placeholders.
2. **Release Signing Secrets:** `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` are injected strictly via CI secret stores during release builds.
3. **Envelope Key Rotation:** Increment `keyId` (e.g., `1 → 2`) in `EnvelopeCryptoEngine`, keep prior subkeys in `keyRing` for decrypt-only reads, and re-encrypt active payloads before retiring old `KeyID`s. Rotate AES-256-GCM keys well before $2^{31}$ encryptions per key.
