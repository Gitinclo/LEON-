## Architecture Change Summary
Describe the structural, cryptographic, persistence, or state-machine change and its rationale.

## Impacted Layers
- [ ] Domain Engines (`FinancialMathEngine`, `LoanStateMachine`, `UnderwritingEngine`, `KycValidationEngine`, `DoubleEntryLedgerEngine`, `EnvelopeCryptoEngine`)
- [ ] Data / Persistence (`FirestoreLoanRepository`, `AuthManager`, `BiometricAuthManager`, `AndroidKeystoreKeyProvider`)
- [ ] Firestore Schema & Security Rules (`firebase-blueprint.json`, `firestore.rules`, `firestore.test.js`)
- [ ] Presentation / Navigation (`ui/screens`, `ui/components`, `LoanAppViewModel`)

## Backward Compatibility & Migration Plan
- Forward-only Firestore schema compatible with previous APK versions? (Yes / No)
- Rollback strategy verified? (Yes / No)
- Architecture docs (`ARCHITECTURE.md` / `docs/architecture/`) updated? (Yes / No)
