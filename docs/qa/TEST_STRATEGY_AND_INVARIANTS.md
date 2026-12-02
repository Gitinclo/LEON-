# Test Strategy, Financial Invariants & Edge-Case Catalog

- **Last Updated:** `02/12/2026`

---

## 1. Multi-Layer Test Pyramid

| Layer | Framework / Runner | Location | Coverage Scope |
| :--- | :--- | :--- | :--- |
| **Financial & Crypto Unit Tests** | JUnit 4 (`gradle :app:testDebugUnitTest`) | `app/src/test/java/com/example/FintechCoreUnitTest.kt`, `EnvelopeCryptoEngineTest.kt` | Minor-unit EMI/APR math, amortization exact sum, 8-state transitions, underwriting rules, KYC validation & masking, balanced ledger, RFC 5869 HKDF vectors, AES-256-GCM AAD/tamper/rotation tests. |
| **Compose UI / CUJ Tests** | Robolectric `4.16.1` + `ui-test-junit4` | `app/src/test/java/com/example/ExampleRobolectricTest.kt` | Real-time calculator rendering, resource verification, Compose interaction flows without requiring an emulator/ADB. |
| **Firestore Security Rules Tests** | Node.js `node --test` + `@firebase/rules-unit-testing` | `firestore.test.js` (against local Firestore emulator on `127.0.0.1:8085`) | Cross-user isolation, unauthenticated deny, state machine jump rejection, immutable ledger/idempotency enforcement, null-safe `kyc_documents` access. |

> **Policy:** Traditional Android instrumented tests (`androidTest/` / Espresso / `adb`) are not executed in cloud build containers; all automated UI and domain verification runs via fast local JVM + Robolectric + Firestore Emulator suites.

## 2. Critical Invariants Tested on Every Build

1. **Exact Principal Conservation:** `SUM(installment.principalComponentMinor) == approvedPrincipalMinor` (last installment absorbs any 1-minor-unit rounding remainder).
2. **Non-Negative Balances:** `remainingPrincipalMinor >= 0` across all repayment and cooling-off transitions.
3. **Balanced Double-Entry Ledger:** Every `transactionGroupId` has `SUM(debits) == SUM(credits)` and `amountMinor > 0`.
4. **Closed State Immutability:** Zero outgoing transitions permitted from `LoanStatus.CLOSED`.
5. **Cryptographic Integrity:** Bit-flipping any byte in header, nonce, ciphertext, tag, or AAD context raises `SecurityException`.

## 3. Edge-Case Verification Matrix

| Area | Edge Case | Expected Deterministic Behavior |
| :--- | :--- | :--- |
| **Loan Calculator** | Minimum tenure (`3` months), high rate (`3600 bps`), odd principal (`100001L` minor units) | Exact `BigDecimal` EMI; final installment clears balance to `0L`. |
| **Underwriting** | Monthly obligations `>=` income (DTI `> 60%`) or unverified KYC | Deterministic decline or `KYC_PENDING` gate with explicit `reasonCodes`. |
| **KYC Validation** | Underage DOB (`< 18` years), malformed PAN/postal code, file `> 10 MB` | Rejected with field-level validation message; raw unmasked ID never written to Firestore. |
| **Webhook Replay** | Re-submitting an identical `idempotencyKey` | Deduplicated cleanly without duplicate ledger postings or double principal reduction. |
| **Envelope Crypto** | Python-padded vs Node-unpadded Base64url token | Both decode cleanly and verify GCM tag identically across API 24–36. |
