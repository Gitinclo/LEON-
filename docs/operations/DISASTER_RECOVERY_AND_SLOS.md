# Disaster Recovery, Backups, SLOs & Observability

- **Last Updated:** `02/12/2026`

---

## 1. Service Level Objectives (SLOs) & Error Budgets

| Service Capability | SLI Measurement | Target SLO | Monthly Error Budget |
| :--- | :--- | :--- | :--- |
| **Loan Calculator & Amortization** | Local deterministic calculation success (`BigDecimal` minor-unit accuracy) | `99.99%` | `4.3 min` |
| **Google Sign-In & Auth Gate** | Successful Credential Manager + Firebase Auth token exchange | `99.9%` | `43.2 min` |
| **Firestore Loan & Ledger Writes** | Atomic batch commit success rate (excluding expected idempotency deduplication) | `99.95%` | `21.6 min` |
| **Ledger Balance Integrity** | `%` of `transactionGroupId` groups where `SUM(debits) == SUM(credits)` | `100.00%` | `0` (zero tolerance) |

## 2. Backup & Disaster Recovery (Firestore Enterprise)

- **Point-in-Time Recovery (PITR) & Scheduled Exports:** Production Firebase Firestore databases should enable Point-in-Time Recovery (7-day continuous window) plus automated daily exports to a locked, versioned Google Cloud Storage bucket with separate IAM permissions.
- **Recovery Targets:**
  - **RPO (Recovery Point Objective):** `<= 1 minute` (with Firestore PITR enabled) / `<= 24 hours` (daily export baseline).
  - **RTO (Recovery Time Objective):** `<= 2 hours` for full collection restoration and ledger balance verification.
- **Post-Restore Verification:** After any restore, run automated ledger balance reconciliation across all `ledger_entries` and verify `firestore.rules` match the deployed commit hash.

## 3. Observability & PII-Safe Telemetry

- **Structured Error Logging (`FirestoreErrorHandler.kt`):** Captures operation type (`GET`, `LIST`, `CREATE`, `UPDATE`, `DELETE`, `WRITE`), collection path, Firebase UID, and exception metadata in structured JSON for rapid root-cause analysis.
- **Mandatory Log Redaction:** Never log raw PAN/national IDs, DOBs, street addresses, OAuth ID tokens, cryptographic keys, or decrypted plaintext buffers.
- **Alerting Triggers:**
  - Spike in Firestore `PERMISSION_DENIED` errors (potential rule misconfiguration or attack probe).
  - Any `SecurityException` spike from `EnvelopeCryptoEngine` (potential key mismatch or ciphertext tampering).
  - Any unit/CI failure on `FintechCoreUnitTest`, `EnvelopeCryptoEngineTest`, or `firestore.test.js`.
