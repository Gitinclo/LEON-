# Operational Runbooks, Incident Response & Postmortem Template

- **Last Updated:** `02/12/2026`

---

## 1. Incident Severity Definitions

| Severity | Definition | Initial Response | Mitigation Target |
| :--- | :--- | :--- | :--- |
| **SEV-1 (Critical)** | Unauthorized cross-user Firestore access, double disbursement / unbalanced ledger corruption, or leaked signing/master keys. | `< 15 min` | `< 4 hours` |
| **SEV-2 (High)** | Google Sign-In outage, `BiometricPrompt` crash blocking access, or broken loan submission/repayment flow across active users. | `< 30 min` | `< 12 hours` |
| **SEV-3 (Medium)** | Non-blocking UI bug, KYC validation false rejection on valid format, or CI/emulator regression. | `< 4 hours` | `< 3 business days` |
| **SEV-4 (Low)** | Minor visual polish, copy discrepancy, or documentation drift. | Next business day | Next planned release |

## 2. Core Operational Runbooks

### Runbook A: Suspected Firestore Security Rule Regression
1. Reproduce immediately against local emulator:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
2. Add a failing regression test case to `firestore.test.js` proving the unauthorized read/write or invalid state jump.
3. Patch `firestore.rules` (verify null-safety `resource != null` on `get`/`delete` rules and strict `request.auth.uid` ownership).
4. Re-run `firestore.test.js` until 100% pass, then deploy updated rules and verify structured logs from `FirestoreErrorHandler.kt`.

### Runbook B: Duplicate Payment / Webhook Replay Investigation
1. Query `idempotency_keys/{uid}_{key}` for the disputed event to confirm whether the operation was already `PROCESSED`.
2. Inspect `ledger_entries` grouped by `transactionGroupId` and verify `SUM(debits) == SUM(credits)` in integer minor units.
3. Never delete or mutate historical `ledger_entries`. If a financial reversal is warranted, post a balanced offsetting reversal entry with a fresh idempotency key and audit note.

### Runbook C: Suspected Key Compromise
1. Immediately revoke compromised credentials or rotate the affected `KeyID` in the key ring.
2. Force re-authentication and revoke active Firebase refresh tokens for impacted users.
3. Audit `statusHistory`, `ledger_entries`, and Firebase Auth audit logs for unauthorized activity.

## 3. Blameless Postmortem Template

```markdown
## Incident Summary
- Incident ID & Severity:
- Date / Duration (UTC):
- Customer & Financial Impact (minor-unit ledger verified? Y/N):

## Timeline (UTC)
- HH:MM — Detection / Alert
- HH:MM — Mitigation / Rollback
- HH:MM — Full Resolution & Verification

## Root Cause Analysis (5 Whys)
1. ...

## Action Items (Preventive)
- [ ] Code / Rule / Test fix (Owner, Due Date)
- [ ] Monitoring / Alert enhancement (Owner, Due Date)
```
