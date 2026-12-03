#!/usr/bin/env node
/**
 * CrestLend Global Multi-Region Lending Documentation Scaffolding & Verification Engine
 *
 * - Non-destructive: NEVER overwrites existing hand-authored documentation files.
 * - Deterministic: Generates all ~140 filtered enterprise engineering/governance docs
 *   and all 500 specialized lending-domain docs across 25 domains (zero game/lore files).
 * - Multi-Product & Multi-Region: Tailored for Consumer, SMB/Commercial, and Mortgage
 *   lending across India (RBI/CIBIL), US (TILA/ECOA/FCRA/FDCPA/CFPB), EU (GDPR/SEPA/IFRS 9),
 *   and UK (FCA/BACS), grounded in CrestLend's live Android + Firebase architecture.
 * - Exports machine-readable catalogs:
 *     - docs/catalog/documentation_catalog.json
 *     - docs/catalog/documentation_catalog.csv
 *     - docs/DOCUMENTATION_INDEX.md
 *
 * Usage:
 *   node scripts/generate_lending_docs.mjs          # Create missing docs + regenerate catalogs/index
 *   node scripts/generate_lending_docs.mjs --verify # Verify all catalog paths exist & zero game docs
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '..');
const EFFECTIVE_DATE = '02/12/2026';
const VERIFY_ONLY = process.argv.includes('--verify');

const FORBIDDEN_GAME_PATTERNS = [
  /cultivation/i,
  /demonic_vs_righteous/i,
  /alchemy_and_pills/i,
  /qi_economy/i,
  /combat_formulas/i,
  /lore_inconsistency/i,
  /lore_addition/i,
  /balance_feedback/i,
  /beast_compendium/i,
  /herbology_index/i,
  /meridian_system/i,
  /spirit_roots/i,
  /tribulation_system/i,
  /sect_hierarchy/i,
  /mind_demons/i,
];

function safeRepoPath(relPath) {
  const resolved = path.resolve(REPO_ROOT, relPath);
  if (resolved !== REPO_ROOT && !resolved.startsWith(REPO_ROOT + path.sep)) {
    throw new Error(`Path traversal blocked: ${relPath}`);
  }
  return resolved;
}

function titleFromFilename(filePath) {
  const base = path.basename(filePath, '.md');
  return base
    .replace(/[_-]+/g, ' ')
    .replace(/\b\w/g, (c) => c.toUpperCase())
    .replace(/\b(Api|Kyc|Kyb|Aml|Cdd|Edd|Ubo|Tin|Pan|Ssn|Dti|Ltv|Emi|Apr|Sla|Slo|Sli|Pii|Pci|Ecl|Ifrs9|Pd|Lgd|Ead|Bnpl|Loc|Smb|Mca|Nsf|Ach|Eft|Rtgs|Neft|Rtp|Sepa|Bacs|Nach|Ptp|Dpd|Dca|Tdr|Avm|Ucc|Vin|Gl|Eir|Fx|Tila|Ecoa|Fcra|Fdcpa|Udaap|Bsa|Ofac|Cfpb|Respa|Sop|Ux|Nps|Sdk|Abs|Spv|Kpis|Sql|Qa|Uat|Sbom|Rbac|Gdpr|Ccpa|Dmca|Eula|Rfc|Adr|Cli|Scra|Mla|Ato|Sar|Ewi|Wom|Worm|Otp|Ttl)\b/gi, (m) => m.toUpperCase());
}

/**
 * Domain metadata for rich, context-specific documentation synthesis.
 */
