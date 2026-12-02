---
name: Operational Incident Report
about: Track a SEV-1 through SEV-4 operational, ledger, or Firestore rules incident
title: "[INCIDENT][SEV-X] "
labels: ["incident"]
---

## Incident Metadata
- **Severity:** SEV-1 / SEV-2 / SEV-3 / SEV-4 (see `docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md`)
- **Detected At (UTC):**
- **Mitigated At (UTC):**
- **Affected Surface:** Auth / Biometrics / KYC / Loan State Machine / Double-Entry Ledger / Firestore Rules

## Impact Assessment
- **Financial / Ledger Integrity Verified (`SUM(debits) == SUM(credits)`):** Yes / No / Investigating
- **Idempotency Keys Checked:** Yes / No
- **PII Exposure Suspected:** Yes / No

## Root Cause & Corrective Actions
- **Immediate Mitigation:**
- **Regression Test Added (`FintechCoreUnitTest` / `EnvelopeCryptoEngineTest` / `firestore.test.js`):**
- **Postmortem Link:**
