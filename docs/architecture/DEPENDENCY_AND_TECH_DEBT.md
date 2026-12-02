# Dependency Policy, Performance Benchmarks & Tech Debt Register

- **Last Updated:** `02/12/2026`
- **Manifest:** `gradle/libs.versions.toml` and `app/build.gradle.kts`

---

## 1. Dependency Policy

1. **Version Catalog Discipline:** All Gradle dependencies and plugins are centrally pinned in `gradle/libs.versions.toml` as a tested compatible set (AGP `9.1.1`, Gradle `9.3.1`, Kotlin `2.4.21`, Compose BoM `2024.09.00`, Firebase BoM `35.1.0`, Biometric `1.1.0`).
2. **APK Size & Attack Surface Minimization:** Unused template dependencies (Room, Retrofit, CameraX, Coil, Moshi, Accompanist, Firebase AI) remain commented out in `app/build.gradle.kts` so they do not inflate APK size or introduce unnecessary transitive CVEs.
3. **Deprecated Library Ban:**
   - **Prohibited:** `androidx.security:security-crypto` (`EncryptedSharedPreferences` / `EncryptedFile` — deprecated in 2025/2026 due to main-thread I/O jank and OEM Keystore corruption).
   - **Prohibited:** Legacy `firebase-*-ktx` artifacts (use top-level Firebase BoM `35.1.0` imports only).
   - **Prohibited:** Legacy Google Sign-In (`play-services-auth`); use Jetpack `androidx.credentials:credentials:1.5.0` + `googleid:1.1.1`.

## 2. Performance Benchmarks & Targets

| Metric | Target | Current Implementation Safeguard |
| :--- | :--- | :--- |
| **EMI & Amortization Calculation (60 months)** | `< 5 ms` | Pure JVM `BigDecimal` loop in `FinancialMathEngine.kt` with zero allocations per Compose recomposition (`remember` / `derivedStateOf`). |
| **KYC Document SHA-256 Digest (10 MB PDF)** | `< 250 ms` on `Dispatchers.IO` | 8 KiB streaming buffer in `KycDocumentInspector.kt` (bounded memory, max 10 MB file cap). |
| **Envelope Encrypt / Decrypt (1 KiB payload)** | `< 2 ms` | Hardware-accelerated ARMv8 AES-GCM via `javax.crypto.Cipher` (`AES/GCM/NoPadding`). |
| **Cold Start to Auth/Dashboard** | `< 1.5 s` | Minimal active dependencies, bundled local `.ttf` fonts (zero network font fetch). |

## 3. Technical Debt Register

| ID | Area | Current State | Planned Resolution | Priority |
| :--- | :--- | :--- | :--- | :--- |
| `TD-01` | Release Minification | `isMinifyEnabled = false` in `app/build.gradle.kts` for rapid prototype debugging | Enable R8 shrinking + verify `@Keep` ProGuard rules on all Firestore `DomainModels` before Play Store production release | Medium |
| `TD-02` | Post-Quantum E2EE Envelope v2 | `EnvelopeCryptoEngine` implements Envelope v1 (AES-256-GCM + HKDF-SHA256) for symmetric data protection | Add Envelope v2 (`0x02`) wrapping HPKE (RFC 9180) + Hybrid `X25519MLKEM768` (NIST FIPS 203) when multi-party underwriter messaging is added | Medium |
| `TD-03` | Payment Webhook Verification | Client Webhook Replay Lab validates Firestore idempotency guards | Move external payment rail webhook ingestion to a verified Cloud Function with HMAC/Ed25519 signature verification | High (pre-production) |
| `TD-04` | Encrypted Offline Draft Cache | Multi-step KYC wizard draft lives in `ViewModel` memory | Persist encrypted local drafts using Jetpack Proto DataStore + `AndroidKeystoreKeyProvider` / Tink | Low |
