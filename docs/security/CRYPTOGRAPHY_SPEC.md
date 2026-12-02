# 2026 Cryptography & End-to-End Encryption (E2EE) Specification

- **Last Updated:** `02/12/2026`
- **Reference Implementation:** `app/src/main/java/com/example/domain/EnvelopeCryptoEngine.kt` & `app/src/main/java/com/example/data/AndroidKeystoreKeyProvider.kt`
- **Verification Suite:** `app/src/test/java/com/example/EnvelopeCryptoEngineTest.kt`

---

## 1. 2026 Standards Audit: Symmetric AEAD vs. True End-to-End Encryption (E2EE)

A critical architectural distinction in 2026 is separating **Authenticated Encryption at Rest / Application-Layer Envelope Encryption** from **True End-to-End Encryption (E2EE)**:

| Capability | 2026 Standard | Status | Notes |
| :--- | :--- | :--- | :--- |
| **Symmetric AEAD Cipher** | **AES-256-GCM** (NIST FIPS 197 & SP 800-38D) with 96-bit CSPRNG nonce + 128-bit auth tag | **CURRENT** | Hardware-accelerated (AES-NI / ARMv8 Crypto Extensions); provides 128-bit post-quantum security against Grover's algorithm. |
| **High-Volume / Nonce-Misuse AEAD** | **XAES-256-GCM** (192-bit extended nonce) or **AES-256-GCM-SIV** (RFC 8452) | **CURRENT (High-Volume)** | Required when a single key exceeds $2^{32}$ (~4.29B) encryptions or runs on stateless/snapshotted VMs where RNG state might repeat. |
| **Key Separation & Derivation** | **HKDF-SHA256** (RFC 5869) | **CURRENT** | Derives domain-separated subkeys from root keys (`crestlend:kyc:pii:v1`, `crestlend:ledger:audit:v1`); never reuse raw master keys across contexts. |
| **Password-Based KDF** | **Argon2id** (RFC 9106 / OWASP 2026) | **CURRENT (Replaces Scrypt `n=2^14`)** | Server/desktop baseline: `64 MiB` (`memory_cost = 65536 KiB`), `t = 3`, `p = 4`, 16-byte random salt. On low-RAM Android handsets, benchmark to ~0.5–1.0s to prevent OOM. Legacy `Scrypt(n=2^14)` is **outdated**. |
| **True Multi-Party E2EE Key Exchange** | **Hybrid Post-Quantum KEM: `X25519MLKEM768`** (X25519 + NIST **FIPS 203 ML-KEM-768**) inside **HPKE (RFC 9180)** / **PQXDH** / **MLS (RFC 9420)** | **REQUIRED FOR TRUE E2EE** | Pure symmetric AES-256-GCM alone is *not* E2EE if the server/KMS can access keys. True E2EE in 2026 requires hybrid classical + post-quantum asymmetric key encapsulation to defeat "Harvest Now, Decrypt Later" (HNDL) threats. |
| **Transport Security** | **TLS 1.3** with hybrid `X25519MLKEM768` key share | **CURRENT** | Standard across Google Cloud / Firebase transport edges. |
| **Android Local Key Storage** | **Android Keystore (Hardware-Backed / StrongBox)** + **Jetpack DataStore / Tink** | **CURRENT** | `androidx.security:security-crypto` (`EncryptedSharedPreferences` / `EncryptedFile`) is **deprecated** and must not be used. |

---

## 2. Versioned AEAD Wire Format (`Envelope v1`)

Implemented in `EnvelopeCryptoEngine.kt` (wire-compatible across Kotlin/Android, Node.js, and Python):

```text
┌───────────────┬────────────────┬──────────────┬────────────────────────┬────────────────┐
│ Version: 1 B  │ Key_ID: 4 B BE │ Nonce: 12 B  │ Ciphertext: N bytes    │ Auth Tag: 16 B │
│   (0x01)      │  (uint32 BE)   │ (96-bit RNG) │  (AES-256-GCM stream)  │  (128-bit GCM) │
└───────────────┴────────────────┴──────────────┴────────────────────────┴────────────────┘
|<---- 5-byte authenticated header ---->|<--- 12B --->|<--------- N + 16 bytes --------->|
```

### Mandatory Cryptographic Binding Rules
1. **Strict AAD Context Binding:** `AAD = header (5 bytes) || utf8(context)` where `context` encodes immutable record ownership (e.g., `uid:collection:recordId`). Transplanting a valid ciphertext to another user, collection, or KeyID immediately fails GCM tag verification.
2. **Cross-Runtime Base64url Interoperability Fix:**
   - Node.js `Buffer.toString('base64url')` emits **unpadded** RFC 4648 Base64url, whereas Python `base64.urlsafe_b64encode` emits **`=` padded** Base64url.
   - `EnvelopeCryptoEngine.kt` emits unpadded Base64url and tolerates both padded and unpadded inputs on decode using a pure-Kotlin API 24–36 RFC 4648 codec (avoiding `java.util.Base64` which requires API 26+).
   - When integrating Python services, always normalize before decode: `token + "=" * (-len(token) % 4)`.
3. **Zero-Downtime Key Rotation:** `decrypt(token, keyRing, context)` parses `Key_ID` from bytes `[1..4]`, resolves the matching subkey from `keyRing`, and authenticates the header via AAD before releasing plaintext.
4. **Wear-Out Limits (NIST SP 800-38D):** Rotate any 96-bit-nonce AES-256-GCM key before $2^{31}$ encryptions (well below the $2^{32}$ birthday collision bound), or derive per-message keys via HKDF-SHA256 with a 128-bit random salt / adopt `XAES-256-GCM`.
5. **Memory Hygiene & Tag-Before-Release:** Never release unverified plaintext bytes. Zeroize temporary key, nonce, and plaintext `ByteArray` buffers (`Arrays.fill(buf, 0)`) in `finally` blocks immediately after operations complete. For files `> 16 MiB`, use chunked **Streaming AEAD** (64 KiB chunks with counter-incremented nonces and final-chunk flag).

---

## 3. Android Keystore Hardware Wrapping (`AndroidKeystoreKeyProvider.kt`)

- Generates a non-exportable 256-bit `AES/GCM/NoPadding` Key Encryption Key (KEK) inside `AndroidKeyStore` (`setRandomizedEncryptionRequired(true)`).
- Opportunistically requests **StrongBox** HSM backing on API 28+ devices (`setIsStrongBoxBacked(true)`), falling back gracefully to TEE-backed Keystore when `StrongBoxUnavailableException` is thrown.
- Binds version byte + caller context into GCM AAD on every `wrapSecret()` / `unwrapSecret()` call.

---

## 4. Document Integrity Hashing (`KycDocumentInspector.kt`)

- Client-side **SHA-256** digests are streamed in 8 KiB chunks over zero-permission Android SAF (`OpenDocument`) and Photo Picker (`PickVisualMedia`) descriptors, capped at `10 MB` per file, ensuring tamper-evident document attestation without storing raw files in public external storage.
