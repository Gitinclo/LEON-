# CrestLend Documentation Index & Topic Coverage Map

- **Last Updated:** `02/12/2026`

Every loan-app-relevant enterprise discipline is organized cleanly across root entry points, structured `docs/` pillars, and `.github/` templates/workflows. All unrelated RPG/cultivation/game-mechanics documents (e.g., `Four-Path Cultivation.md`, `DEMONIC_VS_RIGHTEOUS_PATHS.md`, `LORE.md`, `ALCHEMY_AND_PILLS.md`, `QI_ECONOMY.md`, `lore_inconsistency.md`, `balance_feedback.md`, `lore_addition.md`) are intentionally excluded.

---

## 1. Core Repository & Governance

| File Path | Topics Covered |
| :--- | :--- |
| [`README.md`](../README.md) | Project overview, verified architecture map, versions, CLI setup, environment variables |
| [`LOCAL_DEVELOPMENT.md`](../LOCAL_DEVELOPMENT.md) | Onboarding, local JDK/Gradle/Firestore emulator setup, debugging checklist |
| [`CONTRIBUTING.md`](../CONTRIBUTING.md) | Coding standards, style guide, doc conventions, PR workflow, financial safety rules |
| [`CHANGELOG.md`](../CHANGELOG.md) | Release notes, version history |
| [`GOVERNANCE.md`](../GOVERNANCE.md) | Maintainers, approval gates, release/deprecation/upgrading policy, decision governance |
| [`ROADMAP.md`](../ROADMAP.md) | Vision, completed milestones, Q1–Q2 2027 PQC/E2EE & payments roadmap |
| [`SUPPORT.md`](../SUPPORT.md) | Communication channels, issue routing, FAQ/triage guidance |
| [`CODE_OF_CONDUCT.md`](../CODE_OF_CONDUCT.md) | Community guidelines & expected behavior |
| [`LICENSE.md`](../LICENSE.md) | MIT license & open-source attribution |
| [`PRIVACY.md`](../PRIVACY.md) | Borrower privacy, data minimization, zero-permission document hashing |
| [`TERMS.md`](../TERMS.md) | Digital lending terms, KFS disclosures, cooling-off window |
| [`SECURITY.md`](../SECURITY.md) | Supported versions, vulnerability disclosure, safe harbor, 2026 security posture |

## 2. Core Lending Domain Specifications (`docs/lending/`)

| File Path | Topics Covered |
| :--- | :--- |
| [`docs/lending/UNDERWRITING_RULES.md`](lending/UNDERWRITING_RULES.md) | Deterministic credit scoring (`0–900`), DTI caps, credit grades (`A`–`D`/`DECLINED`), reason codes |
| [`docs/lending/AMORTIZATION_AND_FEES.md`](lending/AMORTIZATION_AND_FEES.md) | Integer minor-unit `Long`/`BigDecimal` EMI math, penny-exact reconciliation, Newton-Raphson APR, fees |
| [`docs/lending/KYC_AML_COMPLIANCE.md`](lending/KYC_AML_COMPLIANCE.md) | 4-step KYC wizard, age/ID/address validation, PII masking, SHA-256 document attestation |
| [`docs/lending/CREDIT_BUREAU_INTEGRATION.md`](lending/CREDIT_BUREAU_INTEGRATION.md) | TransUnion CIBIL / bureau server-mediated integration architecture, consent gate, compliance rules |
| [`docs/lending/COLLECTIONS_AND_SERVICING.md`](lending/COLLECTIONS_AND_SERVICING.md) | Disbursement, EMI repayment waterfall, cooling-off exit, DPD delinquency buckets, fair servicing |

## 3. Architecture, Engineering, ADRs & RFCs (`docs/architecture/`, `docs/adr/`, `docs/rfcs/`)

