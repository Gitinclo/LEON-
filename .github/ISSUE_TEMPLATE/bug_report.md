---
name: Bug Report
about: Report a reproducible defect in CrestLend (do NOT paste real PII or secrets)
title: "[BUG] "
labels: ["bug", "triage"]
---

## Summary
Clear description of what went wrong.

## Affected Component
- [ ] Loan Calculator / Amortization (`FinancialMathEngine`)
- [ ] Loan State Machine (`LoanStateMachine`)
- [ ] Underwriting (`UnderwritingEngine`)
- [ ] 4-Step KYC Onboarding (`KycOnboardingWizard` / `KycValidationEngine`)
- [ ] Double-Entry Ledger / Idempotency (`DoubleEntryLedgerEngine` / `FirestoreLoanRepository`)
- [ ] Authentication / Biometrics (`AuthManager` / `BiometricAuthManager`)
- [ ] Cryptography (`EnvelopeCryptoEngine` / `AndroidKeystoreKeyProvider`)
- [ ] Firestore Security Rules (`firestore.rules`)

## Steps to Reproduce (Sanitized — Zero Real PII)
1.
2.
3.

## Expected vs. Actual Behavior
- **Expected:**
- **Actual:**

## Environment
- Android API Level:
- App Version (`versionName` / commit):
- Relevant Logs (redacted):
