# Access Control, RBAC Matrix & Authentication Flows

- **Last Updated:** `02/12/2026`
- **Source of Truth:** `AuthManager.kt`, `BiometricAuthManager.kt`, `firestore.rules`

---

## 1. Authentication Flows

### A. Cloud Identity — Google Sign-In (`AuthManager.kt`)
1. `MainActivity` observes Firebase Auth state; unauthenticated sessions render `AuthScreen`.
2. Sign-in invokes Jetpack `CredentialManager` with `GetSignInWithGoogleOption` using the provisioned Web Client ID (`R.string.default_web_client_id`).
3. The returned Google ID token is exchanged via `FirebaseAuth.signInWithCredential()`.
4. Sign-out runs inside `withContext(NonCancellable)` to detach Firestore listeners, clear credential state, and lock biometric session flags cleanly.

### B. Device Biometric & Step-Up Authentication (`BiometricAuthManager.kt`)
- **API 30+:** `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` (fingerprint, Class 3 face unlock, or device PIN/pattern/password).
- **API 28–29:** `BIOMETRIC_WEAK or DEVICE_CREDENTIAL` for broad OEM compatibility.
- **API 24–27:** `BIOMETRIC_WEAK` with negative-button fallback.
- **Protected Surfaces:** Calculator/Apply tab (`BiometricProtectedSection`), Loans & Ledger tab, and per-transaction step-up verification for loan submission, disbursement, EMI repayment, and cooling-off exit.
- **Session Auto-Lock:** Moving the app to background (`Lifecycle.Event.ON_STOP`) immediately clears unlocked biometric state.

## 2. Firestore RBAC Matrix (`firestore.rules`)

| Collection | Unauthenticated | Authenticated Borrower (Owner) | Authenticated Borrower (Other UID) | Verified Admin |
| :--- | :---: | :---: | :---: | :---: |
| `/borrower_profiles/{uid}` | Deny | Read, Create, Update (schema-checked) | Deny | Read, Write |
| `/kyc_documents/{docId}` | Deny | Read, Create, Delete (owner-checked, null-safe) | Deny | Read, Delete |
| `/loan_applications/{loanId}` | Deny | Read, Create, Guarded State Update | Deny | Read, Write |
| `/ledger_entries/{entryId}` | Deny | Read, Create (balanced, `amountMinor > 0`); **No Update/Delete** | Deny | Read, Create; **No Update/Delete** |
| `/idempotency_keys/{uid}_{key}` | Deny | Read, Create (`PROCESSED`); **No Update/Delete** | Deny | Read, Create; **No Update/Delete** |
| Any Unmatched Path | Deny | Deny | Deny | Deny |
