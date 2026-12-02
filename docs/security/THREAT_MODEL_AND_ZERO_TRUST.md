# Threat Model, Attack Surface & Zero-Trust Policy

- **Last Updated:** `02/12/2026`

---

## 1. Trust Boundaries

```text
[Untrusted Device / Network]
   │  (Google ID Token via Credential Manager + BiometricPrompt local unlock)
   ▼
[CrestLend Android Client (APK)]  ──(TLS 1.3 + Firebase Auth JWT)──▶  [Firebase Firestore]
   │  • Pure JVM domain validation                                        │  • Zero-Trust firestore.rules
   │  • SHA-256 KYC document hashing                                      │  • Per-user UID isolation
   │  • AES-256-GCM + AndroidKeyStore                                     │  • Immutable ledger & idempotency
   └─(No secrets in APK / no broad storage permissions)                   └─(Default deny on all paths)
```

## 2. STRIDE Threat Matrix & Mitigations

| Threat Category | Attack Scenario | CrestLend Mitigation |
| :--- | :--- | :--- |
| **Spoofing** | Attacker uses anonymous auth or forged UID to read another borrower's KYC or loan records. | Anonymous/email-password auth prohibited; Google Sign-In (`CredentialManager`) required; `firestore.rules` enforces `request.auth != null` and `userId == request.auth.uid` on every collection. |
| **Tampering** | Compromised client attempts to jump loan state `DRAFT → APPROVED` or edit historical ledger amounts. | `LoanStateMachine.kt` and `firestore.rules` both enforce allowed state transitions; `/ledger_entries` and `/idempotency_keys` deny all `update` and `delete` requests. |
| **Tampering (Ciphertext)** | Attacker copies an encrypted KYC token from User A's record into User B's record (confused deputy). | `EnvelopeCryptoEngine.kt` binds `header (Ver || KeyID) || uid:collection:recordId` into GCM AAD, causing immediate `SecurityException` on transplant. |
| **Repudiation** | Borrower disputes repayment, underwriting consent, or state transition history. | Explicit consent booleans on `BorrowerProfile`, append-only `statusHistory`, immutable `ledger_entries` with server timestamps (`FieldValue.serverTimestamp()`), and SHA-256 `kyc_documents` digests. |
| **Information Disclosure** | Unauthorized person picks up an unlocked phone and opens CrestLend to view loans or submit a disbursement. | `BiometricGateOverlay` + `BiometricAuthManager` gate sensitive Calculator/Loans/Repayment flows and auto-lock immediately on `Lifecycle.Event.ON_STOP`. Sensitive KYC IDs and phones are stored masked. |
| **Denial of Service / Replay** | Network jitter or malicious actor replays a disbursement or repayment webhook multiple times. | Atomic Firestore batch allocates `idempotency_keys/{uid}_{key}` (`create`-only); duplicate attempts fail deterministically without double-posting to the ledger. |
| **Elevation of Privilege** | Borrower tries to self-assign admin privileges or approve their own underwriting override. | Admin status in `firestore.rules` is strictly bound to verified admin identity claims; borrower writes cannot escalate roles or mutate protected fields. |

## 3. Zero-Trust Policy

1. **Default Deny:** `firestore.rules` ends with a catch-all `match /{document=**} { allow read, write: if false; }`.
2. **Never Trust Client Math Alone:** All monetary fields enforce strict integer (`int`) and non-negative bounds in `firestore.rules`; production backend payment rails must re-verify webhook signatures server-side.
3. **Least-Privilege Permissions:** `AndroidManifest.xml` declares only `INTERNET`, `ACCESS_NETWORK_STATE`, and `USE_BIOMETRIC`. Broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`) are permanently forbidden.