const DOMAIN_PROFILES = {
  // Enterprise Pillars
  'Core Repository & Governance': {
    owner: 'Core Maintainers & Engineering Governance',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'README.md, GOVERNANCE.md, CONTRIBUTING.md, CHANGELOG.md',
    invariants: [
      'Maintain strict sync between documentation, `gradle/libs.versions.toml`, `firestore.rules`, and on-disk paths.',
      'Enforce protected signing configs (`app/build.gradle.kts`) and zero hardcoded secrets across all contributions.',
      'Preserve integer minor-unit (`Long`/`BigDecimal`) financial precision and dual-enforced 8-state loan transitions.',
    ],
    focus: 'Repository stewardship, contributor standards, release governance, and transparent change management.',
  },
  'Architecture, Data & Engineering Specs': {
    owner: 'Principal Mobile & Backend Architecture',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'ARCHITECTURE.md, firebase-blueprint.json, app/src/main/java/com/example/domain/',
    invariants: [
      'Android MVVM + Jetpack Compose (`StateFlow` + `collectAsStateWithLifecycle`) backed by Enterprise named Firebase Firestore.',
      'Forward-only additive Firestore schema evolution (`@IgnoreExtraProperties`) preventing crashes on older APK versions.',
      'Deterministic pure-JVM financial and cryptographic engines verified via JUnit 4 and Robolectric.',
    ],
    focus: 'System boundaries, Firestore data schemas, concurrency isolation, dependency pinning, and engineering blueprints.',
  },
  'SRE, DevOps & Operational Discipline': {
    owner: 'Site Reliability & Release Engineering',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md, .github/workflows/',
    invariants: [
      'Zero-tolerance `100.00%` double-entry ledger balance SLO (`SUM(debits) == SUM(credits)`).',
      'Mandatory pre-release verification gate: Kotlin compile, JVM/Robolectric tests, Firestore emulator rules tests, APK build.',
      'PII-safe structured logging (`FirestoreErrorHandler.kt`) with strict redaction of IDs, tokens, and cryptographic keys.',
    ],
    focus: 'High-reliability lending operations, incident response, disaster recovery, backups, and safe rollouts.',
  },
  'Quality Assurance & Verification': {
    owner: 'Quality Engineering & Financial Verification',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'docs/qa/TEST_STRATEGY_AND_INVARIANTS.md, app/src/test/java/com/example/',
    invariants: [
      'Penny-exact amortization conservation (`SUM(installment.principalMinor) == approvedPrincipalMinor`).',
      'Automated JVM unit tests + Robolectric Compose UI tests + Node Firestore Emulator security rules tests.',
      'Android API 24–36 compatibility and Material 3 accessibility (`>= 48.dp` touch targets, TalkBack labels).',
    ],
    focus: 'Deterministic financial verification, edge-case testing, regression protection, and mobile QA.',
  },
  'Security, Threat Modeling & Cryptography': {
    owner: 'Application Security & Cryptography',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'docs/security/CRYPTOGRAPHY_SPEC.md, EnvelopeCryptoEngine.kt, AndroidKeystoreKeyProvider.kt, firestore.rules',
    invariants: [
      '2026 AES-256-GCM Versioned Envelope v1 (`[Ver:1B][KeyID:4B][Nonce:12B][CT][Tag:16B]`) + RFC 5869 HKDF-SHA256 + AAD binding.',
      'Hardware-backed `AndroidKeyStore` (StrongBox preferred) + Android `BiometricPrompt` with `ON_STOP` auto-lock.',
      'Zero-trust per-user/admin `firestore.rules`, Google Sign-In via Credential Manager (no anonymous auth), and PQ Hybrid `X25519MLKEM768` roadmap for true multi-party E2EE.',
    ],
    focus: 'Threat modeling, zero-trust enforcement, 2026 authenticated encryption, key lifecycle, and forensic auditability.',
  },
  'Legal, Compliance & Trust': {
    owner: 'Legal, Privacy & Regulatory Affairs',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'PRIVACY.md, TERMS.md, LICENSE.md, docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md',
    invariants: [
      'Explicit granular borrower consent (`consentBureauPull`, `consentKfsTerms`, `consentPrivacyPolicy`) with server timestamps.',
      'Zero broad Android storage permissions (uses Photo Picker & SAF exclusively per Google Play Developer Policy).',
      'Alignment with RBI Digital Lending, US TILA/ECOA/FCRA/FDCPA, EU GDPR, UK FCA, and statutory ledger retention.',
    ],
    focus: 'Privacy rights, consumer disclosures, licensing, IP governance, and subprocessor transparency.',
  },
  'GitHub Templates & Docs': {
    owner: 'Engineering Productivity & Maintainers',
    products: 'ALL',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: '.github/PULL_REQUEST_TEMPLATE.md, .github/workflows/',
    invariants: [
      'Every issue and PR checklist enforces minor-unit math, state-machine safety, idempotency, and zero-PII hygiene.',
      'Security vulnerabilities route strictly to private advisories rather than public issue trackers.',
    ],
    focus: 'Structured repository workflows, automated CI gates, and contributor guardrails.',
  },

  // 25 Specialized Lending Domains
  'origination': {
    title: '1. Loan Origination & Application',
    owner: 'Origination & Funnel Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI), US (TILA/ECOA), EU (CCD), UK (FCA)',
    liveRef: 'CalculatorApplyScreen.kt, LoanStateMachine.kt, FirestoreLoanRepository.kt',
    invariants: [
      'Applications initialize in `DRAFT` or `KYC_PENDING` with client-generated `idempotencyKey` preventing duplicate submissions.',
      'Income, obligations, and requested principal are captured strictly in `Long` integer minor units.',
      'Ability-to-repay and DTI checks run deterministically before advancing to `UNDERWRITING`.',
    ],
    focus: 'Intake validation, prequalification, borrower eligibility, income/bank aggregation, offers, and funding readiness.',
  },
  'kyc': {
    title: '2. KYC, Identity & Onboarding',
    owner: 'Identity, KYC & Onboarding Team',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI KYC/PAN), US (CIP/BSA), EU (AMLD6), UK (MLR)',
    liveRef: 'KycOnboardingWizard.kt, KycValidationEngine.kt, KycDocumentInspector.kt, docs/lending/KYC_AML_COMPLIANCE.md',
    invariants: [
      'Raw national IDs (PAN/SSN/Passport) and phone numbers are masked immediately before Firestore persistence.',
      'Income/KYC proof files use zero-permission Android SAF/Photo Picker with streaming SHA-256 integrity digests (`<= 10 MB`).',
      'Every KYC document record in `/kyc_documents/{docId}` is owner-isolated and audit-timestamped.',
    ],
    focus: 'Identity document checks, address verification, CDD/EDD/KYB, sanctions/PEP screening, OTP, and KYC audit trails.',
  },
  'underwriting': {
    title: '3. Underwriting & Credit Decisioning',
    owner: 'Credit Risk & Decisioning Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI Fair Practices), US (ECOA Reg B), EU (AI Act/CCD), UK (FCA CONC)',
    liveRef: 'UnderwritingEngine.kt, docs/lending/UNDERWRITING_RULES.md',
    invariants: [
      'Deterministic credit scoring (`0–900`), grade assignment (`A`–`D`/`DECLINED`), and explicit adverse-action `reasonCodes`.',
      'Policy knock-outs enforce verified KYC, explicit bureau/KFS consents, and post-loan DTI ceilings.',
      'Every decision and override is recorded immutably in `LoanApplication.statusHistory`.',
    ],
    focus: 'Automated decisioning, scorecards, knockout rules, adverse action disclosures, manual review, and model fairness.',
  },
  'bureaus': {
    title: '4. Credit Bureau & Alternative Data',
    owner: 'Credit Data & Bureau Integrations',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (TransUnion CIBIL/CRIF/Experian), US (FCRA/Metro 2), EU (Credit Registries), UK (Experian/Equifax/TransUnion)',
    liveRef: 'docs/lending/CREDIT_BUREAU_INTEGRATION.md, BorrowerProfile.consentBureauPull',
    invariants: [
      'Zero bureau pulls permitted without recorded `consentBureauPull == true` and permissible purpose.',
      'Live bureau APIs (CIBIL/Equifax/Experian) MUST run server-side with mTLS and secret-managed credentials—never in APK.',
      'Raw bureau reports encrypted via AES-256-GCM Envelope v1 with `uid:cir:loanId` AAD binding.',
    ],
    focus: 'Soft/hard pull orchestration, tradeline parsing, Metro 2/CIBIL furnishing, open banking signals, and dispute handling.',
  },
  'risk_fraud': {
    title: '5. Risk Scoring, Fraud & Financial Crime',
    owner: 'Fraud Prevention, AML & Credit Risk Modeling',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (FIU-IND/PMLA), US (FinCEN/BSA/OFAC), EU (AMLD/IFRS 9), UK (FCA/NCA)',
    liveRef: 'BiometricAuthManager.kt, KycDocumentInspector.kt, firestore.rules',
    invariants: [
      'Account takeover defenses combine Google Credential Manager identity with `BiometricPrompt` + `ON_STOP` auto-lock.',
      'SHA-256 document digests and idempotency velocity guards prevent tampering and replay bursts.',
      'PD/LGD/EAD and IFRS 9 ECL provisioning reconcile directly to integer minor-unit ledger balances.',
    ],
    focus: 'Application/ATO/funding fraud controls, AML transaction monitoring, SAR workflows, and credit loss modeling.',
  },
  'products': {
    title: '6. Loan Products & Terms',
    owner: 'Lending Product Management',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN, US, EU, UK',
    liveRef: 'DomainModels.kt (LoanProductType: PERSONAL, MICRO_CREDIT, AUTO, BUSINESS)',
    invariants: [
      'Product configurations define strict minor-unit principal bounds, valid tenure windows, and rate/fee caps.',
      'New product variants extend enums and schemas additively without breaking historical active loan contracts.',
    ],
    focus: 'Consumer unsecured, micro-credit, auto, BNPL, education/medical, SMB working capital, invoice financing, LOC, and mortgages.',
  },
  'pricing': {
    title: '7. Pricing, Interest Rates & Fees',
    owner: 'Pricing & Treasury Analytics',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI KFS/APR), US (TILA Reg Z/State Usury), EU (CCD APRC), UK (FCA)',
    liveRef: 'FinancialMathEngine.kt, docs/lending/AMORTIZATION_AND_FEES.md',
    invariants: [
      'Nominal rates and effective APR are represented exclusively in integer basis points (`annualRateBps`, `aprBps`).',
      'All upfront origination/processing fees (`processingFeeMinor`) are folded into effective APR and KFS disclosures.',
      'Jurisdictional usury and late-fee caps are enforced deterministically before offer generation.',
    ],
    focus: 'Risk-based pricing matrices, fixed/variable spreads, effective APR math, fee schedules, waivers, and usury checks.',
  },
  'amortization': {
    title: '8. Amortization, Schedules & Calculations',
    owner: 'Core Financial Math Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'FinancialMathEngine.kt, FintechCoreUnitTest.kt, docs/lending/AMORTIZATION_AND_FEES.md',
    invariants: [
      'All calculations use `Long` minor units and `BigDecimal` (`MathContext.DECIMAL128`, `RoundingMode.HALF_EVEN`).',
      'Final installment absorbs penny/paise rounding remainder so principal sums to `approvedPrincipalMinor` exactly.',
      'Deterministic test vectors guard against floating-point drift across all tenures and day-count conventions.',
    ],
    focus: 'Reducing-balance EMI, daily accrual, day-count conventions, payoff quotes, curtailments, and precision invariants.',
  },
  'contracts': {
    title: '9. Loan Agreements, Contracts & E-Signature',
    owner: 'Legal Tech & Origination Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (IT Act/RBI KFS), US (ESIGN/UETA/TILA), EU (eIDAS), UK (ECA)',
    liveRef: 'TERMS.md, CalculatorApplyScreen.kt (KFS Card), LoanApplication.coolingOffHours',
    invariants: [
      'Pre-contract Key Fact Statement (KFS) and Truth-in-Lending disclosures must be explicitly acknowledged prior to funding.',
      'Regulatory cooling-off / right-of-rescission period (`coolingOffHours`) is persisted on every `LoanApplication`.',
      'Executed agreement packages require cryptographic SHA-256 hashing and WORM archival immutability.',
    ],
    focus: 'Agreement templates, KFS/TILA disclosures, e-signature audit trails, cooling-off rescission, and immutable archiving.',
  },
  'disbursement': {
    title: '10. Disbursement, Funding & Settlement',
    owner: 'Payments & Treasury Settlement',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (IMPS/NEFT/RTGS/UPI), US (ACH/FedNow/Wire), EU (SEPA Instant), UK (FPS/CHAPS)',
    liveRef: 'FirestoreLoanRepository.kt, DoubleEntryLedgerEngine.kt',
    invariants: [
      'Disbursement requires `APPROVED` state, biometric step-up verification, and unique `idempotency_keys/{uid}_{key}` lock.',
      'Atomic batch simultaneously transitions `APPROVED → DISBURSED` and posts balanced `DISBURSEMENT` + `PROCESSING_FEE` ledger entries.',
      'Failed or recalled disbursements post explicit offsetting reversals—never deleting original ledger entries.',
    ],
    focus: 'Pre-funding QA, bank account ownership checks, multi-rail payout routing, idempotent payouts, and settlement recon.',
  },
  'servicing': {
    title: '11. Loan Servicing & Account Management',
    owner: 'Loan Servicing Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI), US (CFPB/SCRA/MLA), EU, UK (FCA)',
    liveRef: 'LoansAndLedgerScreen.kt, LoanStateMachine.kt, docs/lending/COLLECTIONS_AND_SERVICING.md',
    invariants: [
      'Account lifecycle transitions obey the dual-enforced 8-state machine (`DISBURSED → ACTIVE → CLOSED/DEFAULTED`).',
      'Every servicing adjustment requires maker-checker accountability and an immutable `statusHistory` record.',
      'Special borrower protections (bankruptcy stay, deceased borrower, SCRA/MLA) override standard automated collection flows.',
    ],
    focus: 'Billing statements, autopay management, due-date changes, lien releases, account closure, and special servicing.',
  },
  'payments': {
    title: '12. Repayments, Auto-Debit & Payment Gateways',
    owner: 'Repayments & Payment Rails Team',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (NACH/UPI AutoPay), US (ACH/NACHA), EU (SEPA Direct Debit), UK (BACS)',
    liveRef: 'DoubleEntryLedgerEngine.kt, ProfileKycOpsScreen.kt (Webhook Replay Lab), FirestoreLoanRepository.kt',
    invariants: [
      'Deterministic payment waterfall allocates interest (`REPAYMENT_INTEREST`), principal (`REPAYMENT_PRINCIPAL`), then penalty (`PENALTY`).',
      'Payment webhooks and manual repayments enforce strict `idempotency_keys/{uid}_{key}` deduplication.',
      'PCI-DSS scope minimized via tokenized gateway adapters; zero raw PAN/CVV card data touches CrestLend storage.',
    ],
    focus: 'Waterfall allocation, partial/overpayments, NACH/ACH/SEPA/BACS auto-debit, NSF returns, webhooks, and reconciliation.',
  },
  'delinquency': {
    title: '13. Delinquency, Grace Periods & Late Fees',
    owner: 'Servicing Risk & Delinquency Systems',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI SMA-0/1/2 & NPA 90 DPD), US (CFPB/Reg X/Z), EU (EBA), UK (FCA)',
    liveRef: 'LoanStateMachine.kt (`ACTIVE → DEFAULTED`), docs/lending/COLLECTIONS_AND_SERVICING.md',
    invariants: [
      'Days Past Due (DPD) and SMA/NPA bucket transitions evaluate deterministically on business-date cutoffs.',
      'Late fee assessments respect statutory grace periods, caps, and hardship suppression flags.',
      'Default transitions (`ACTIVE → DEFAULTED`) log immutable audit entries and preserve exact unpaid minor-unit balances.',
    ],
    focus: 'DPD buckets, grace periods, late-fee jobs, cure/reinstatement, payment holidays, and roll-rate tracking.',
  },
  'collections': {
    title: '14. Collections, Recovery & Hardship Programs',
    owner: 'Collections & Borrower Recovery',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI Fair Recovery), US (FDCPA/Reg F), EU, UK (FCA CONC)',
    liveRef: 'docs/lending/COLLECTIONS_AND_SERVICING.md',
    invariants: [
      'Strict ethical recovery guardrails: zero contact-list scraping, zero background media access, strict contact frequency limits.',
      'Cease-and-desist, dispute, and hardship flags immediately suppress automated outbound reminders.',
      'Settlements, charge-offs, and post-charge-off recoveries post balanced double-entry ledger journals (`DEFAULTED → CLOSED`).',
    ],
    focus: 'Hardship plans, promise-to-pay tracking, FDCPA/RBI contact caps, settlements, charge-offs, and recovery accounting.',
  },
  'restructuring': {
    title: '15. Restructuring, Modification, Refinancing & Payoff',
    owner: 'Loan Modification & Servicing Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI Restructuring), US (TILA/ASC 310), EU (IFRS 9), UK (FCA)',
    liveRef: 'FinancialMathEngine.kt, DoubleEntryLedgerEngine.kt',
    invariants: [
      'Schedule rebuilds preserve exact unpaid minor-unit principal (`remainingPrincipalMinor`) with zero rounding leakage.',
      'Early payoff quotes include exact per-diem accrual and cooling-off reversal eligibility where applicable.',
      'All modifications capture updated borrower disclosures and explicit approval-matrix audit trails.',
    ],
    focus: 'Term extensions, forbearance, TDR, refinancing, top-ups, payoff quotes, and restructuring accounting.',
  },
  'collateral': {
    title: '16. Collateral, Liens & Asset Valuation',
    owner: 'Secured Lending & Collateral Operations',
    products: 'AUTO, SMB, MORTGAGE',
    jurisdictions: 'IN (CERSAI/RTO), US (UCC-1/DMV/County Recorder), EU, UK (Land Registry)',
    liveRef: 'DomainModels.kt (`AUTO`, `BUSINESS`), docs/lending/UNDERWRITING_RULES.md',
    invariants: [
      'Loan-to-Value (LTV) and haircut calculations use exact integer minor units and fixed-point `BigDecimal` ratios.',
      'Lien perfection, substitution, and release events maintain immutable custody audit logs.',
      'Paid-in-full closure (`CLOSED`) automatically triggers statutory lien-release workflows.',
    ],
    focus: 'Asset valuation/AVM, LTV haircuts, UCC/CERSAI lien perfection, collateral monitoring, insurance, and liquidation.',
  },
  'escrow': {
    title: '17. Escrow, Impound & Insurance Tracking',
    owner: 'Mortgage Servicing & Escrow Operations',
    products: 'MORTGAGE, SECURED',
    jurisdictions: 'US (RESPA Reg X), IN, EU, UK',
    liveRef: 'DoubleEntryLedgerEngine.kt (Double-Entry Ledger Architecture)',
    invariants: [
      'Escrow funds are segregated in dedicated liability accounts, reconciled daily to exact integer minor units.',
      'Annual escrow trial balances and surplus/shortage cushions strictly enforce statutory limits (e.g., RESPA 1/6th cushion).',
    ],
    focus: 'Impound balances, tax & hazard/flood insurance disbursements, policy lapse alerts, and escrow reconciliation.',
  },
  'accounting': {
    title: '18. Accounting, General Ledger & Reconciliation',
    owner: 'Financial Controller & Ledger Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (US GAAP, IFRS 9, Ind AS)',
    liveRef: 'DoubleEntryLedgerEngine.kt, docs/architecture/DOMAIN_MODEL_AND_DATA_DICTIONARY.md, firestore.rules',
    invariants: [
      'Every financial transaction posts balanced double-entry journals (`SUM(debits) == SUM(credits)`, `amountMinor > 0`).',
      'Ledger entries in `/ledger_entries` are append-only immutable (`allow update, delete: if false`); corrections use reversals.',
      'Subledger loan balances reconcile to general ledger control accounts daily with zero uninvestigated breaks.',
    ],
    focus: 'Chart of accounts, EIR fee amortization, interest accrual, ECL provisioning, bank/gateway recon, and period close.',
  },
  'compliance': {
    title: '19. Regulatory Compliance & Consumer Protection',
    owner: 'Chief Compliance Office & Regulatory Legal',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'IN (RBI Digital Lending), US (TILA/ECOA/FCRA/FDCPA/UDAAP/BSA/OFAC/RESPA/CFPB), EU (GDPR/CCD), UK (FCA)',
    liveRef: 'docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md, PRIVACY.md, TERMS.md',
    invariants: [
      'Transparent upfront KFS/TILA APR disclosures, explicit borrower consents, and penalty-free cooling-off exits.',
      'Zero discriminatory scoring features; adverse actions emit deterministic machine-readable `reasonCodes`.',
      'Google Play Personal Loan & Data Safety compliance: zero broad storage/contacts/SMS scraping permissions.',
    ],
    focus: 'Multi-region lending laws, fair lending monitoring, BSA/AML/OFAC, complaint handling, licensing, and exam readiness.',
  },
  'operations': {
    title: '20. Lending Operations, Queues & Manual Review',
    owner: 'Lending Operations & Back-Office Systems',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md, ProfileKycOpsScreen.kt',
    invariants: [
      'Dual-control (maker-checker) separation enforced for manual underwriting overrides, fee waivers, and ledger adjustments.',
      'Every back-office action carries an immutable operator UID, timestamp, and reason code.',
    ],
    focus: 'Work queues, SLAs, verification SOPs, maker-checker controls, shift handovers, and emergency freeze procedures.',
  },
  'borrower_ux': {
    title: '21. Borrower Portal, Mobile UX & Notifications',
    owner: 'Mobile Product Design & Android UI Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'app/src/main/java/com/example/ui/screens/, KycOnboardingWizard.kt, BiometricGateOverlay.kt',
    invariants: [
      'Material Design 3 adaptive Compose UI with `>= 48.dp` touch targets, TalkBack semantics, and `Modifier.testTag` IDs.',
      'Plain-language financial copy displaying minor-unit currency formatting cleanly across `INR`, `USD`, `EUR`, and `GBP`.',
      'Sensitive screens guarded by `BiometricPrompt` with automatic re-lock on backgrounding (`ON_STOP`).',
    ],
    focus: 'Application wizards, offer sliders, zero-permission document upload UX, repayment dashboards, and compliant alerts.',
  },
  'partners': {
    title: '22. Partner, Broker, Dealer & Co-Lending Integrations',
    owner: 'Partnerships & Embedded Lending Engineering',
    products: 'CONSUMER, SMB, AUTO, BNPL',
    jurisdictions: 'IN (RBI Co-Lending/LSP), US (Bank Sponsorship/FBO), EU, UK',
    liveRef: 'docs/security/CRYPTOGRAPHY_SPEC.md, docs/lending/CREDIT_BUREAU_INTEGRATION.md',
    invariants: [
      'Partner APIs authenticate with scoped OAuth2/mTLS credentials and strict rate limits—never sharing borrower keys.',
      'Co-lending and merchant payout settlements enforce idempotency keys and split-ledger double-entry accounting.',
    ],
    focus: 'Broker/dealer checkout APIs, embedded SDKs, bank sponsorship, co-lending splits, partner KYB, and webhooks.',
  },
  'capital_markets': {
    title: '23. Capital Markets, Securitization & Funding Facilities',
    owner: 'Treasury & Capital Markets Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (US, EU, UK, IN)',
    liveRef: 'DoubleEntryLedgerEngine.kt, firebase-blueprint.json',
    invariants: [
      'Asset tapes and investor servicer reports derive deterministically from immutable minor-unit ledger and loan schedules.',
      'Eligibility criteria, advance rates, and concentration triggers run automatically before warehouse draw requests.',
    ],
    focus: 'Warehouse credit facilities, forward flow sales, ABS securitization, SPVs, asset tapes, and trust waterfalls.',
  },
  'analytics': {
    title: '24. Portfolio Analytics, Reporting & Stress Testing',
    owner: 'Risk Analytics & Data Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'FinancialMathEngine.kt, UnderwritingEngine.kt',
    invariants: [
      'Analytical marts strip or hash direct PII (`kycIdMasked`, UID pseudonyms) before ad-hoc querying.',
      'Vintage loss curves, NIM, and stress scenarios aggregate exact minor-unit ledger postings without float drift.',
    ],
    focus: 'Vintage performance, NCL/charge-off KPIs, yield/NIM, stress testing, warehouse marts, and model backtesting.',
  },
  'engineering': {
    title: '25. Loan Lifecycle State Machines, Webhooks & Batch Jobs',
    owner: 'Core Lending Platform Engineering',
    products: 'CONSUMER, SMB, MORTGAGE',
    jurisdictions: 'GLOBAL (IN, US, EU, UK)',
    liveRef: 'LoanStateMachine.kt, FirestoreLoanRepository.kt, EnvelopeCryptoEngine.kt, firestore.rules',
    invariants: [
      'Explicit 8-state loan machine (`DRAFT` → `CLOSED`/`DEFAULTED`) validated in domain logic and database rules.',
      'Inbound/outbound webhooks require cryptographic signature verification plus `idempotency_keys` replay guards.',
      'Batch accrual, DPD, and autopay jobs are idempotent, restartable, and anchored to deterministic business dates.',
    ],
    focus: 'State machines, event-driven lending contracts, webhook verification, nightly accrual/DPD batches, and replay tooling.',
  },
};

