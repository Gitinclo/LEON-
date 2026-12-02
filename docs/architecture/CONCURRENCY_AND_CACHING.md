# Concurrency Model & Caching Strategy

- **Last Updated:** `02/12/2026`

---

## 1. Android Concurrency Model (Kotlin Coroutines & Flow)

CrestLend strictly isolates UI rendering, cryptographic operations, document I/O, and network persistence across structured coroutine scopes:

| Layer | Dispatcher / Scope | Behavior & Safety Guarantees |
| :--- | :--- | :--- |
| **Compose UI** | `Dispatchers.Main.immediate` | Collects `LoanAppViewModel` `StateFlow`s via `collectAsStateWithLifecycle()` so UI updates automatically pause when backgrounded. |
| **ViewModel Actions** | `viewModelScope` | Coordinates repository calls, tracks loading/error banners, and unwraps Firestore exceptions cleanly via `FirestoreErrorHandler`. |
| **KYC Document Hashing** | `Dispatchers.IO` | `KycDocumentInspector.kt` streams SAF/Photo Picker `ContentResolver` URIs in buffered chunks to compute SHA-256 digests without blocking the UI thread or loading large files into RAM. |
| **Cryptography & Keystore** | `Dispatchers.IO` | `EnvelopeCryptoEngine.kt` and `AndroidKeystoreKeyProvider.kt` execute AEAD/HKDF/Keystore operations off the main thread. |
| **Sign-Out Cleanup** | `withContext(NonCancellable)` | `AuthManager.kt` cancels active Firestore snapshot listeners, clears credential state, and resets in-memory session/biometric state atomically even if the calling coroutine is cancelled. |

## 2. Firestore Snapshot Listener Lifecycle

- All realtime listeners (`borrower_profiles`, `kyc_documents`, `loan_applications`, `ledger_entries`) are scoped to the authenticated `uid` and attached **only after** Google Sign-In succeeds.
- Listeners are detached immediately upon sign-out or account switch to prevent stale cross-account emissions or leaked `PERMISSION_DENIED` errors.

## 3. Caching & Offline Strategy

- **Source of Truth:** Cloud Firestore Enterprise named database (`firestore.rules`-protected).
- **Local Draft State:** Multi-step KYC wizard inputs and loan calculator parameters live in `ViewModel` `StateFlow` during the active session; committed records persist directly to Firestore atomic batches.
- **No Deprecated EncryptedSharedPreferences:** Per 2026 Android security guidance, CrestLend does **not** use `androidx.security:security-crypto` (`EncryptedSharedPreferences`). Future encrypted offline draft storage will use **Jetpack Proto DataStore + Google Tink / AndroidKeystoreKeyProvider** asynchronously on `Dispatchers.IO`.
- **Idempotency Under Retries:** If connectivity drops mid-submission, retrying with the same client-generated `idempotencyKey` hits `idempotency_keys/{uid}_{key}` and prevents double disbursements or duplicate loan applications.
