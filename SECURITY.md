# Security Policy

- **Last Updated:** `02/12/2026`

## 1. Supported Versions

| Version | Supported | Notes |
| :--- | :--- | :--- |
| `1.3.x` | Yes | Current production branch (BiometricPrompt, 4-step KYC, 2026 AES-256-GCM Envelope Engine, deployed Firestore rules) |
| `1.2.x` | Security fixes only | Upgrade to `1.3.x` for `EnvelopeCryptoEngine` and `AndroidKeystoreKeyProvider` |
| `< 1.2.0` | No | Unsupported |

## 2. Security Controls Summary

- **Authentication:** Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`). Anonymous and password-based Firebase Auth are prohibited.
- **Device-Level Re-Authentication:** Android `BiometricPrompt` gates sensitive loan application, underwriting, disbursement, and repayment flows with automatic re-lock on `ON_STOP`.
- **Database Authorization:** Zero-trust per-user and admin rules enforced in `firestore.rules` and tested locally with `firestore.test.js` before deployment.
- **Cryptography (2026 Standard):**
  - Application-layer authenticated encryption: AES-256-GCM Versioned Envelope v1 (`[Ver:1B][KeyID:4B][Nonce:12B][CT][Tag:16B]`) + RFC 5869 HKDF-SHA256 + AAD context binding (`EnvelopeCryptoEngine.kt`).
  - Device key storage: Hardware-backed `AndroidKeyStore` with StrongBox preference (`AndroidKeystoreKeyProvider.kt`).
  - Document integrity: Client-side SHA-256 hashing (`KycDocumentInspector.kt`) with zero broad storage permissions.
  - See [docs/security/CRYPTOGRAPHY_SPEC.md](docs/security/CRYPTOGRAPHY_SPEC.md) for the complete 2026 E2EE and AEAD cryptographic architecture and post-quantum hybrid roadmap.

## 3. Reporting a Vulnerability

**Do not disclose security vulnerabilities in public GitHub issues.**

1. Report suspected vulnerabilities privately to the repository security maintainers via GitHub Private Vulnerability Reporting (Security Advisory) or by contacting the maintainer email listed in repository metadata.
2. Include reproduction steps, affected component/collection/rule, proof-of-concept details (without real PII or live user data), and impact assessment.
3. **Response SLAs:**
   - Initial acknowledgment: within **24 hours**
   - Triage & severity classification: within **72 hours**
   - Critical/High patch target: within **7 days** (see [docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md](docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md))

## 4. Safe Harbor

Good-faith security research conducted against local emulators or your own test accounts without accessing other users' data, disrupting service availability, or exfiltrating PII is welcomed under standard coordinated disclosure principles.
