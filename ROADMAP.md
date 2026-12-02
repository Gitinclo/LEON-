# Product & Engineering Roadmap

- **Last Updated:** `02/12/2026`

## Completed Milestones

- [x] **v1.1 — Core Digital Lending Platform:** Google Sign-In (`CredentialManager`), Enterprise named Firebase Firestore database, integer minor-unit `FinancialMathEngine`, 8-state `LoanStateMachine`, deterministic `UnderwritingEngine`, and idempotent `DoubleEntryLedgerEngine`.
- [x] **v1.2 — Security & Compliance Expansion:** Android `BiometricPrompt` gate with `ON_STOP` auto-lock, 4-step KYC onboarding wizard (`KycValidationEngine` + zero-permission SAF/Photo Picker SHA-256 `KycDocumentInspector`), and emulator-verified zero-trust Firestore rules.
- [x] **v1.3 — 2026 Cryptography & Enterprise Documentation Suite:** Versioned AES-256-GCM + HKDF-SHA256 `EnvelopeCryptoEngine`, hardware-backed `AndroidKeystoreKeyProvider` (StrongBox-aware), full fintech documentation pillars, and automated GitHub CI/security workflows.

## Upcoming Milestones

### Q1 2027 — Post-Quantum Hybrid E2EE & Encrypted Local Cache
- [ ] Add **Envelope v2 (`0x02`)** supporting **HPKE (RFC 9180) + Hybrid X25519MLKEM768 (NIST FIPS 203)** for end-to-end encrypted borrower-to-underwriter document exchange and messaging.
- [ ] Integrate **Jetpack Proto DataStore + Google Tink StreamingAead** (backed by Android Keystore) for asynchronous encrypted offline draft caching.
- [ ] Add optional **XAES-256-GCM** (192-bit extended nonce) mode for stateless high-volume server-side ledger encryption pipelines.

### Q2 2027 — External Payment Rails & Automated Bureau Verification
- [ ] Integrate signed payment mandate webhooks (UPI AutoPay / ACH / SEPA Direct Debit) with server-verified HMAC/Ed25519 webhook signatures and replay windows.
- [ ] Add automated KFS PDF export with embedded SHA-256 integrity seal and borrower e-sign timestamp.
- [ ] Expand adaptive multi-pane Compose layouts for foldables and tablets (`WindowSizeClass` list-detail ledger inspector).