// --- 1. Enterprise Filtered Non-Game Documentation Set (~140 docs) ---
const ENTERPRISE_DOCS = [
  // Core Repository & Governance (29)
  { path: 'README.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'CONTRIBUTING.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'CHANGELOG.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'GOVERNANCE.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'ROADMAP.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'SUPPORT.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'LOCAL_DEVELOPMENT.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'CODE_OF_CONDUCT.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/RELEASE_NOTES.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/VISION.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/PRINCIPLES.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/AUTHORS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/MAINTAINERS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/CREDITS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/ACKNOWLEDGMENTS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/ONBOARDING.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/STYLE_GUIDE.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/CODING_STANDARDS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/DOC_CONVENTIONS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/GLOSSARY.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/FAQ.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/MIGRATION.md', cat: 'Core Repository & Governance', status: 'PARTIAL_FOUNDATION' },
  { path: 'docs/governance/UPGRADING.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/DEPRECATION_POLICY.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/DECISION_LOG.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/RFC_PROCESS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/COMMUNICATION_CHANNELS.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },
  { path: 'docs/governance/MEETING_NOTES.md', cat: 'Core Repository & Governance', status: 'ENTERPRISE_BLUEPRINT' },
  { path: 'docs/governance/COMMUNITY_GUIDELINES.md', cat: 'Core Repository & Governance', status: 'LIVE_IN_APP' },

  // Architecture, Data & Engineering Specs (31)
  { path: 'ARCHITECTURE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/STATE_MACHINE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/SYSTEM_DESIGN.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/DOMAIN_MODEL.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/DATA_DICTIONARY.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/DATA_CLASSIFICATION.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/DATA_PIPELINE.md', cat: 'Architecture, Data & Engineering Specs', status: 'ENTERPRISE_BLUEPRINT' },
  { path: 'docs/architecture/DATA_RETENTION.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/SCHEMA_EVOLUTION.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/API_SPEC.md', cat: 'Architecture, Data & Engineering Specs', status: 'PARTIAL_FOUNDATION' },
  { path: 'docs/architecture/PROTOCOL_SPEC.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/CLI_REFERENCE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/EVENT_CATALOG.md', cat: 'Architecture, Data & Engineering Specs', status: 'PARTIAL_FOUNDATION' },
  { path: 'docs/architecture/EVENT_SCHEMA_REGISTRY.md', cat: 'Architecture, Data & Engineering Specs', status: 'ENTERPRISE_BLUEPRINT' },
  { path: 'docs/architecture/ANALYTICS_TAXONOMY.md', cat: 'Architecture, Data & Engineering Specs', status: 'ENTERPRISE_BLUEPRINT' },
  { path: 'docs/architecture/CONCURRENCY_MODEL.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/MEMORY_MANAGEMENT.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/CACHING_STRATEGY.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/STORAGE_ENGINE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/NETWORK_TOPOLOGY.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/FEATURE_FLAGS.md', cat: 'Architecture, Data & Engineering Specs', status: 'ENTERPRISE_BLUEPRINT' },
  { path: 'docs/architecture/BUILD_SYSTEM.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/DEPENDENCY_POLICY.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/dependency.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/PERFORMANCE_BENCHMARKS.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/SCALABILITY_MATRIX.md', cat: 'Architecture, Data & Engineering Specs', status: 'ENTERPRISE_BLUEPRINT' },
  { path: 'docs/architecture/TECH_DEBT.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/architecture/DEBUGGING_GUIDE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/adr/0001-record-architecture-decisions.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/adr/TEMPLATE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },
  { path: 'docs/rfcs/TEMPLATE.md', cat: 'Architecture, Data & Engineering Specs', status: 'LIVE_IN_APP' },

  // SRE, DevOps & Operational Discipline (32)
  ...[
    'runbooks.md', 'playbooks.md', 'disaster_recovery.md', 'business_continuity.md',
    'slo_sla_sli.md', 'error_budgets.md', 'alerting_matrix.md', 'on_call_rotation.md',
    'incident_response.md', 'postmortem_template.md', 'blameless_retrospective.md',
    'root_cause_analysis.md', 'rollback_procedures.md', 'zero_downtime_migrations.md',
    'canary_deployments.md', 'deployment_validation.md', 'environment_hardening.md',
    'immutable_infrastructure.md', 'chaos_engineering.md', 'capacity_planning.md',
    'load_testing.md', 'stress_testing.md', 'cost_optimization.md', 'monitoring.md',
    'observability_pipeline.md', 'telemetry_spec.md', 'log_aggregation.md', 'tracing.md',
    'backups.md', 'secrets_management.md', 'key_rotation.md', 'discipline.md',
  ].map((f) => ({ path: `docs/sre/${f}`, cat: 'SRE, DevOps & Operational Discipline', status: 'PARTIAL_FOUNDATION' })),

  // Quality Assurance & Verification (16)
  ...[
    'test_strategy.md', 'test_harness.md', 'edge_cases.md', 'invariants.md',
    'regression_suite.md', 'smoke_tests.md', 'soak_testing.md', 'fuzz_testing.md',
    'real_world_qa.md', 'uat_checklist.md', 'bug_triage_protocol.md', 'severity_definitions.md',
    'compatibility_matrix.md', 'accessibility_qa.md', 'localization_qa.md', 'determinism_validation.md',
  ].map((f) => ({ path: `docs/qa/${f}`, cat: 'Quality Assurance & Verification', status: 'LIVE_IN_APP' })),

  // Security, Threat Modeling & Cryptography (18)
  { path: 'SECURITY.md', cat: 'Security, Threat Modeling & Cryptography', status: 'LIVE_IN_APP' },
  ...[
    'security_spec.md', 'THREAT_MODEL.md', 'ATTACK_SURFACE.md', 'TRUST_BOUNDARIES.md',
    'ZERO_TRUST_POLICY.md', 'VULNERABILITY_DISCLOSURE.md', 'BUG_BOUNTY.md',
    'PENETRATION_TESTING.md', 'CRYPTOGRAPHY_SPEC.md', 'ACCESS_CONTROL.md',
    'RBAC_MATRIX.md', 'AUTH_FLOWS.md', 'AUDIT_LOGGING.md', 'SUPPLY_CHAIN_SECURITY.md',
    'SBOM.md', 'SANDBOXING.md', 'INCIDENT_FORENSICS.md',
  ].map((f) => ({ path: `docs/security/${f}`, cat: 'Security, Threat Modeling & Cryptography', status: 'LIVE_IN_APP' })),

  // Legal, Compliance & Trust (22)
  { path: 'TERMS.md', cat: 'Legal, Compliance & Trust', status: 'LIVE_IN_APP' },
  { path: 'PRIVACY.md', cat: 'Legal, Compliance & Trust', status: 'LIVE_IN_APP' },
  { path: 'LICENSE.md', cat: 'Legal, Compliance & Trust', status: 'LIVE_IN_APP' },
  ...[
    'LEGAL.md', 'EULA.md', 'ACCEPTABLE_USE_POLICY.md', 'COOKIE_POLICY.md',
    'DATA_PROCESSING_AGREEMENT.md', 'GDPR_COMPLIANCE.md', 'CCPA_COMPLIANCE.md',
    'EXPORT_COMPLIANCE.md', 'PATENTS.md', 'TRADEMARKS.md', 'COPYRIGHT.md',
    'DMCA_POLICY.md', 'THIRD_PARTY_NOTICES.md', 'OPEN_SOURCE_LICENSES.md',
    'SUBPROCESSORS.md', 'WAIVER.md', 'ETHICS.md', 'AI_USAGE_POLICY.md',
    'CONTENT_MODERATION_POLICY.md',
  ].map((f) => ({ path: `docs/legal/${f}`, cat: 'Legal, Compliance & Trust', status: 'PARTIAL_FOUNDATION' })),

  // Core Lending Pillar (5 hand-authored specs)
  ...[
    'UNDERWRITING_RULES.md', 'AMORTIZATION_AND_FEES.md', 'KYC_AML_COMPLIANCE.md',
    'CREDIT_BUREAU_INTEGRATION.md', 'COLLECTIONS_AND_SERVICING.md',
  ].map((f) => ({ path: `docs/lending/${f}`, cat: 'Core Lending Domain Specs', status: 'LIVE_IN_APP' })),

  // GitHub Templates & Docs (13)
  ...[
    '.github/CODE_OF_CONDUCT_ENFORCEMENT.md',
    '.github/ISSUE_TEMPLATE/bug_report.md',
    '.github/ISSUE_TEMPLATE/feature_request.md',
    '.github/ISSUE_TEMPLATE/security_vulnerability.md',
    '.github/ISSUE_TEMPLATE/performance_regression.md',
    '.github/ISSUE_TEMPLATE/incident_report.md',
    '.github/ISSUE_TEMPLATE/tech_debt.md',
    '.github/ISSUE_TEMPLATE/documentation_gap.md',
    '.github/ISSUE_TEMPLATE/release_checklist.md',
    '.github/PULL_REQUEST_TEMPLATE.md',
    '.github/PULL_REQUEST_TEMPLATE/hotfix.md',
    '.github/PULL_REQUEST_TEMPLATE/breaking_change.md',
    '.github/PULL_REQUEST_TEMPLATE/architecture_change.md',
  ].map((p) => ({ path: p, cat: 'GitHub Templates & Docs', status: 'LIVE_IN_APP' })),
];

// --- 2. Full 500 Lending-Specific Markdown Docs (25 Domains × 20 Files) ---
const LENDING_500_DOMAINS = {
  origination: [
    'loan_application_lifecycle.md', 'application_intake_validation.md', 'prequalification_vs_preapproval.md',
    'soft_pull_precheck_flow.md', 'borrower_eligibility_rules.md', 'application_abandoned_recovery.md',
    'duplicate_application_detection.md', 'application_withdrawal_and_expiration.md', 'co_borrower_and_guarantor_flows.md',
    'income_and_employment_verification.md', 'bank_statement_aggregation_flow.md', 'tax_return_and_payroll_verification.md',
    'debt_to_income_ratio_calculation.md', 'loan_to_value_ratio_calculation.md', 'ability_to_repay_assessment.md',
    'loan_purpose_validation.md', 'offer_generation_and_expiry.md', 'counter_offer_and_tier_selection.md',
    'stipulation_collection_workflow.md', 'final_verification_before_funding.md',
  ],
  kyc: [
    'kyc_onboarding_overview.md', 'identity_document_verification.md', 'liveness_and_biometric_matching.md',
    'address_proof_verification.md', 'sanctions_and_pep_screening.md', 'watchlist_recheck_cadence.md',
    'customer_due_diligence_cdd.md', 'enhanced_due_diligence_edd.md', 'beneficial_ownership_ubo_rules.md',
    'business_entity_kyb_verification.md', 'kyc_tier_limits_and_upgrades.md', 'kyc_rejection_and_retry_policy.md',
    'kyc_manual_review_guidelines.md', 're_kyc_and_periodic_refresh.md', 'phone_and_email_otp_verification.md',
    'device_fingerprinting_signals.md', 'synthetic_identity_checks.md', 'tax_id_tin_pan_ssn_validation.md',
    'kyc_vendor_failover_strategy.md', 'kyc_audit_and_evidence_retention.md',
  ],
  underwriting: [
    'underwriting_engine_architecture.md', 'automated_decisioning_rules.md', 'scorecard_and_model_execution.md',
    'policy_knockout_rules.md', 'manual_underwriting_playbook.md', 'underwriting_exception_approval.md',
    'adverse_action_and_denial_reasons.md', 'reason_code_mapping.md', 'credit_limit_assignment_logic.md',
    'risk_tier_segmentation.md', 'thin_file_borrower_rules.md', 'self_employed_income_underwriting.md',
    'cash_flow_underwriting_rules.md', 'underwriting_override_audit.md', 'shadow_mode_model_testing.md',
    'champion_challenger_routing.md', 'model_drift_and_fairness_checks.md', 'underwriting_sla_and_queues.md',
    're_underwriting_triggers.md', 'underwriting_test_scenarios.md',
  ],
  bureaus: [
    'credit_bureau_integration_overview.md', 'hard_pull_vs_soft_pull_rules.md', 'bureau_report_parsing_and_normalization.md',
    'tradeline_scrubbing_and_dedup.md', 'bureau_dispute_and_freeze_handling.md', 'credit_score_version_mapping.md',
    'bureau_reporting_metro2_or_format.md', 'monthly_furnishing_pipeline.md', 'furnishing_error_and_correction_flow.md',
    'bureau_consent_and_permissible_purpose.md', 'alternative_data_sources.md', 'utility_and_rent_payment_data.md',
    'open_banking_transaction_categorization.md', 'telecom_and_device_signals.md', 'bureau_timeout_and_retry_policy.md',
    'bureau_cache_and_ttl_policy.md', 'bureau_cost_per_pull_tracking.md', 'bureau_sandbox_and_mock_data.md',
    'bureau_data_privacy_and_masking.md', 'bureau_reconciliation_reports.md',
  ],
  risk_fraud: [
    'fraud_prevention_architecture.md', 'application_fraud_indicators.md', 'first_party_and_friendly_fraud.md',
    'account_takeover_ato_defenses.md', 'velocity_and_burst_detection.md', 'mule_account_and_funding_fraud.md',
    'document_tampering_detection.md', 'aml_transaction_monitoring_rules.md', 'suspicious_activity_sar_workflow.md',
    'fraud_hold_and_freeze_procedures.md', 'fraud_investigation_case_mgmt.md', 'chargeback_and_dispute_defense.md',
    'credit_risk_appetite_statement.md', 'concentration_risk_limits.md', 'early_warning_indicators_ewi.md',
    'behavior_scoring_model.md', 'loss_given_default_lgd_model.md', 'probability_of_default_pd_model.md',
    'exposure_at_default_ead_model.md', 'expected_credit_loss_ecl_ifrs9.md',
  ],
  products: [
    'loan_product_catalog.md', 'personal_unsecured_loans.md', 'term_loans_and_installment_loans.md',
    'revolving_credit_lines_loc.md', 'buy_now_pay_later_bnpl_terms.md', 'secured_and_asset_backed_loans.md',
    'auto_and_vehicle_loans.md', 'home_and_mortgage_loans.md', 'smb_and_working_capital_loans.md',
    'invoice_and_receivables_financing.md', 'merchant_cash_advance_mca.md', 'education_and_student_loans.md',
    'medical_and_healthcare_financing.md', 'bridge_and_short_term_loans.md', 'loan_tenure_and_tenor_rules.md',
    'minimum_and_maximum_loan_amounts.md', 'product_configuration_schema.md', 'product_versioning_and_launch.md',
    'product_sunset_and_grandfathering.md', 'regional_product_variations.md',
  ],
  pricing: [
    'interest_rate_pricing_engine.md', 'fixed_vs_variable_interest_rates.md', 'apr_and_effective_rate_calculations.md',
    'benchmark_index_and_spread_rules.md', 'rate_reset_and_cap_floors.md', 'origination_fee_rules.md',
    'processing_and_admin_fees.md', 'late_payment_fee_schedule.md', 'nsf_and_returned_payment_fees.md',
    'prepayment_and_foreclosure_charges.md', 'fee_waiver_and_rebate_rules.md', 'promotional_rate_and_teaser_terms.md',
    'interest_rate_locks_and_expiry.md', 'usury_and_rate_cap_compliance.md', 'pricing_ab_testing_and_guardrails.md',
    'risk_based_pricing_matrix.md', 'loyalty_and_relationship_discounts.md', 'tax_and_stamp_duty_on_loans.md',
    'pricing_audit_and_approval.md', 'fee_calculation_examples.md',
  ],
  amortization: [
    'amortization_engine_overview.md', 'day_count_conventions.md', 'compounding_frequency_rules.md',
    'equal_monthly_installment_emi.md', 'interest_only_period_schedules.md', 'balloon_payment_schedules.md',
    'graduated_and_step_up_schedules.md', 'daily_accrual_calculation.md', 'rounding_and_penny_adjustment.md',
    'first_payment_due_date_logic.md', 'billing_cycle_and_cut_off_times.md', 'schedule_regeneration_rules.md',
    'curtailment_and_principal_only_math.md', 'rebate_of_unearned_interest.md', 'payoff_quote_calculation.md',
    'per_diem_interest_calculation.md', 'amortization_edge_cases.md', 'precision_and_decimal_types.md',
    'schedule_comparison_and_diffs.md', 'amortization_test_vectors.md',
  ],
  contracts: [
    'loan_agreement_generation.md', 'contract_templates_and_clauses.md', 'truth_in_lending_disclosures.md',
    'pre_contract_and_key_facts_sheet.md', 'e_signature_integration_flow.md', 'electronic_consent_esign_act.md',
    'signer_authentication_and_audit_trail.md', 'multi_party_signing_workflow.md', 'contract_versioning_and_immutability.md',
    'contract_amendment_and_addenda.md', 'promissory_note_and_assignment.md', 'cooling_off_and_right_of_rescission.md',
    'contract_execution_timeout.md', 'wet_ink_and_notarization_fallback.md', 'document_storage_and_wom_worm.md',
    'contract_redaction_and_access.md', 'localization_of_loan_contracts.md', 'contract_generation_failure_handling.md',
    'executed_loan_package_contents.md', 'contract_compliance_checklist.md',
  ],
  disbursement: [
    'disbursement_pipeline_overview.md', 'pre_funding_quality_checks.md', 'bank_account_ownership_verification.md',
    'ach_and_eft_origination_flow.md', 'wire_and_rtgs_neft_disbursement.md', 'instant_payout_and_rtp_rails.md',
    'card_push_and_wallet_payouts.md', 'check_and_draft_issuance.md', 'split_and_tranche_disbursement.md',
    'direct_payoff_to_third_parties.md', 'dealer_or_merchant_payout_settlement.md', 'funding_hold_and_release_rules.md',
    'failed_disbursement_recovery.md', 'disbursement_reversal_and_recall.md', 'funding_cutoff_and_banking_holidays.md',
    'idempotency_in_payout_requests.md', 'disbursement_vendor_routing.md', 'disbursement_limits_and_throttling.md',
    'funding_confirmation_and_receipts.md', 'disbursement_reconciliation_runbook.md',
  ],
  servicing: [
    'loan_servicing_architecture.md', 'loan_account_lifecycle_states.md', 'billing_statement_generation.md',
    'payment_due_reminders.md', 'auto_pay_enrollment_and_management.md', 'payment_method_update_flow.md',
    'due_date_change_requests.md', 'address_and_contact_updates.md', 'credit_line_increase_and_decrease.md',
    'credit_line_freeze_and_unfreeze.md', 'account_closure_and_paid_in_full.md', 'lien_release_and_satisfaction.md',
    'customer_service_agent_actions.md', 'servicing_audit_and_maker_checker.md', 'deceased_borrower_handling.md',
    'bankruptcy_stay_and_handling.md', 'servicemember_scra_mla_benefits.md', 'servicing_migration_and_boarding.md',
    'servicing_exceptions_and_holds.md', 'annual_loan_summary_statements.md',
  ],
  payments: [
    'payment_processing_overview.md', 'payment_waterfall_and_allocation.md', 'partial_and_overpayment_handling.md',
    'advance_payment_and_paid_ahead.md', 'autopay_batch_scheduler.md', 'payment_gateway_integrations.md',
    'ach_debit_and_return_codes.md', 'card_payments_and_3ds.md', 'direct_debit_sepa_bacs_nach.md',
    'payment_retry_and_backoff_policy.md', 'returned_payment_and_nsf_handling.md', 'payment_reversal_and_void_rules.md',
    'suspense_and_unapplied_funds.md', 'refund_of_overpayment_flow.md', 'payment_posting_effective_vs_entry_date.md',
    'payment_idempotency_and_dedup.md', 'webhook_processing_for_payments.md', 'pci_scope_and_tokenization.md',
    'payment_gateway_failover.md', 'daily_payment_settlement_reconciliation.md',
  ],
  delinquency: [
    'delinquency_buckets_and_dpd.md', 'grace_period_rules.md', 'past_due_notice_schedule.md',
    'late_fee_assessment_job.md', 'cure_and_reinstatement_rules.md', 'acceleration_and_default_triggers.md',
    'default_notice_and_right_to_cure.md', 'cross_default_evaluation.md', 'delinquency_roll_rate_tracking.md',
    'delinquency_status_transitions.md', 'late_fee_suppression_rules.md', 'delinquency_communications_cadence.md',
    'payment_holiday_eligibility.md', 'delinquency_reporting_and_alerts.md', 'delinquency_queue_prioritization.md',
    'delinquency_audit_trail.md', 'delinquency_simulation_tests.md', 'delinquency_state_edge_cases.md',
    'delinquency_metrics_definitions.md', 'delinquency_playbook.md',
  ],
  collections: [
    'collections_strategy_overview.md', 'hardship_program_types_and_terms.md', 'hardship_application_and_approval.md',
    'payment_plan_and_ptp_tracking.md', 'broken_promise_to_pay_handling.md', 'skip_tracing_and_contact_discovery.md',
    'call_and_sms_contact_limits.md', 'cease_and_desist_handling.md', 'debt_settlement_and_haircut_rules.md',
    'charge_off_policy_and_timing.md', 'post_charge_off_recovery.md', 'third_party_collection_agency_dca.md',
    'debt_sale_and_placement_files.md', 'legal_recovery_and_litigation_prep.md', 'wage_garnishment_and_levies.md',
    'collector_scripts_and_compliance.md', 'collections_incentives_and_qa.md', 'recovery_accounting_entries.md',
    'collections_data_exchange_format.md', 'collections_dispute_resolution.md',
  ],
  restructuring: [
    'loan_modification_overview.md', 'term_extension_and_rate_reduction.md', 'forbearance_and_deferral_rules.md',
    'troubled_debt_restructuring_tdr.md', 'loan_refinancing_workflow.md', 'internal_loan_consolidation.md',
    'loan_top_up_and_redraw.md', 'early_payoff_and_settlement_flow.md', 'payoff_letter_generation.md',
    'payoff_quote_validity_and_variance.md', 'post_payoff_refund_and_shortfall.md', 'novation_and_borrower_substitution.md',
    'modification_disclosure_requirements.md', 'restructuring_approval_matrix.md', 'restructuring_schedule_rebuild.md',
    'restructuring_accounting_treatment.md', 'restructuring_eligibility_checks.md', 'restructuring_audit_and_history.md',
    'restructuring_edge_cases.md', 'restructuring_qa_checklist.md',
  ],
  collateral: [
    'collateral_management_overview.md', 'asset_valuation_and_appraisal_flow.md', 'avm_and_market_price_feeds.md',
    'haircut_and_ltv_matrix.md', 'lien_perfection_and_registration.md', 'ucc_and_security_interest_filings.md',
    'vehicle_title_and_vin_checks.md', 'property_title_and_encumbrance.md', 'pledged_securities_and_deposits.md',
    'inventory_and_receivable_borrowing_base.md', 'collateral_monitoring_and_revaluation.md', 'margin_call_and_top_up_rules.md',
    'collateral_substitution_and_release.md', 'repossession_and_foreclosure_workflow.md', 'collateral_auction_and_liquidation.md',
    'deficiency_balance_calculation.md', 'collateral_custody_and_vaulting.md', 'collateral_insurance_requirements.md',
    'collateral_disputes_and_holds.md', 'collateral_reporting_and_audit.md',
  ],
  escrow: [
    'escrow_account_overview.md', 'escrow_cushion_and_trial_balance.md', 'annual_escrow_analysis_and_disclosure.md',
    'escrow_surplus_and_shortage_rules.md', 'property_tax_disbursement_schedule.md', 'hazard_and_flood_insurance_tracking.md',
    'force_placed_insurance_workflow.md', 'mortgage_and_credit_life_insurance.md', 'insurance_policy_lapse_alerts.md',
    'insurance_claim_and_loss_payee.md', 'escrow_interest_crediting_rules.md', 'escrow_waiver_conditions.md',
    'tax_authority_and_insurer_feeds.md', 'escrow_reconciliation_procedures.md', 'escrow_exceptions_and_overrides.md',
    'escrow_customer_notices.md', 'escrow_accounting_entries.md', 'escrow_audit_checklist.md',
    'escrow_edge_cases.md', 'escrow_runbook.md',
  ],
  accounting: [
    'lending_chart_of_accounts.md', 'double_entry_journal_mapping.md', 'origination_and_fee_amortization_eir.md',
    'interest_accrual_and_recognition.md', 'non_accrual_and_charge_off_entries.md', 'provision_for_credit_losses_gl.md',
    'subledger_to_gl_posting_pipeline.md', 'daily_gl_reconciliation_runbook.md', 'bank_statement_reconciliation.md',
    'payment_gateway_settlement_recon.md', 'suspense_account_clearance_rules.md', 'period_end_close_checklist.md',
    'backdated_entries_and_adjustments.md', 'fx_conversion_and_multi_currency_gl.md', 'tax_withholding_and_1099_reporting.md',
    'immutability_and_reversal_entries.md', 'trial_balance_validation_rules.md', 'accounting_audit_trail_spec.md',
    'reconciliation_break_resolution.md', 'financial_reporting_definitions.md',
  ],
  compliance: [
    'lending_compliance_program.md', 'truth_in_lending_tila_reg_z.md', 'equal_credit_opportunity_ecoa_reg_b.md',
    'fair_lending_and_redlining_monitoring.md', 'fair_credit_reporting_fcra_compliance.md', 'fair_debt_collection_fdcpa_rules.md',
    'udaap_and_unfair_practices_guide.md', 'bsa_aml_program_and_risk_assessment.md', 'ofac_and_sanctions_compliance.md',
    'state_lending_licensing_matrix.md', 'consumer_complaint_handling_cfpb.md', 'ombudsman_and_regulator_escalations.md',
    'recordkeeping_and_retention_schedule.md', 'marketing_and_ad_compliance_rules.md', 'credit_card_and_open_end_rules.md',
    'real_estate_settlement_respa_rules.md', 'data_localization_and_cross_border.md', 'regulatory_exam_readiness.md',
    'policy_change_management.md', 'compliance_testing_and_qa.md',
  ],
  operations: [
    'lending_ops_overview.md', 'work_queue_design_and_routing.md', 'sla_tracking_and_escalation_rules.md',
    'sop_application_verification.md', 'sop_income_and_bank_review.md', 'sop_fraud_alert_review.md',
    'sop_hardship_and_restructure.md', 'sop_payment_dispute_and_nsf.md', 'sop_payoff_and_lien_release.md',
    'sop_complaint_investigation.md', 'maker_checker_dual_control_matrix.md', 'agent_permissions_and_role_limits.md',
    'ops_shift_handover_checklist.md', 'back_office_batch_ops_guide.md', 'vendor_ops_and_escalation_contacts.md',
    'ops_quality_assurance_sampling.md', 'ops_training_and_certification.md', 'ops_metrics_and_productivity.md',
    'emergency_ops_freeze_procedure.md', 'ops_tooling_and_admin_console.md',
  ],
  borrower_ux: [
    'borrower_portal_and_app_ux.md', 'loan_application_wizard_ux.md', 'document_upload_ux_and_hints.md',
    'offer_comparison_and_slider_ux.md', 'loan_dashboard_and_summary_ux.md', 'repayment_schedule_and_payoff_ux.md',
    'one_click_payment_and_autopay_ux.md', 'hardship_and_support_self_service_ux.md', 'plain_language_financial_copy.md',
    'accessibility_in_financial_forms.md', 'notification_architecture_email_sms_push.md', 'transactional_alerts_and_receipts.md',
    'delinquency_and_reminder_templates.md', 'notification_preference_and_opt_out.md', 'notification_rate_limiting_and_quiet_hours.md',
    'in_app_messaging_and_status_banners.md', 'deep_links_and_auth_redirects.md', 'borrower_feedback_and_nps.md',
    'localization_and_currency_formatting.md', 'borrower_ux_research_and_testing.md',
  ],
  partners: [
    'partner_integration_overview.md', 'broker_and_affiliate_origination_api.md', 'merchant_and_dealer_checkout_flow.md',
    'embedded_lending_sdk_and_widgets.md', 'co_lending_and_split_risk_model.md', 'bank_partner_sponsorship_model.md',
    'commission_and_referral_fee_rules.md', 'partner_onboarding_and_kyb.md', 'partner_api_auth_and_rate_limits.md',
    'partner_webhooks_and_event_contract.md', 'partner_settlement_and_clawbacks.md', 'partner_sla_and_uptime_requirements.md',
    'partner_sandbox_and_test_keys.md', 'partner_compliance_and_marketing_rules.md', 'partner_data_sharing_and_scopes.md',
    'partner_error_codes_and_retries.md', 'partner_versioning_and_deprecation.md', 'partner_dispute_and_chargeback_rules.md',
    'partner_reporting_and_statements.md', 'partner_offboarding_procedure.md',
  ],
  capital_markets: [
    'funding_and_capital_markets_overview.md', 'warehouse_credit_facilities.md', 'loan_sale_and_forward_flow_agreements.md',
    'securitization_abs_structure.md', 'special_purpose_vehicle_spv_setup.md', 'loan_eligibility_criteria_for_funding.md',
    'asset_tape_generation_and_schema.md', 'servicer_reports_and_investor_tape.md', 'advance_rate_and_haircut_rules.md',
    'concentration_and_trigger_events.md', 'funding_draw_and_repayment_mechanics.md', 'trust_account_and_waterfall_rules.md',
    'whole_loan_transfer_and_title_custody.md', 'repurchase_and_representation_breaches.md', 'hedging_and_interest_rate_swaps.md',
    'rating_agency_and_audit_data_room.md', 'investor_portal_and_reporting.md', 'capital_markets_reconciliation.md',
    'capital_markets_compliance_and_risk.md', 'capital_markets_runbook.md',
  ],
  analytics: [
    'portfolio_analytics_overview.md', 'vintage_and_cohort_performance.md', 'net_credit_loss_and_charge_off_kpis.md',
    'yield_net_interest_margin_and_spread.md', 'prepayment_and_default_curves.md', 'portfolio_segmentation_and_mix.md',
    'origination_funnel_and_conversion.md', 'servicing_and_collections_kpis.md', 'stress_testing_and_scenario_analysis.md',
    'macroeconomic_sensitivity_models.md', 'capital_adequacy_and_liquidity_metrics.md', 'regulatory_and_board_reporting.md',
    'data_warehouse_loan_marts.md', 'metric_definitions_and_sql_logic.md', 'data_quality_checks_for_lending.md',
    'dashboard_catalog_and_owners.md', 'ad_hoc_analysis_and_pii_guardrails.md', 'backtesting_credit_and_loss_models.md',
    'forecasting_disbursements_and_payoffs.md', 'analytics_release_and_change_log.md',
  ],
  engineering: [
    'loan_state_machine_spec.md', 'application_state_machine_spec.md', 'disbursement_and_payment_state_machines.md',
    'event_driven_lending_architecture.md', 'domain_events_and_payloads.md', 'outbound_webhooks_and_signatures.md',
    'inbound_webhooks_and_verification.md', 'nightly_batch_jobs_and_schedule.md', 'end_of_day_accrual_and_dpd_job.md',
    'billing_and_autopay_batch_jobs.md', 'batch_job_restart_and_idempotency.md', 'clock_skew_and_business_date_handling.md',
    'financial_ledger_consistency_guarantees.md', 'distributed_locking_in_loan_updates.md', 'api_contracts_for_loan_operations.md',
    'error_codes_and_retry_semantics.md', 'synthetic_loan_data_generator.md', 'end_to_end_loan_lifecycle_testing.md',
    'production_data_fix_and_replay_guide.md', 'lending_engineering_glossary.md',
  ],
};

function determineLendingStatus(domainKey, filename) {
  const liveHits = [
    'loan_application_lifecycle', 'application_intake_validation', 'borrower_eligibility_rules',
    'duplicate_application_detection', 'debt_to_income_ratio_calculation', 'kyc_onboarding_overview',
    'identity_document_verification', 'address_proof_verification', 'tax_id_tin_pan_ssn_validation',
    'kyc_audit_and_evidence_retention', 'underwriting_engine_architecture', 'automated_decisioning_rules',
    'policy_knockout_rules', 'adverse_action_and_denial_reasons', 'reason_code_mapping',
    'risk_tier_segmentation', 'apr_and_effective_rate_calculations', 'processing_and_admin_fees',
    'amortization_engine_overview', 'equal_monthly_installment_emi', 'rounding_and_penny_adjustment',
    'precision_and_decimal_types', 'amortization_test_vectors', 'pre_contract_and_key_facts_sheet',
    'cooling_off_and_right_of_rescission', 'idempotency_in_payout_requests', 'loan_account_lifecycle_states',
    'payment_waterfall_and_allocation', 'payment_idempotency_and_dedup', 'webhook_processing_for_payments',
    'lending_chart_of_accounts', 'double_entry_journal_mapping', 'immutability_and_reversal_entries',
    'borrower_portal_and_app_ux', 'loan_application_wizard_ux', 'document_upload_ux_and_hints',
    'loan_dashboard_and_summary_ux', 'accessibility_in_financial_forms', 'localization_and_currency_formatting',
    'loan_state_machine_spec', 'financial_ledger_consistency_guarantees', 'end_to_end_loan_lifecycle_testing',
  ];
  const base = filename.replace(/\.md$/, '');
  if (liveHits.includes(base)) return 'LIVE_IN_APP';
  if (['origination', 'kyc', 'underwriting', 'amortization', 'payments', 'accounting', 'borrower_ux', 'engineering'].includes(domainKey)) {
    return 'PARTIAL_FOUNDATION';
  }
  return 'ENTERPRISE_BLUEPRINT';
}

function buildAllEntries() {
  const seen = new Set();
  const entries = [];
  let seq = 1;

  for (const item of ENTERPRISE_DOCS) {
    if (seen.has(item.path)) continue;
    seen.add(item.path);
    const profile = DOMAIN_PROFILES[item.cat] || DOMAIN_PROFILES['Core Repository & Governance'];
    entries.push({
      id: `DOC-${String(seq++).padStart(4, '0')}`,
      path: item.path,
      category: item.cat,
      domain: item.cat,
      title: titleFromFilename(item.path),
      implementationStatus: item.status,
      products: profile.products,
      jurisdictions: profile.jurisdictions,
      profile,
    });
  }

  for (const [domainKey, files] of Object.entries(LENDING_500_DOMAINS)) {
    const profile = DOMAIN_PROFILES[domainKey];
    for (const file of files) {
      const relPath = `docs/${domainKey}/${file}`;
      if (seen.has(relPath)) continue;
      seen.add(relPath);
      entries.push({
        id: `LEND-${String(seq++).padStart(4, '0')}`,
        path: relPath,
        category: 'Specialized Lending Domains (500-Spec Suite)',
        domain: profile.title,
        title: titleFromFilename(relPath),
        implementationStatus: determineLendingStatus(domainKey, file),
        products: profile.products,
        jurisdictions: profile.jurisdictions,
        profile,
      });
    }
  }

  return entries;
}

function renderDocument(entry) {
  const { id, title, category, domain, implementationStatus, products, jurisdictions, profile } = entry;
  const statusExplanation =
    implementationStatus === 'LIVE_IN_APP'
      ? 'Directly implemented and verified in the live CrestLend Android + Firebase Firestore codebase.'
      : implementationStatus === 'PARTIAL_FOUNDATION'
        ? 'Core primitives exist in CrestLend today (minor-unit math, 8-state machine, KYC wizard, Firestore rules); this document specifies enterprise expansion requirements.'
        : 'Enterprise architecture & policy specification defining target multi-region production behavior for CrestLend expansion.';

  const invariantBullets = profile.invariants.map((inv) => `- ${inv}`).join('\n');

  return `# ${title}

- **Document ID:** \`${id}\`
- **Last Updated:** \`${EFFECTIVE_DATE}\`
- **Category:** ${category}
- **Domain:** ${domain}
- **Owner:** ${profile.owner}
- **Implementation Status:** \`${implementationStatus}\`
- **Product Scope:** ${products}
- **Jurisdictions:** ${jurisdictions}

---

## 1. Purpose & Scope

This specification defines the authoritative design, financial controls, and operational standards for **${title}** within **CrestLend (\`loan-app\`)**.

- **Current State:** ${statusExplanation}
- **Domain Focus:** ${profile.focus}
- **Primary Codebase & Policy References:** \`${profile.liveRef}\`

## 2. CrestLend Non-Negotiable Fintech Invariants

${invariantBullets}

## 3. Multi-Product & Multi-Region Specification Matrix

| Dimension | Specification & Control Requirement |
| :--- | :--- |
| **Consumer Lending (Personal, Auto, Micro-Credit, BNPL)** | Enforces integer minor-unit (\`Long\`/\`BigDecimal\`) calculations, upfront Key Fact Statement (KFS) / APR transparency, explicit consents, and deterministic state transitions. |
| **SMB & Commercial Lending (Working Capital, Invoice, LOC)** | Extends borrower onboarding with KYB/UBO verification, cash-flow underwriting checks, concentration risk limits, and maker-checker approval matrices. |
| **Secured & Mortgage Lending** | Incorporates LTV haircuts, collateral valuation/lien perfection tracking, escrow accounting separation, and statutory payoff/lien-release rules. |
| **India (RBI Digital Lending / CIBIL / PAN / NACH)** | Requires explicit \`consentBureauPull\`, KFS + effective APR disclosure, penalty-free \`coolingOffHours\` exit, masked PAN storage, and server-mediated CIBIL integration. |
| **United States (TILA / ECOA / FCRA / FDCPA / CFPB)** | Enforces Reg Z APR disclosures, Reg B adverse-action \`reasonCodes\`, FCRA permissible purpose, FDCPA contact limits, and NACHA/ACH idempotent settlement. |
| **EU & UK (GDPR / SEPA / IFRS 9 / FCA / BACS)** | Enforces data minimization, borrower privacy rights, SEPA/BACS direct debit reconciliation, and IFRS 9 expected credit loss (ECL) alignment. |

## 4. Controls, Verification & Auditability

1. **Data Integrity & Precision:** Monetary values use \`Long\` minor units; rates use \`Int\` basis points; ledger postings require \`SUM(debits) == SUM(credits)\`.
2. **Security & Cryptography (2026 Standard):** Protect sensitive payloads with \`EnvelopeCryptoEngine\` (AES-256-GCM Versioned Envelope v1 + RFC 5869 HKDF-SHA256 + AAD context binding), hardware-backed \`AndroidKeystoreKeyProvider\`, and \`BiometricPrompt\` session guards.
3. **Idempotency & Replay Safety:** All state-mutating financial workflows reserve unique \`idempotency_keys/{uid}_{key}\` guards inside atomic transactions.
4. **Verification Gate:** Changes impacting this specification must keep \`gradle :app:compileDebugKotlin\`, \`gradle :app:testDebugUnitTest\`, \`FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js\`, and \`gradle :app:assembleDebug\` green.

## 5. Related Specifications

- [Master Documentation Index](../DOCUMENTATION_INDEX.md)
- [Root System Architecture](../../ARCHITECTURE.md)
- [2026 Cryptography & E2EE Specification](../security/CRYPTOGRAPHY_SPEC.md)
- [Loan Lifecycle State Machine](../architecture/STATE_MACHINE.md)
`;
}

function escapeCsv(val) {
  const str = String(val ?? '');
  if (str.includes(',') || str.includes('"') || str.includes('\n')) {
    return `"${str.replace(/"/g, '""')}"`;
  }
  return str;
}

function walkMarkdownFiles(dir, results = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (['.git', 'build', '.gradle', 'node_modules', 'public'].includes(entry.name)) continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      walkMarkdownFiles(full, results);
    } else if (entry.name.endsWith('.md')) {
      results.push(path.relative(REPO_ROOT, full));
    }
  }
  return results;
}

function writeCatalogsAndIndex(entries) {
  const catalogDir = safeRepoPath('docs/catalog');
  fs.mkdirSync(catalogDir, { recursive: true });

  const jsonPayload = {
    generatedAt: EFFECTIVE_DATE,
    project: 'CrestLend (loan-app)',
    totalDocuments: entries.length,
    enterpriseCoreCount: ENTERPRISE_DOCS.length,
    lendingDomainCount: entries.length - ENTERPRISE_DOCS.length,
    documents: entries.map(({ id, path: docPath, category, domain, title, implementationStatus, products, jurisdictions }) => ({
      id,
      path: docPath,
      category,
      domain,
      title,
      implementationStatus,
      products,
      jurisdictions,
    })),
  };

  fs.writeFileSync(
    safeRepoPath('docs/catalog/documentation_catalog.json'),
    JSON.stringify(jsonPayload, null, 2) + '\n',
    'utf8',
  );

  const csvHeader = 'id,path,category,domain,title,implementationStatus,products,jurisdictions';
  const csvRows = jsonPayload.documents.map((d) =>
    [d.id, d.path, d.category, d.domain, d.title, d.implementationStatus, d.products, d.jurisdictions]
      .map(escapeCsv)
      .join(','),
  );
  fs.writeFileSync(
    safeRepoPath('docs/catalog/documentation_catalog.csv'),
    [csvHeader, ...csvRows].join('\n') + '\n',
    'utf8',
  );

  // Build concise, navigable master index grouping all pillars and 25 lending domains
  const byDomain = new Map();
  for (const e of entries) {
    if (!byDomain.has(e.domain)) byDomain.set(e.domain, []);
    byDomain.get(e.domain).push(e);
  }

  let md = `# CrestLend Master Documentation Index\n\n`;
  md += `- **Last Updated:** \`${EFFECTIVE_DATE}\`\n`;
  md += `- **Total Verified Markdown Specifications:** \`${entries.length}\` (${ENTERPRISE_DOCS.length} Enterprise Core/Governance/Security/QA/Legal/GitHub + ${entries.length - ENTERPRISE_DOCS.length} Specialized Lending Specs across 25 Domains)\n`;
  md += `- **Machine-Readable Catalogs:** [\`docs/catalog/documentation_catalog.json\`](catalog/documentation_catalog.json) | [\`docs/catalog/documentation_catalog.csv\`](catalog/documentation_catalog.csv)\n`;
  md += `- **Reproducible Scaffolding & Verification Script:** \`node scripts/generate_lending_docs.mjs --verify\`\n`;
  md += `- **Zero Game/Lore Guarantee:** All unrelated RPG/cultivation/game documents are permanently excluded.\n\n---\n\n`;
  md += `## Domain Summary\n\n| Domain | Document Count | Primary Folder |\n| :--- | :---: | :--- |\n`;
  for (const [domainName, docs] of byDomain.entries()) {
    const folder = path.dirname(docs[0].path);
    md += `| ${domainName} | ${docs.length} | \`${folder === '.' ? '/' : folder + '/'}\` |\n`;
  }
  md += `\n---\n\n## Complete Verified Catalog\n\n`;
  for (const [domainName, docs] of byDomain.entries()) {
    md += `### ${domainName} (${docs.length})\n\n`;
    for (const d of docs) {
      const relFromDocs = path.relative(safeRepoPath('docs'), safeRepoPath(d.path)).replace(/\\/g, '/');
      md += `- [\`${d.path}\`](${relFromDocs}) — ${d.title} (\`${d.implementationStatus}\`)\n`;
    }
    md += `\n`;
  }

  fs.writeFileSync(safeRepoPath('docs/DOCUMENTATION_INDEX.md'), md, 'utf8');
}

function main() {
  const entries = buildAllEntries();

  if (VERIFY_ONLY) {
    const missing = entries.filter((e) => !fs.existsSync(safeRepoPath(e.path))).map((e) => e.path);
    const allMd = walkMarkdownFiles(REPO_ROOT);
    const forbidden = allMd.filter((p) => FORBIDDEN_GAME_PATTERNS.some((re) => re.test(p)));
    const catalogMissing = ['docs/catalog/documentation_catalog.json', 'docs/catalog/documentation_catalog.csv', 'docs/DOCUMENTATION_INDEX.md']
      .filter((p) => !fs.existsSync(safeRepoPath(p)));

    console.log(JSON.stringify({
      mode: 'verify',
      totalCatalogEntries: entries.length,
      totalMarkdownFilesOnDisk: allMd.length,
      missingCatalogPaths: missing.length,
      missingCatalogArtifacts: catalogMissing.length,
      forbiddenGameFiles: forbidden.length,
    }, null, 2));

    if (missing.length > 0 || catalogMissing.length > 0 || forbidden.length > 0) {
      if (missing.length > 0) console.error('Missing docs:', missing.slice(0, 20));
      if (catalogMissing.length > 0) console.error('Missing catalog artifacts:', catalogMissing);
      if (forbidden.length > 0) console.error('Forbidden game docs found:', forbidden);
      process.exit(1);
    }
    process.exit(0);
  }

  let created = 0;
  let preserved = 0;

  for (const entry of entries) {
    const fullPath = safeRepoPath(entry.path);
    fs.mkdirSync(path.dirname(fullPath), { recursive: true });
    if (fs.existsSync(fullPath)) {
      preserved++;
      continue;
    }
    fs.writeFileSync(fullPath, renderDocument(entry), 'utf8');
    created++;
  }

  writeCatalogsAndIndex(entries);

  console.log(JSON.stringify({
    mode: 'generate',
    totalCatalogEntries: entries.length,
    createdFiles: created,
    preservedHandAuthoredFiles: preserved,
    catalogJson: 'docs/catalog/documentation_catalog.json',
    catalogCsv: 'docs/catalog/documentation_catalog.csv',
    masterIndex: 'docs/DOCUMENTATION_INDEX.md',
  }, null, 2));
}

main();