| File Path | Topics Covered |
| :--- | :--- |
| [`ARCHITECTURE.md`](../ARCHITECTURE.md) | System design, MVVM + Domain + Firestore architecture diagram, core fintech invariants |
| [`docs/architecture/STATE_MACHINE.md`](architecture/STATE_MACHINE.md) | 8-state loan lifecycle (`DRAFT` → `CLOSED`/`DEFAULTED`), transition table, `statusHistory` audit trail |
| [`docs/architecture/DOMAIN_MODEL_AND_DATA_DICTIONARY.md`](architecture/DOMAIN_MODEL_AND_DATA_DICTIONARY.md) | Firestore collections, entities, double-entry chart of accounts, forward-only schema evolution |
| [`docs/architecture/CONCURRENCY_AND_CACHING.md`](architecture/CONCURRENCY_AND_CACHING.md) | Coroutines, `StateFlow`, `NonCancellable` sign-out, Firestore listeners, offline caching posture |
| [`docs/architecture/DEPENDENCY_AND_TECH_DEBT.md`](architecture/DEPENDENCY_AND_TECH_DEBT.md) | Pinned Version Catalog policy, APK optimization, benchmarks, tracked tech debt (`TD-01`–`TD-04`) |
| [`docs/adr/0001-record-architecture-decisions.md`](adr/0001-record-architecture-decisions.md) | Baseline CrestLend fintech architecture decisions |
| [`docs/adr/TEMPLATE.md`](adr/TEMPLATE.md) | Architecture Decision Record template |
| [`docs/rfcs/TEMPLATE.md`](rfcs/TEMPLATE.md) | Engineering Request for Comments template |

## 4. Security, Cryptography & Compliance (`docs/security/`, `docs/legal/`)

| File Path | Topics Covered |
| :--- | :--- |
| [`docs/security/CRYPTOGRAPHY_SPEC.md`](security/CRYPTOGRAPHY_SPEC.md) | 2026 E2EE vs. AEAD audit, NIST FIPS 203 ML-KEM hybrid E2EE, AES-256-GCM Envelope v1, HKDF-SHA256, Argon2id, Android Keystore StrongBox |
| [`docs/security/THREAT_MODEL_AND_ZERO_TRUST.md`](security/THREAT_MODEL_AND_ZERO_TRUST.md) | Trust boundaries, STRIDE threat matrix, attack surface, zero-trust Firestore posture |
| [`docs/security/ACCESS_CONTROL_AND_AUTH.md`](security/ACCESS_CONTROL_AND_AUTH.md) | Google Sign-In (`CredentialManager`), `BiometricPrompt` API tiers, Firestore owner/admin RBAC matrix |
| [`docs/security/DATA_CLASSIFICATION_AND_AUDIT.md`](security/DATA_CLASSIFICATION_AND_AUDIT.md) | Tier 1–4 data classification, statutory retention, audit logging, secrets management, key rotation |
| [`docs/legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md`](legal/COMPLIANCE_AND_PRIVACY_FRAMEWORK.md) | KFS/cooling-off compliance, GDPR/CCPA rights, Google Play policy compliance, subprocessors, EULA, open-source notices |

## 5. SRE, Operations & Quality Assurance (`docs/operations/`, `docs/qa/`)

| File Path | Topics Covered |
| :--- | :--- |
| [`docs/operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md`](operations/RUNBOOKS_AND_INCIDENT_RESPONSE.md) | SEV-1–4 definitions, Firestore/ledger/key-compromise runbooks, blameless postmortem & RCA template |
| [`docs/operations/DISASTER_RECOVERY_AND_SLOS.md`](operations/DISASTER_RECOVERY_AND_SLOS.md) | SLOs/SLIs/error budgets, Firestore PITR/backups, RPO/RTO, structured PII-safe observability |
| [`docs/operations/DEPLOYMENT_AND_RELEASE.md`](operations/DEPLOYMENT_AND_RELEASE.md) | Pre-release zero-error validation gate, expand-and-contract zero-downtime rollout, rollback procedures |
| [`docs/qa/TEST_STRATEGY_AND_INVARIANTS.md`](qa/TEST_STRATEGY_AND_INVARIANTS.md) | JVM/Robolectric/Firestore Emulator test pyramid, financial/crypto invariants, edge-case matrix |
| [`docs/qa/COMPATIBILITY_AND_ACCESSIBILITY.md`](qa/COMPATIBILITY_AND_ACCESSIBILITY.md) | Android API 24–36 compatibility matrix, Material 3 / TalkBack accessibility QA, UAT checklist |

## 6. GitHub Templates & CI/Security Workflows (`.github/`)

- **Enforcement & Issue Templates:** `.github/CODE_OF_CONDUCT_ENFORCEMENT.md`, `.github/ISSUE_TEMPLATE/{bug_report,feature_request,security_vulnerability,incident_report,performance_regression,tech_debt,documentation_gap,release_checklist}.md`
- **Pull Request Templates:** `.github/PULL_REQUEST_TEMPLATE.md`, `.github/PULL_REQUEST_TEMPLATE/{architecture_change,breaking_change,hotfix}.md`
- **GitHub Actions Workflows:** `.github/workflows/{android-ci,firestore-rules-ci,security-audit}.yml`
