# Credit Bureau Integration Architecture (TransUnion CIBIL / Bureau Adapter)

- **Last Updated:** `02/12/2026`
- **Status:** Architecture Specification & Consent Gate Implemented (Live External Bureau API Requires Licensed Bureau Credentials)

---

## 1. Current Implementation vs. Live Bureau Production Boundary

- **Implemented in CrestLend Today:**
  - Explicit borrower bureau pull consent (`BorrowerProfile.consentBureauPull`) persisted with server timestamp.
  - Masked PAN / National ID validation (`KycValidationEngine.kt`) and deterministic local credit grading (`UnderwritingEngine.kt`, `0–900` scale).
  - Clean Firestore audit trail (`underwritingScore`, `creditGrade`, `reasonCodes`, `statusHistory`).
- **Production Integration Requirement (No Mocked Live Bureau Data):**
  - Connecting to **TransUnion CIBIL** (India, `300–900` score range, Credit Information Report / CIR) or equivalent licensed bureaus (Experian, Equifax, CRIF High Mark) requires an authorized **Credit Institution (CI) / NBFC membership**, mTLS client certificates, IP allowlisting, and signed server-side API credentials.
  - **Never** embed bureau API keys, member passwords, or mTLS private keys inside the Android APK. All live bureau calls MUST execute from a trusted server backend (Cloud Run / Cloud Functions) authenticated by the borrower's verified Firebase Auth ID token.

## 2. Target Production Integration Flow (Server-Mediated)

```text
[CrestLend Android App]
   │ 1. Verify consentBureauPull == true + BiometricPrompt confirmation
   │ 2. Send Firebase Auth JWT + loanId + Idempotency-Key
   ▼
[Trusted Backend Bureau Proxy (Cloud Functions / Cloud Run)]
   │ 3. Verify JWT, check Firestore consent & idempotency_keys
   │ 4. mTLS + OAuth2 call to TransUnion CIBIL Consumer Bureau API
   ▼
[TransUnion CIBIL API]
   │ 5. Returns CIBIL Score (300-900), Account Summary, DPD History, Enquiries (36m)
   ▼
[Trusted Backend]
   │ 6. Encrypt raw CIR XML/JSON via AES-256-GCM Envelope v1 (AAD = uid:cir:loanId)
   │ 7. Store derived summary score & reasonCodes into Firestore loan_applications
```

## 3. Compliance & Consumer Protection Rules

1. **Consent-First Pulls:** Soft or hard inquiries MUST check `consentBureauPull == true` and record exact consent timestamp before querying any bureau.
2. **Enquiry & Account Transparency:** Display score band (`300–900`), active credit accounts, payment timeliness (DPD), credit utilization, and recent hard enquiries cleanly to the borrower.
3. **Adverse Action Disclosure:** When a bureau score triggers `DECLINED`, surface explicit, non-deceptive `reasonCodes` and dispute instructions.
4. **Secret Management:** Store bureau credentials exclusively in backend secret managers (Secret Manager / AI Studio Secrets panel), never in source code or `.env` committed to Git.
